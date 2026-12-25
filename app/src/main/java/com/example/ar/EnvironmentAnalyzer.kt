package com.example.ar

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.hypot

/**
 * محلل البيئة والإضاءة في الوقت الفعلي عبر CameraX (YUV_420_888).
 * يحلل كل إطار من الكاميرا (بتردد هادئ ~8Hz بدون أي ثقل على الأداء) لاستخراج:
 * 1) سطوع الغرفة الحقيقي (لضبط سطوع المجسم، المصابيح، وقوة الظل)
 * 2) درجة حرارة ولون الإضاءة المحيطة (لمطابقة ألوان المجسم مع الجو الحقيقي)
 * 3) اتجاه مصدر الضوء (لتوجيه الظل الواقعي على الطاولة بعيداً عن الضوء)
 * 4) لون السطح/الطاولة أسفل المجسم (لإضافة انعكاس لوني ناعم من السطح)
 * 5) خريطة العوائق البصرية عبر 12 عموداً (لتفادي الأكواب والكتب وحواف الجدران)
 * 6) تقدير خط أفق السطح من أعلى كثافة حواف أفقية
 */
class EnvironmentAnalyzer(
    private val onEnvironmentUpdate: (EnvironmentState) -> Unit,
) {
    private var lastAnalyzeMs = 0L
    private var smoothBrightness = 0.65f
    private var smoothTintR = 0.86f
    private var smoothTintG = 0.92f
    private var smoothTintB = 1.0f
    private var smoothSurfR = 0.28f
    private var smoothSurfG = 0.31f
    private var smoothSurfB = 0.38f
    private var smoothLightX = -0.35f
    private var smoothLightY = -0.78f
    private var smoothSurfaceRatio = 0.64f
    private val smoothObstacles = FloatArray(12)

    fun analyzeFrame(
        yBuffer: java.nio.ByteBuffer,
        uBuffer: java.nio.ByteBuffer?,
        vBuffer: java.nio.ByteBuffer?,
        width: Int,
        height: Int,
        yRowStride: Int,
        yPixelStride: Int,
        uRowStride: Int,
        uPixelStride: Int,
        vRowStride: Int,
        vPixelStride: Int,
        rotationDeg: Int,
        mirrored: Boolean,
    ) {
        val now = System.currentTimeMillis()
        if (now - lastAnalyzeMs < 130L || width < 32 || height < 32) return
        lastAnalyzeMs = now

        val cols = 12
        val rows = 10
        val sampleStepX = (width / cols).coerceAtLeast(1)
        val sampleStepY = (height / rows).coerceAtLeast(1)

        var totalLuma = 0f
        var count = 0
        var sumR = 0f
        var sumG = 0f
        var sumB = 0f

        var surfR = 0f
        var surfG = 0f
        var surfB = 0f
        var surfCount = 0

        var lightMomentX = 0f
        var lightMomentY = 0f
        var lightWeight = 0f

        val colEdges = FloatArray(cols)
        val colCounts = IntArray(cols)
        val rowHorizEdges = FloatArray(rows)

        val yLimit = yBuffer.limit()
        val uLimit = uBuffer?.limit() ?: 0
        val vLimit = vBuffer?.limit() ?: 0

        for (ry in 0 until rows) {
            val y = (ry * sampleStepY + sampleStepY / 2).coerceIn(0, height - 1)
            for (rx in 0 until cols) {
                val x = (rx * sampleStepX + sampleStepX / 2).coerceIn(0, width - 1)
                val yPos = y * yRowStride + x * yPixelStride
                if (yPos >= yLimit) continue

                val luma = (yBuffer.get(yPos).toInt() and 0xFF)
                val normX = x.toFloat() / width
                val normY = y.toFloat() / height
                val mapped = mapNormalizedRotation(normX, normY, rotationDeg, mirrored)

                val screenCol = (mapped.x * cols).toInt().coerceIn(0, cols - 1)
                val screenRow = (mapped.y * rows).toInt().coerceIn(0, rows - 1)

                totalLuma += luma
                count++

                // تقدير اتجاه مصدر الضوء باستخدام العزم المكاني للأجزاء الساطعة
                val brightW = (luma * luma).toFloat()
                lightMomentX += (mapped.x - 0.5f) * 2f * brightW
                lightMomentY += (mapped.y - 0.5f) * 2f * brightW
                lightWeight += brightW

                // تحويل YCbCr إلى RGB حقيقي لاستخراج لون إضاءة الغرفة ولون الطاولة
                var r = luma.toFloat()
                var g = luma.toFloat()
                var b = luma.toFloat()
                if (uBuffer != null && vBuffer != null) {
                    val uvX = x / 2
                    val uvY = y / 2
                    val uPos = uvY * uRowStride + uvX * uPixelStride
                    val vPos = uvY * vRowStride + uvX * vPixelStride
                    if (uPos < uLimit && vPos < vLimit) {
                        val cb = (uBuffer.get(uPos).toInt() and 0xFF) - 128
                        val cr = (vBuffer.get(vPos).toInt() and 0xFF) - 128
                        r = (luma + 1.402f * cr).coerceIn(0f, 255f)
                        g = (luma - 0.344136f * cb - 0.714136f * cr).coerceIn(0f, 255f)
                        b = (luma + 1.772f * cb).coerceIn(0f, 255f)
                    }
                }

                sumR += r
                sumG += g
                sumB += b

                // أخذ عينة من منطقة السطح السفلية (أسفل مكان حركة المجسم)
                if (mapped.y in 0.62f..0.92f) {
                    surfR += r
                    surfG += g
                    surfB += b
                    surfCount++
                }

                // قياس حدة الحواف في المشهد لاكتشاف العوائق وحافة الطاولة
                val xRight = (x + sampleStepX / 2).coerceAtMost(width - 1)
                val yDown = (y + sampleStepY / 2).coerceAtMost(height - 1)
                val rightPos = y * yRowStride + xRight * yPixelStride
                val downPos = yDown * yRowStride + x * yPixelStride
                val lumaR = if (rightPos < yLimit) yBuffer.get(rightPos).toInt() and 0xFF else luma
                val lumaD = if (downPos < yLimit) yBuffer.get(downPos).toInt() and 0xFF else luma
                val gx = abs(lumaR - luma).toFloat()
                val gy = abs(lumaD - luma).toFloat()
                val grad = hypot(gx, gy) / 140f

                // العوائق تهمنا أكثر في النطاق الذي يتحرك فوقه الكائن (0.48..0.84)
                if (mapped.y in 0.46f..0.84f) {
                    colEdges[screenCol] += grad
                    colCounts[screenCol]++
                }
                rowHorizEdges[screenRow] += gy / 120f
            }
        }

        if (count == 0) return

        val rawBrightness = ((totalLuma / count) / 255f).coerceIn(0.15f, 1.0f)
        val rawAvgR = (sumR / count) / 255f
        val rawAvgG = (sumG / count) / 255f
        val rawAvgB = (sumB / count) / 255f
        val maxC = maxOf(rawAvgR, rawAvgG, rawAvgB, 0.25f)
        // تطبيع لون الإضاءة مع الحفاظ على طابع الغرفة الحقيقي
        val targetTintR = (0.52f + 0.48f * (rawAvgR / maxC)).coerceIn(0.45f, 1.0f)
        val targetTintG = (0.52f + 0.48f * (rawAvgG / maxC)).coerceIn(0.45f, 1.0f)
        val targetTintB = (0.52f + 0.48f * (rawAvgB / maxC)).coerceIn(0.45f, 1.0f)

        val targetSurfR = if (surfCount > 0) (surfR / surfCount / 255f).coerceIn(0.1f, 0.9f) else 0.28f
        val targetSurfG = if (surfCount > 0) (surfG / surfCount / 255f).coerceIn(0.1f, 0.9f) else 0.31f
        val targetSurfB = if (surfCount > 0) (surfB / surfCount / 255f).coerceIn(0.1f, 0.9f) else 0.38f

        val rawLightX = if (lightWeight > 1f) (lightMomentX / lightWeight * 1.45f).coerceIn(-0.9f, 0.9f) else -0.35f
        val rawLightY = if (lightWeight > 1f) (lightMomentY / lightWeight - 0.35f).coerceIn(-0.95f, -0.25f) else -0.78f

        // تقدير خط السطح/الطاولة من الصف ذي أعلى حواف أفقية في النصف السفلي
        var bestRow = 6
        var bestEdge = -1f
        for (r in 4..8) {
            if (rowHorizEdges[r] > bestEdge) {
                bestEdge = rowHorizEdges[r]
                bestRow = r
            }
        }
        val targetSurfaceRatio = ((bestRow + 0.5f) / rows).coerceIn(0.48f, 0.76f)

        // تحديث متوسط متحرك سلس لمنع أي وميض في الإضاءة أو الظل
        val alpha = 0.22f
        smoothBrightness += (rawBrightness - smoothBrightness) * alpha
        smoothTintR += (targetTintR - smoothTintR) * alpha
        smoothTintG += (targetTintG - smoothTintG) * alpha
        smoothTintB += (targetTintB - smoothTintB) * alpha
        smoothSurfR += (targetSurfR - smoothSurfR) * alpha
        smoothSurfG += (targetSurfG - smoothSurfG) * alpha
        smoothSurfB += (targetSurfB - smoothSurfB) * alpha
        smoothLightX += (rawLightX - smoothLightX) * alpha
        smoothLightY += (rawLightY - smoothLightY) * alpha
        smoothSurfaceRatio += (targetSurfaceRatio - smoothSurfaceRatio) * 0.10f

        var maxObs = 0f
        for (c in 0 until cols) {
            val rawObs = if (colCounts[c] > 0) (colEdges[c] / colCounts[c]).coerceIn(0f, 1.5f) else 0f
            // طرح قيمة متوسطة لتصفية أرضية موحدة وإبراز العوائق البارزة فقط
            val normalizedObs = ((rawObs - 0.18f) * 1.65f).coerceIn(0f, 1f)
            smoothObstacles[c] += (normalizedObs - smoothObstacles[c]) * 0.25f
            if (smoothObstacles[c] > maxObs) maxObs = smoothObstacles[c]
        }

        val obstacleList = smoothObstacles.toList()
        onEnvironmentUpdate(
            EnvironmentState(
                isAnalyzed = true,
                ambientBrightness = smoothBrightness,
                ambientTint = Color(smoothTintR, smoothTintG, smoothTintB, 1f),
                surfaceColor = Color(smoothSurfR, smoothSurfG, smoothSurfB, 1f),
                lightDirX = smoothLightX,
                lightDirY = smoothLightY,
                estimatedSurfaceRatio = smoothSurfaceRatio,
                obstacleColumns = obstacleList,
                obstacleAhead = maxObs > 0.58f,
                colorHarmonyStrength = (0.45f + (1f - smoothBrightness) * 0.35f).coerceIn(0.4f, 0.85f),
            ),
        )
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
