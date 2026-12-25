package com.example.ar

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "AiShapeRecognizer"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AiSketchOutcome {
    data class Success(val result: ShapeRecognitionResult) : AiSketchOutcome
    data class Error(val message: String) : AiSketchOutcome
}

sealed interface AiIdeaOutcome {
    data class Success(val ideaArabic: String, val suggestedCategory: RecognizedShape) : AiIdeaOutcome
    data class Error(val message: String) : AiIdeaOutcome
}

/**
 * محرك التعرّف التفاعلي على الرسومات بالذكاء الاصطناعي عبر Firebase AI Logic (Gemini).
 * يحوّل خطوط الطفل إلى صورة عالية التباين (384×384) ويرسلها إلى Gemini لتحليلها
 * واسترجاع الاسم العربي الدقيق، الفئة الفيزيائية، تحية مرحة، معلومة شيّقة، ونجوم تشجيعية.
 */
object AiShapeRecognizer {

    private val allowedCategoryNames = RecognizedShape.entries.map { it.name }

    private val sketchSchema = Schema.obj(
        properties = mapOf(
            "category" to Schema.enumeration(
                values = allowedCategoryNames,
                description = "Closest matching shape category for 3D physics and sound effects",
            ),
            "arabicName" to Schema.string(
                description = "Creative, exact Arabic name (1 to 3 words) of what the child drew, e.g. 'صاروخ فضائي' or 'تنين أحمر' or 'آيس كريم'",
            ),
            "confidence" to Schema.integer(
                description = "Confidence score between 55 and 99",
            ),
            "greetingArabic" to Schema.string(
                description = "Short cheerful Arabic greeting spoken aloud by the character starting with 'مرحباً بك يا صديقي!' (max 12 words)",
            ),
            "funFactArabic" to Schema.string(
                description = "One short encouraging Arabic sentence or fun kid-friendly fact about the drawn object (max 14 words)",
            ),
            "bonusStars" to Schema.integer(
                description = "Encouraging star reward between 12 and 30",
            ),
        ),
    )

    private val ideaSchema = Schema.obj(
        properties = mapOf(
            "ideaArabic" to Schema.string(
                description = "A fun, imaginative Arabic drawing challenge for a kid (max 12 words)",
            ),
            "category" to Schema.enumeration(
                values = allowedCategoryNames,
                description = "Closest shape category matching the suggested idea",
            ),
        ),
    )

    private fun sketchConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = sketchSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun ideaConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = ideaSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primarySketchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = sketchConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackSketchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = sketchConfig(ThinkingLevel.MINIMAL),
        )
    }

    private val primaryIdeaModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = ideaConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackIdeaModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = ideaConfig(ThinkingLevel.MINIMAL),
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun recognizeSketch(strokes: List<StrokePath>): AiSketchOutcome {
        val bitmap = renderSketchBitmap(strokes) ?: return AiSketchOutcome.Error("الرسمة فارغة أو قصيرة جداً.")
        return try {
            val prompt = content {
                image(bitmap)
                text(
                    "أنت صديق ذكي ومرح في تطبيق رسم للأطفال بالواقع المعزز اسمك 'الرسام السحري'. " +
                        "انظر إلى هذه الرسمة المرسومة بإصبع طفل في الهواء على خلفية بيضاء. " +
                        "تعرّف على أقرب شيء حقيقي أو خيالي تشبهه الرسمة (يمكنك تسميته بأي اسم عربي دقيق مثل 'تنين أحمر' أو 'آيس كريم' أو 'كرة قدم' أو 'سمكة' أو 'سيارة سباق' أو غير ذلك). " +
                        "اختر أقرب فئة فيزيائية من القائمة للتحريك والأصوات، ثم اكتب تحية لطيفة تبدأ بـ 'مرحباً بك يا صديقي!'، ومعلومة قصيرة مشجعة باللغة العربية البسيطة.",
                )
            }

            val jsonString = runWithFallback(primarySketchModel, fallbackSketchModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return AiSketchOutcome.Error("أعاد الذكاء الاصطناعي استجابة فارغة.")
            }

            val json = JSONObject(jsonString)
            val categoryStr = json.optString("category", RecognizedShape.CREATURE.name)
            val matchedShape = RecognizedShape.entries.firstOrNull { it.name == categoryStr }
                ?: RecognizedShape.CREATURE
            val arabicName = json.optString("arabicName", "").trim().ifBlank { null }
            val confInt = json.optInt("confidence", 85).coerceIn(55, 99)
            val greeting = json.optString("greetingArabic", "").trim().ifBlank { null }
            val funFact = json.optString("funFactArabic", "").trim().ifBlank { null }
            val bonusStars = json.optInt("bonusStars", 18).coerceIn(12, 30)

            AiSketchOutcome.Success(
                ShapeRecognitionResult(
                    shape = matchedShape,
                    confidence = confInt / 100f,
                    customNameArabic = arabicName,
                    greetingArabic = greeting,
                    funFactArabic = funFact,
                    bonusStars = bonusStars,
                    isFromAi = true,
                ),
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI sketch recognition timed out", e)
            AiSketchOutcome.Error("استغرق تحليل الذكاء الاصطناعي وقتاً أطول من المعتاد.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI sketch recognition failed", e)
            AiSketchOutcome.Error(e.localizedMessage ?: "تعذّر الاتصال بخدمة الذكاء الاصطناعي.")
        } finally {
            bitmap.recycle()
        }
    }

    suspend fun suggestCreativeIdea(): AiIdeaOutcome {
        return try {
            val prompt = "اقترح تحدّي رسم واحد مبتكر وممتع ومناسب للأطفال (مثل: صاروخ متجه إلى القمر، أو ديناصور يرتدي تاجاً، أو سمكة قوس قزح) بجملة عربية قصيرة ومشجعة."
            val jsonString = runWithFallback(primaryIdeaModel, fallbackIdeaModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return AiIdeaOutcome.Error("لم تصل فكرة من الذكاء الاصطناعي.")
            }
            val json = JSONObject(jsonString)
            val idea = json.optString("ideaArabic", "").trim()
            val catStr = json.optString("category", RecognizedShape.CREATURE.name)
            val category = RecognizedShape.entries.firstOrNull { it.name == catStr } ?: RecognizedShape.CREATURE
            if (idea.isBlank()) {
                AiIdeaOutcome.Error("استجابة فارغة من الذكاء الاصطناعي.")
            } else {
                AiIdeaOutcome.Success(idea, category)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI idea suggestion timed out", e)
            AiIdeaOutcome.Error("انتهت مهلة اقتراح الفكرة. حاول مرة أخرى.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI idea suggestion failed", e)
            AiIdeaOutcome.Error(e.localizedMessage ?: "تعذّر جلب فكرة جديدة.")
        }
    }

    private fun renderSketchBitmap(strokes: List<StrokePath>, size: Int = 384): Bitmap? {
        val allPts = strokes.flatMap { it.points }
        if (allPts.size < 3) return null

        val minX = allPts.minOf { it.x }
        val maxX = allPts.maxOf { it.x }
        val minY = allPts.minOf { it.y }
        val maxY = allPts.maxOf { it.y }
        val srcW = (maxX - minX).coerceAtLeast(1f)
        val srcH = (maxY - minY).coerceAtLeast(1f)

        val padding = 42f
        val avail = size - padding * 2f
        val scale = avail / max(srcW, srcH)
        val offsetX = (size - srcW * scale) * 0.5f - minX * scale
        val offsetY = (size - srcH * scale) * 0.5f - minY * scale

        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 10f
            color = android.graphics.Color.rgb(20, 26, 52)
        }

        strokes.forEach { stroke ->
            if (stroke.points.size >= 2) {
                val path = Path()
                val first = stroke.points.first()
                path.moveTo(first.x * scale + offsetX, first.y * scale + offsetY)
                for (i in 1 until stroke.points.size) {
                    val p = stroke.points[i]
                    path.lineTo(p.x * scale + offsetX, p.y * scale + offsetY)
                }
                canvas.drawPath(path, strokePaint)
            }
        }
        return bitmap
    }
}
