package com.example.ar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.compose.ui.geometry.Offset
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * متتبّع اليد بالذكاء الاصطناعي عبر Google MediaPipe HandLandmarker (21 مفصلاً في الوقت الفعلي).
 * يكتشف طرف إصبع السبابة (Landmark #8) بدقة عالية ويميز الإيماءات الخمس تلقائياً:
 * - سبابة واحدة مرفوعة = ارسم (DRAW)
 * - إصبعان مرفوعان (سبابة + وسطى) = ممحاة (ERASE)
 * - قرصة (إبهام + سبابة مع استمرار بسيط) = تأكيد / اجعله حياً (PINCH)
 * - كف مفتوح (4-5 أصابع) = توقف (PAUSE)
 * - قبضة مغلقة (0 أصابع مع استمرار بسيط) = مسح الكل (CLEAR)
 *
 * مع رجوع تلقائي آمن لخوارزمية تحليل الحركة واللون في حال تعذّر تحميل النموذج على أي جهاز قديم.
 */
class HandTracker(
    private val context: Context,
    @Volatile var isFrontCamera: Boolean = false,
    private val isPhoneMovingProvider: () -> Boolean = { false },
    private val onEnvironmentUpdate: (EnvironmentState) -> Unit = {},
    private val onTrackingUpdate: (HandTrackingState) -> Unit,
) : ImageAnalysis.Analyzer {

    @Volatile
    var enabled: Boolean = false

    @Volatile
    var sensitivity: Float = 0.72f // 0.3f (هادئ) .. 1.0f (حساس جداً)

    @Volatile
    var viewAspectRatio: Float = 9f / 16f // نسبة عرض/ارتفاع شاشة المعاينة لتصحيح قص FILL_CENTER

    private val environmentAnalyzer = EnvironmentAnalyzer(onEnvironmentUpdate)

    @Volatile
    private var handLandmarker: HandLandmarker? = null

    @Volatile
    private var mediaPipeReady: Boolean = false

    @Volatile
    private var initAttempted: Boolean = false

    private var smoothX: Float = 0.5f
    private var smoothY: Float = 0.5f
    private var hasSmooth: Boolean = false
    private var pinchStreak: Int = 0
    private var fistStreak: Int = 0
    private var lastFrameTimestampMs: Long = 0L

    // احتياطي خفيف في حال فشل MediaPipe
    private var prevLuma: ByteArray? = null
    private var prevWidth: Int = 0
    private var prevHeight: Int = 0
    private var idleFrames: Int = 0

    // أبعاد آخر صورة مدوّرة لتصحيح إحداثيات FILL_CENTER
    @Volatile
    private var lastImageAspect: Float = 3f / 4f

    init {
        initMediaPipe()
    }

    private fun initMediaPipe() {
        if (initAttempted) return
        initAttempted = true
        runCatching {
            val detectionConf = (0.58f - sensitivity * 0.24f).coerceIn(0.32f, 0.58f)
            val baseOptions = BaseOptions.builder()
                .setDelegate(Delegate.CPU)
                .setModelAssetPath("hand_landmarker.task")
                .build()

            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setNumHands(1)
                .setMinHandDetectionConfidence(detectionConf)
                .setMinHandPresenceConfidence(detectionConf)
                .setMinTrackingConfidence((detectionConf * 0.85f).coerceIn(0.28f, 0.52f))
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setResultListener(::onMediaPipeResult)
                .setErrorListener { _ ->
                    // نتجاهل أخطاء الإطار الفردية للحفاظ على سلاسة الكاميرا
                }
                .build()

            handLandmarker = HandLandmarker.createFromOptions(context.applicationContext, options)
            mediaPipeReady = true
        }.onFailure {
            mediaPipeReady = false
            handLandmarker = null
        }
    }

    override fun analyze(imageProxy: ImageProxy) {
        // 1) نحلل إضاءة المحيط ولون السطح والعوائق دائماً حتى بعد تحويل الرسم إلى مجسم حي
        runCatching {
            val planes = imageProxy.planes
            val yPlane = planes.getOrNull(0)
            if (yPlane != null) {
                val uPlane = planes.getOrNull(1)
                val vPlane = planes.getOrNull(2)
                environmentAnalyzer.analyzeFrame(
                    yBuffer = yPlane.buffer,
                    uBuffer = uPlane?.buffer,
                    vBuffer = vPlane?.buffer,
                    width = imageProxy.width,
                    height = imageProxy.height,
                    yRowStride = yPlane.rowStride,
                    yPixelStride = yPlane.pixelStride,
                    uRowStride = uPlane?.rowStride ?: 0,
                    uPixelStride = uPlane?.pixelStride ?: 0,
                    vRowStride = vPlane?.rowStride ?: 0,
                    vPixelStride = vPlane?.pixelStride ?: 0,
                    rotationDeg = imageProxy.imageInfo.rotationDegrees,
                    mirrored = isFrontCamera,
                )
            }
        }

        if (!enabled) {
            prevLuma = null
            idleFrames = 0
            pinchStreak = 0
            fistStreak = 0
            imageProxy.close()
            return
        }

        // 2) المسار الرئيسي القوي: MediaPipe 21-Point Neural Hand Landmarker
        val landmarker = handLandmarker
        if (mediaPipeReady && landmarker != null) {
            try {
                val frameTime = SystemClock.uptimeMillis().let { now ->
                    if (now <= lastFrameTimestampMs) lastFrameTimestampMs + 1L else now
                }
                lastFrameTimestampMs = frameTime

                val rawBitmap = imageProxy.toBitmap()
                val rotation = imageProxy.imageInfo.rotationDegrees
                val matrix = Matrix().apply {
                    if (rotation != 0) postRotate(rotation.toFloat())
                    if (isFrontCamera) postScale(-1f, 1f)
                }
                // تصغير الصورة قليلاً قبل التحليل لسرعة عالية واستجابة فورية (~30fps على CPU)
                val maxDim = maxOf(rawBitmap.width, rawBitmap.height).coerceAtLeast(1)
                val scale = if (maxDim > 384) 384f / maxDim else 1f
                if (scale < 1f) {
                    matrix.postScale(scale, scale)
                }
                val orientedBitmap = Bitmap.createBitmap(
                    rawBitmap,
                    0,
                    0,
                    rawBitmap.width,
                    rawBitmap.height,
                    matrix,
                    false,
                )
                if (orientedBitmap !== rawBitmap) {
                    rawBitmap.recycle()
                }
                lastImageAspect = orientedBitmap.width.toFloat() / orientedBitmap.height.coerceAtLeast(1)

                val mpImage = BitmapImageBuilder(orientedBitmap).build()
                landmarker.detectAsync(mpImage, frameTime)
            } catch (_: Throwable) {
                // تجاهل الإطار عند حدوث خطأ مؤقت في التحويل
            } finally {
                imageProxy.close()
            }
            return
        }

        // 3) المسار الاحتياطي فقط في حال لم يتوفر MediaPipe على الجهاز
        if (isPhoneMovingProvider()) {
            prevLuma = null
            imageProxy.close()
            return
        }
        analyzeFallback(imageProxy)
    }

    private fun onMediaPipeResult(result: HandLandmarkerResult, input: com.google.mediapipe.framework.image.MPImage) {
        val hands = result.landmarks()
        if (hands.isEmpty()) {
            pinchStreak = 0
            fistStreak = 0
            onTrackingUpdate(
                HandTrackingState(
                    isTrackingActive = true,
                    cursorNormalized = if (hasSmooth) Offset(smoothX, smoothY) else null,
                    landmarksNormalized = emptyList(),
                    detectedGesture = HandGesture.PAUSE,
                    extendedFingerCount = 0,
                    usingMediaPipe = true,
                    confidence = 0f,
                ),
            )
            return
        }

        val lm = hands.first()
        if (lm.size < 21) return

        // تحويل كل المفاصل الـ 21 لتطابق شاشة FILL_CENTER تماماً
        val mappedLandmarks = lm.map { mapFillCenter(it.x(), it.y(), lastImageAspect, viewAspectRatio) }

        val wrist = lm[0]
        val indexTip = lm[8]
        val middleTip = lm[12]
        val thumbTip = lm[4]

        val palmSize = dist(wrist, lm[9]).coerceAtLeast(0.06f)

        val indexUp = isFingerExtended(lm, tipIdx = 8, pipIdx = 6, wrist = wrist, palmSize = palmSize)
        val middleUp = isFingerExtended(lm, tipIdx = 12, pipIdx = 10, wrist = wrist, palmSize = palmSize)
        val ringUp = isFingerExtended(lm, tipIdx = 16, pipIdx = 14, wrist = wrist, palmSize = palmSize)
        val pinkyUp = isFingerExtended(lm, tipIdx = 20, pipIdx = 18, wrist = wrist, palmSize = palmSize)
        val thumbUp = dist(thumbTip, lm[17]) > dist(lm[2], lm[17]) + palmSize * 0.20f

        val fingersCount = listOf(thumbUp, indexUp, middleUp, ringUp, pinkyUp).count { it }
        val nonThumbUp = listOf(indexUp, middleUp, ringUp, pinkyUp).count { it }

        val pinchDist = dist(thumbTip, indexTip) / palmSize
        val isPinching = pinchDist < 0.36f && !middleUp

        val gesture: HandGesture
        if (isPinching) {
            pinchStreak++
            fistStreak = 0
            gesture = if (pinchStreak >= 10) {
                pinchStreak = 0
                HandGesture.PINCH
            } else {
                HandGesture.PAUSE
            }
        } else if (nonThumbUp == 0 && !thumbUp) {
            fistStreak++
            pinchStreak = 0
            gesture = if (fistStreak >= 16) {
                fistStreak = 0
                HandGesture.CLEAR
            } else {
                HandGesture.PAUSE
            }
        } else if (indexUp && middleUp && !ringUp && !pinkyUp) {
            // إصبعان مرفوعان = ممحاة
            pinchStreak = 0
            fistStreak = 0
            gesture = HandGesture.ERASE
        } else if (indexUp && !ringUp && !pinkyUp) {
            // سبابة مرفوعة (بغض النظر عن وضع الإبهام الطبيعي!) = ارسم
            pinchStreak = 0
            fistStreak = 0
            gesture = HandGesture.DRAW
        } else {
            // كف مفتوح أو وضع راحة = توقف بدون خطوط عشوائية
            pinchStreak = 0
            fistStreak = 0
            gesture = HandGesture.PAUSE
        }

        // نقطة المؤشر الدقيقة: طرف السبابة عند الرسم، أو منتصف السبابة والوسطى عند المسح
        val rawTip = if (gesture == HandGesture.ERASE) {
            mapFillCenter(
                (indexTip.x() + middleTip.x()) * 0.5f,
                (indexTip.y() + middleTip.y()) * 0.5f,
                lastImageAspect,
                viewAspectRatio,
            )
        } else {
            mappedLandmarks[8]
        }

        if (!hasSmooth) {
            smoothX = rawTip.x
            smoothY = rawTip.y
            hasSmooth = true
        } else {
            // تنعيم متكيّف بالسرعة: ثابت تماماً عند الوقوف وسريع الاستجابة عند الرسم
            val moveDist = hypot(rawTip.x - smoothX, rawTip.y - smoothY)
            val alpha = (0.30f + moveDist * 1.45f).coerceIn(0.24f, 0.85f)
            smoothX += (rawTip.x - smoothX) * alpha
            smoothY += (rawTip.y - smoothY) * alpha
        }

        onTrackingUpdate(
            HandTrackingState(
                isTrackingActive = true,
                cursorNormalized = Offset(smoothX.coerceIn(0.02f, 0.98f), smoothY.coerceIn(0.03f, 0.97f)),
                landmarksNormalized = mappedLandmarks,
                detectedGesture = gesture,
                extendedFingerCount = fingersCount,
                usingMediaPipe = true,
                confidence = 0.95f,
            ),
        )
    }

    private fun isFingerExtended(
        lm: List<NormalizedLandmark>,
        tipIdx: Int,
        pipIdx: Int,
        wrist: NormalizedLandmark,
        palmSize: Float,
    ): Boolean {
        val tipDist = dist(lm[tipIdx], wrist)
        val pipDist = dist(lm[pipIdx], wrist)
        return tipDist > pipDist + palmSize * 0.14f
    }

    private fun dist(a: NormalizedLandmark, b: NormalizedLandmark): Float {
        val dx = a.x() - b.x()
        val dy = a.y() - b.y()
        return sqrt(dx * dx + dy * dy)
    }

    /**
     * يحوّل إحداثيات الصورة المدوّرة (0..1) لتطابق عرض PreviewView.ScaleType.FILL_CENTER بدون انحراف.
     */
    private fun mapFillCenter(nx: Float, ny: Float, imageAspect: Float, viewAspect: Float): Offset {
        if (imageAspect <= 0.01f || viewAspect <= 0.01f) return Offset(nx, ny)
        return if (imageAspect > viewAspect) {
            // الصورة أعرض من الشاشة → يُقص الجانبان
            val scale = imageAspect / viewAspect
            Offset(((nx - 0.5f) * scale + 0.5f).coerceIn(0f, 1f), ny)
        } else {
            // الصورة أطول من الشاشة → يُقص الأعلى والأسفل
            val scale = viewAspect / imageAspect
            Offset(nx, ((ny - 0.5f) * scale + 0.5f).coerceIn(0f, 1f))
        }
    }

    private fun analyzeFallback(imageProxy: ImageProxy) {
        try {
            val yPlane = imageProxy.planes.getOrNull(0) ?: return
            val uPlane = imageProxy.planes.getOrNull(1)
            val vPlane = imageProxy.planes.getOrNull(2)
            val width = imageProxy.width
            val height = imageProxy.height
            val yBuffer = yPlane.buffer
            val yRowStride = yPlane.rowStride
            val yPixelStride = yPlane.pixelStride
            val step = 6
            val sampledCols = (width + step - 1) / step
            val sampledRows = (height + step - 1) / step
            val currentY = ByteArray(sampledCols * sampledRows)
            val previousY = prevLuma
            val canDiff = previousY != null && prevWidth == sampledCols && prevHeight == sampledRows && previousY.size == currentY.size
            val diffThreshold = (26f - sensitivity * 13f).toInt().coerceIn(11, 26)
            val rotation = imageProxy.imageInfo.rotationDegrees

            var sumX = 0f
            var sumY = 0f
            var weightSum = 0f
            var motionCount = 0
            var bestY = Float.MAX_VALUE
            var tipX = 0.5f
            var tipY = 0.5f
            var idx = 0

            for (y in 0 until height step step) {
                val uRowBase = (y / 2) * (uPlane?.rowStride ?: 0)
                val vRowBase = (y / 2) * (vPlane?.rowStride ?: 0)
                for (x in 0 until width step step) {
                    val yPos = y * yRowStride + x * yPixelStride
                    val luma = if (yPos < yBuffer.limit()) yBuffer.get(yPos).toInt() and 0xFF else 0
                    currentY[idx] = luma.toByte()

                    var isSkin = false
                    if (uPlane != null && vPlane != null && luma in 45..250) {
                        val uPos = uRowBase + (x / 2) * uPlane.pixelStride
                        val vPos = vRowBase + (x / 2) * vPlane.pixelStride
                        if (uPos < uPlane.buffer.limit() && vPos < vPlane.buffer.limit()) {
                            val cb = uPlane.buffer.get(uPos).toInt() and 0xFF
                            val cr = vPlane.buffer.get(vPos).toInt() and 0xFF
                            isSkin = cb in 74..132 && cr in 130..182
                        }
                    }

                    if (canDiff) {
                        val diff = abs(luma - (previousY!![idx].toInt() and 0xFF))
                        if (diff > diffThreshold) {
                            motionCount++
                            val mapped = mapRawRotation(x.toFloat() / width, y.toFloat() / height, rotation, isFrontCamera)
                            val w = (diff - diffThreshold + 6).toFloat() * (if (isSkin) 2.6f else 1.0f)
                            sumX += mapped.x * w
                            sumY += mapped.y * w
                            weightSum += w
                            if (mapped.y + (if (isSkin) -0.14f else 0f) < bestY) {
                                bestY = mapped.y + (if (isSkin) -0.14f else 0f)
                                tipX = mapped.x
                                tipY = mapped.y
                            }
                        }
                    }
                    idx++
                }
            }

            if (motionCount >= 3 && weightSum > 0f) {
                idleFrames = 0
                val tx = 0.72f * tipX + 0.28f * (sumX / weightSum)
                val ty = 0.76f * tipY + 0.24f * (sumY / weightSum)
                if (!hasSmooth) {
                    smoothX = tx; smoothY = ty; hasSmooth = true
                } else {
                    smoothX += (tx - smoothX) * 0.45f
                    smoothY += (ty - smoothY) * 0.45f
                }
                onTrackingUpdate(
                    HandTrackingState(
                        isTrackingActive = true,
                        cursorNormalized = Offset(smoothX.coerceIn(0.03f, 0.97f), smoothY.coerceIn(0.04f, 0.96f)),
                        detectedGesture = HandGesture.DRAW,
                        usingMediaPipe = false,
                        confidence = 0.65f,
                    ),
                )
            } else {
                idleFrames++
                if (idleFrames >= 5) {
                    onTrackingUpdate(
                        HandTrackingState(
                            isTrackingActive = true,
                            cursorNormalized = if (hasSmooth) Offset(smoothX, smoothY) else null,
                            detectedGesture = HandGesture.PAUSE,
                            usingMediaPipe = false,
                            confidence = 0.2f,
                        ),
                    )
                }
            }
            prevLuma = currentY
            prevWidth = sampledCols
            prevHeight = sampledRows
        } catch (_: Throwable) {
            // تجاهل الإطارات غير الصالحة
        } finally {
            imageProxy.close()
        }
    }

    private fun mapRawRotation(x: Float, y: Float, rotationDeg: Int, mirrored: Boolean): Offset {
        val (rx, ry) = when (rotationDeg) {
            90 -> (1f - y) to x
            180 -> (1f - x) to (1f - y)
            270 -> y to (1f - x)
            else -> x to y
        }
        return Offset(if (mirrored) 1f - rx else rx, ry)
    }

    fun close() {
        mediaPipeReady = false
        runCatching { handLandmarker?.close() }
        handLandmarker = null
    }
}
