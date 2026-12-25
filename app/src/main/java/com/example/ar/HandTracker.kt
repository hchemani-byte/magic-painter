package com.example.ar

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * متتبّع طرف الإصبع المحسّن في الوقت الفعلي عبر CameraX (YUV_420_888).
 * يجمع بين:
 * 1) كشف حركة الإطارات بحساسية قابلة للضبط (لرصد حركة الإصبع السريعة والبطيئة)
 * 2) كشف لون البشرة عبر قناتي Cb/Cr (لتثبيت المؤشر على طرف الإصبع حتى مع الحركة البطيئة)
 * 3) تحويل الإحداثيات إلى اتجاه الشاشة أولاً ثم اختيار أعلى نقطة (طرف السبابة الحقيقي!)
 *
 * ملاحظة للمطور: يعمل محلياً بسرعة عالية دون الحاجة لملفات نماذج خارجية.
 * TODO: لتمييز مفاصل اليد الـ 21 (قرصة/إصبعين/قبضة) بدقة ذكاء اصطناعي كاملة،
 * يمكنك إضافة نموذج MediaPipe hand_landmarker.task في assets/ واستدعاؤه هنا.
 */
class HandTracker(
    @Volatile var isFrontCamera: Boolean = false,
    private val isPhoneMovingProvider: () -> Boolean = { false },
    private val onEnvironmentUpdate: (EnvironmentState) -> Unit = {},
    private val onTrackingUpdate: (HandTrackingState) -> Unit,
) : ImageAnalysis.Analyzer {

    @Volatile
    var enabled: Boolean = false

    @Volatile
    var sensitivity: Float = 0.7f // 0.3f (هادئ) .. 1.0f (حساس جداً)

    private val environmentAnalyzer = EnvironmentAnalyzer(onEnvironmentUpdate)

    private var prevLuma: ByteArray? = null
    private var prevWidth: Int = 0
    private var prevHeight: Int = 0

    private var smoothX: Float = 0.5f
    private var smoothY: Float = 0.5f
    private var hasSmooth: Boolean = false
    private var activeStreak: Int = 0
    private var idleFrames: Int = 0
    private var highCoverageFrames: Int = 0

    override fun analyze(imageProxy: ImageProxy) {
        // نحلل إضاءة المحيط ولون السطح والعوائق دائماً حتى بعد تحويل الرسم إلى مجسم حي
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
            activeStreak = 0
            imageProxy.close()
            return
        }

        // تجاهل الإطار فقط عند دوران الهاتف بسرعة كبيرة فعلاً
        if (isPhoneMovingProvider()) {
            prevLuma = null
            imageProxy.close()
            return
        }

        try {
            val planes = imageProxy.planes
            val yPlane = planes.getOrNull(0)
            if (yPlane == null) {
                imageProxy.close()
                return
            }

            val uPlane = planes.getOrNull(1)
            val vPlane = planes.getOrNull(2)

            val width = imageProxy.width
            val height = imageProxy.height
            val yBuffer = yPlane.buffer
            val yRowStride = yPlane.rowStride
            val yPixelStride = yPlane.pixelStride

            val uBuffer = uPlane?.buffer
            val vBuffer = vPlane?.buffer
            val uRowStride = uPlane?.rowStride ?: 0
            val uPixelStride = uPlane?.pixelStride ?: 0
            val vRowStride = vPlane?.rowStride ?: 0
            val vPixelStride = vPlane?.pixelStride ?: 0

            val step = 6
            val sampledCols = (width + step - 1) / step
            val sampledRows = (height + step - 1) / step
            val totalSamples = sampledCols * sampledRows
            val currentY = ByteArray(totalSamples)

            val rotation = imageProxy.imageInfo.rotationDegrees
            val mirrored = isFrontCamera

            val previousY = prevLuma
            val canDiff = previousY != null && prevWidth == sampledCols && prevHeight == sampledRows && previousY.size == currentY.size

            // عتبة الحركة تتكيف مع حساسية المستخدم (أقل = التقاط أسهل لإصبع واحد)
            val diffThreshold = (26f - sensitivity * 13f).toInt().coerceIn(11, 26)

            var sumX = 0f
            var sumY = 0f
            var weightSum = 0f
            var motionCount = 0
            var skinMotionCount = 0

            // أعلى نقطة في إحداثيات الشاشة الرأسية (بعد التدوير!) = طرف السبابة المرفوع
            var bestTipScore = Float.MAX_VALUE
            var tipScreenX = 0.5f
            var tipScreenY = 0.5f

            var skinSumX = 0f
            var skinSumY = 0f
            var skinCount = 0
            var skinBestY = 1f
            var skinTipX = 0.5f
            var skinTipY = 0.5f

            var idx = 0
            for (y in 0 until height step step) {
                val yRowBase = y * yRowStride
                val uvY = y / 2
                val uRowBase = uvY * uRowStride
                val vRowBase = uvY * vRowStride

                for (x in 0 until width step step) {
                    val yPos = yRowBase + x * yPixelStride
                    val luma = if (yPos < yBuffer.limit()) yBuffer.get(yPos).toInt() and 0xFF else 0
                    currentY[idx] = luma.toByte()

                    // فحص لون البشرة في فضاء YCbCr (يدعم مدى واسعاً من درجات البشرة والإضاءة)
                    var isSkin = false
                    if (uBuffer != null && vBuffer != null && luma in 45..250) {
                        val uvX = x / 2
                        val uPos = uRowBase + uvX * uPixelStride
                        val vPos = vRowBase + uvX * vPixelStride
                        if (uPos < uBuffer.limit() && vPos < vBuffer.limit()) {
                            val cb = uBuffer.get(uPos).toInt() and 0xFF
                            val cr = vBuffer.get(vPos).toInt() and 0xFF
                            // نطاق واسع متسامح للإضاءة الداخلية والظلال
                            isSkin = cb in 74..132 && cr in 130..182
                        }
                    }

                    val normX = x.toFloat() / width.coerceAtLeast(1)
                    val normY = y.toFloat() / height.coerceAtLeast(1)
                    val mapped = mapNormalizedRotation(normX, normY, rotation, mirrored)

                    if (isSkin) {
                        skinCount++
                        skinSumX += mapped.x
                        skinSumY += mapped.y
                        if (mapped.y < skinBestY) {
                            skinBestY = mapped.y
                            skinTipX = mapped.x
                            skinTipY = mapped.y
                        }
                    }

                    if (canDiff) {
                        val prev = previousY!![idx].toInt() and 0xFF
                        val diff = abs(luma - prev)
                        if (diff > diffThreshold) {
                            motionCount++
                            // نعطي نقاط الحركة ذات لون البشرة وزناً مضاعفاً لإزالة ضجيج الخلفية
                            val w = (diff - diffThreshold + 6).toFloat() * (if (isSkin) 2.6f else 1.0f)
                            if (isSkin) skinMotionCount++
                            sumX += mapped.x * w
                            sumY += mapped.y * w
                            weightSum += w

                            // اختيار طرف الإصبع: أعلى نقطة (أقل mapped.y) وأقربها لآخر موقع مؤشر إن وُجد
                            val distPenalty = if (hasSmooth) {
                                hypot(mapped.x - smoothX, mapped.y - smoothY) * 0.28f
                            } else 0f
                            val tipScore = mapped.y + distPenalty + (if (isSkin) -0.14f else 0f)
                            if (tipScore < bestTipScore) {
                                bestTipScore = tipScore
                                tipScreenX = mapped.x
                                tipScreenY = mapped.y
                            }
                        }
                    }
                    idx++
                }
            }

            val motionCoverage = motionCount.toFloat() / totalSamples.coerceAtLeast(1)
            val skinCoverage = skinCount.toFloat() / totalSamples.coerceAtLeast(1)

            // 1) أولوية قصوى: حركة واضحة لطرف الإصبع (ولو كان إصبعاً واحداً صغيراً!)
            val hasUsefulMotion = motionCount >= 3 && weightSum > 0f && (motionCoverage > 0.003f || skinMotionCount >= 2)
            // 2) احتياطي سلس: يد ظاهرة بلون البشرة تتحرك ببطء جداً أو متوقفة لحظياً
            val hasClearSkinHand = skinCount >= 10 && skinCoverage in 0.015f..0.42f

            if (hasUsefulMotion || hasClearSkinHand) {
                idleFrames = 0
                activeStreak = (activeStreak + 1).coerceAtMost(30)

                val targetX: Float
                val targetY: Float
                if (hasUsefulMotion) {
                    val cx = sumX / weightSum
                    val cy = sumY / weightSum
                    // دمج طرف الإصبع الأعلى مع مركز الحركة لثبات وواقعية عالية
                    targetX = 0.72f * tipScreenX + 0.28f * cx
                    targetY = 0.76f * tipScreenY + 0.24f * cy
                } else {
                    val cx = skinSumX / skinCount
                    val cy = skinSumY / skinCount
                    targetX = 0.75f * skinTipX + 0.25f * cx
                    targetY = 0.78f * skinTipY + 0.22f * cy
                }

                if (!hasSmooth) {
                    smoothX = targetX
                    smoothY = targetY
                    hasSmooth = true
                } else {
                    val dist = sqrt((targetX - smoothX) * (targetX - smoothX) + (targetY - smoothY) * (targetY - smoothY))
                    val alpha = (0.34f + dist * 0.72f).coerceIn(0.28f, 0.80f)
                    smoothX += (targetX - smoothX) * alpha
                    smoothY += (targetY - smoothY) * alpha
                }

                // لا نفعّل المسح الكلي إلا إذا غطت الحركة معظم الشاشة لعدة إطارات متتالية
                if (motionCoverage > 0.56f) {
                    highCoverageFrames++
                } else {
                    highCoverageFrames = 0
                }

                val gesture = if (highCoverageFrames >= 8) {
                    highCoverageFrames = 0
                    HandGesture.CLEAR
                } else {
                    HandGesture.DRAW
                }

                val confidence = when {
                    skinMotionCount >= 3 -> (0.72f + motionCoverage * 2.5f).coerceIn(0.72f, 0.98f)
                    hasUsefulMotion -> (0.60f + motionCoverage * 3.0f).coerceIn(0.60f, 0.94f)
                    else -> 0.58f
                }

                onTrackingUpdate(
                    HandTrackingState(
                        isTrackingActive = true,
                        cursorNormalized = Offset(smoothX.coerceIn(0.03f, 0.97f), smoothY.coerceIn(0.04f, 0.96f)),
                        detectedGesture = gesture,
                        confidence = confidence,
                    ),
                )
            } else {
                highCoverageFrames = 0
                idleFrames++
                // ننتظر 5 إطارات هدوء قبل التوقف حتى لا يتقطع الخط أثناء الرسم البطيء
                if (idleFrames >= 5) {
                    activeStreak = 0
                    onTrackingUpdate(
                        HandTrackingState(
                            isTrackingActive = true,
                            cursorNormalized = if (hasSmooth) Offset(smoothX, smoothY) else null,
                            detectedGesture = HandGesture.PAUSE,
                            confidence = 0.2f,
                        ),
                    )
                }
            }

            prevLuma = currentY
            prevWidth = sampledCols
            prevHeight = sampledRows
        } catch (_: Throwable) {
            // تجاهل الإطارات غير الصالحة للحفاظ على سلاسة المعالجة
        } finally {
            imageProxy.close()
        }
    }

    private fun mapNormalizedRotation(x: Float, y: Float, rotationDeg: Int, mirrored: Boolean): Offset {
        val (rx, ry) = when (rotationDeg) {
            90 -> (1f - y) to x
            180 -> (1f - x) to (1f - y)
            270 -> y to (1f - x)
            else -> x to y
        }
        return Offset(if (mirrored) 1f - rx else rx, ry)
    }
}
