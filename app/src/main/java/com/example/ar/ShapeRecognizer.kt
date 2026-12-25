package com.example.ar

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * محرك التعرّف الهندسي الاحتياطي داخل الجهاز (يُستخدم فقط عند انقطاع الإنترنت أو كمساعد سريع)،
 * ويضم 19 قالب تتبّع غنياً ومتنوعاً لوضع التحدي.
 */
object ShapeRecognizer {

    fun recognize(strokes: List<StrokePath>): RecognizedShape = recognizeDetailed(strokes).shape

    fun recognizeDetailed(strokes: List<StrokePath>): ShapeRecognitionResult {
        val allPoints = strokes.flatMap { it.points }
        if (allPoints.size < 4) return ShapeRecognitionResult(RecognizedShape.CREATURE, 0.55f)

        val minX = allPoints.minOf { it.x }
        val maxX = allPoints.maxOf { it.x }
        val minY = allPoints.minOf { it.y }
        val maxY = allPoints.maxOf { it.y }
        val width = (maxX - minX).coerceAtLeast(1f)
        val height = (maxY - minY).coerceAtLeast(1f)
        val aspect = width / height

        val topBandPoints = allPoints.filter { it.y < minY + height * 0.30f }
        val bottomBandPoints = allPoints.filter { it.y > minY + height * 0.72f }
        val midBandPoints = allPoints.filter { it.y in (minY + height * 0.30f)..(minY + height * 0.72f) }

        val topSpread = if (topBandPoints.isNotEmpty()) {
            (topBandPoints.maxOf { it.x } - topBandPoints.minOf { it.x }) / width
        } else 0f
        val bottomLeftCount = bottomBandPoints.count { it.x < minX + width * 0.45f }
        val bottomRightCount = bottomBandPoints.count { it.x > minX + width * 0.55f }
        val bottomMidCount = bottomBandPoints.count { it.x in (minX + width * 0.40f)..(minX + width * 0.60f) }

        val hasTwoWheels = bottomLeftCount >= 2 && bottomRightCount >= 2 &&
            (bottomLeftCount + bottomRightCount) >= bottomMidCount * 1.15f
        val hasRoofPeak = topSpread < 0.58f && topBandPoints.size >= 2
        val isWideHorizontal = aspect > 1.32f
        val isCompactOrRound = aspect in 0.72f..1.30f
        val isTall = aspect < 0.76f

        val closedLoopCount = strokes.count { stroke ->
            if (stroke.points.size < 6) false
            else {
                val dist = hypot(
                    stroke.points.first().x - stroke.points.last().x,
                    stroke.points.first().y - stroke.points.last().y,
                )
                dist < maxOf(width, height) * 0.32f
            }
        }

        val midSpread = if (midBandPoints.isNotEmpty()) {
            (midBandPoints.maxOf { it.x } - midBandPoints.minOf { it.x }) / width
        } else 0f

        val centerX = (minX + maxX) * 0.5f
        val leftCount = allPoints.count { it.x < centerX }
        val rightCount = allPoints.count { it.x >= centerX }
        val symmetry = 1f - abs(leftCount - rightCount).toFloat() / allPoints.size.coerceAtLeast(1)
        val avgNormY = allPoints.map { (it.y - minY) / height }.average().toFloat()
        val strokeCount = strokes.size
        val topPeaks = countTwoEarPeaks(topBandPoints, minX, width)

        val scores = mutableMapOf<RecognizedShape, Float>()
        scores[RecognizedShape.CAR] =
            (if (isWideHorizontal) 0.38f else 0f) +
            (if (hasTwoWheels) 0.42f else 0f) +
            (if (avgNormY > 0.52f) 0.12f else 0f) +
            (if (strokeCount >= 3) 0.12f else 0f) +
            (if (closedLoopCount >= 2 && aspect > 1.0f) 0.25f else 0f)

        scores[RecognizedShape.HOUSE] =
            (if (hasRoofPeak) 0.40f else 0f) +
            (if (isCompactOrRound) 0.25f else 0f) +
            (if (symmetry > 0.65f) 0.18f else 0f) +
            (if (strokeCount >= 2) 0.15f else 0f) -
            (if (topPeaks) 0.35f else 0f)

        scores[RecognizedShape.PLANE] =
            (if (aspect > 1.60f) 0.48f else 0f) +
            (if (midSpread > 0.76f) 0.30f else 0f) +
            (if (!hasTwoWheels) 0.12f else 0f)

        scores[RecognizedShape.ROCKET] =
            (if (isTall && hasRoofPeak) 0.50f else 0f) +
            (if (symmetry > 0.68f && isTall) 0.22f else 0f)

        scores[RecognizedShape.CAT] =
            (if (topPeaks) 0.48f else 0f) +
            (if (closedLoopCount >= 1) 0.25f else 0f) +
            (if (isCompactOrRound) 0.18f else 0f) +
            (if (symmetry > 0.62f) 0.12f else 0f)

        scores[RecognizedShape.FLOWER] =
            (if (isTall) 0.44f else 0f) +
            (if (closedLoopCount >= 1 || strokeCount >= 3) 0.25f else 0f) +
            (if (avgNormY < 0.48f) 0.20f else 0f)

        scores[RecognizedShape.SUN] =
            (if (isCompactOrRound && closedLoopCount >= 1 && strokeCount >= 4) 0.52f else 0f) +
            (if (symmetry > 0.72f) 0.22f else 0f)

        scores[RecognizedShape.TREE] =
            (if (isTall && avgNormY < 0.46f && strokeCount <= 3) 0.46f else 0f) +
            (if (symmetry > 0.65f) 0.18f else 0f)

        scores[RecognizedShape.FISH] =
            (if (isWideHorizontal && closedLoopCount >= 1 && !hasTwoWheels) 0.46f else 0f) +
            (if (strokeCount <= 2) 0.16f else 0f)

        scores[RecognizedShape.BIRD] =
            (if (aspect in 1.15f..1.65f) 0.34f else 0f) +
            (if (topBandPoints.size >= midBandPoints.size * 0.4f) 0.25f else 0f) +
            (if (!hasTwoWheels) 0.14f else 0f) +
            (if (closedLoopCount <= 1) 0.10f else 0f)

        scores[RecognizedShape.HEART] =
            (if (topPeaks && isCompactOrRound && strokeCount <= 2) 0.52f else 0f) +
            (if (symmetry > 0.72f) 0.20f else 0f)

        scores[RecognizedShape.STAR] =
            (if (closedLoopCount >= 1 && isCompactOrRound && strokeCount == 1) 0.38f else 0f) +
            (if (symmetry > 0.68f) 0.16f else 0f)

        scores[RecognizedShape.ROBOT] =
            (if (isTall && closedLoopCount >= 2 && strokeCount >= 3) 0.48f else 0f) +
            (if (symmetry > 0.70f) 0.18f else 0f)

        scores[RecognizedShape.BOAT] =
            (if (isWideHorizontal && hasRoofPeak && !hasTwoWheels) 0.48f else 0f) +
            (if (avgNormY > 0.54f) 0.15f else 0f)

        scores[RecognizedShape.DOG] =
            (if (strokeCount >= 2 && aspect in 0.95f..1.35f) 0.34f else 0f) +
            (if (closedLoopCount >= 1 && !topPeaks) 0.18f else 0f) +
            (if (avgNormY in 0.45f..0.60f) 0.14f else 0f)

        val best = scores.maxByOrNull { it.value }
        return if (best == null || best.value < 0.45f) {
            ShapeRecognitionResult(RecognizedShape.CREATURE, 0.60f, isFromAi = false)
        } else {
            val confidence = (0.50f + best.value * 0.42f).coerceIn(0.52f, 0.94f)
            ShapeRecognitionResult(best.key, confidence, isFromAi = false)
        }
    }

    private fun countTwoEarPeaks(topPoints: List<DrawPoint>, minX: Float, width: Float): Boolean {
        if (topPoints.size < 4) return false
        val left = topPoints.count { it.x < minX + width * 0.38f }
        val center = topPoints.count { it.x in (minX + width * 0.38f)..(minX + width * 0.62f) }
        val right = topPoints.count { it.x > minX + width * 0.62f }
        return left >= 2 && right >= 2 && center <= (left + right) / 2
    }

    /**
     * 19 قالب تتبّع شفاف ومتنوع لوضع التحدي (إحداثيات مطبّعة 0..1).
     */
    val challengeTemplates: List<ChallengeTemplate> = listOf(
        // 1. سيارة / شاحنة وحشية
        ChallengeTemplate(
            shape = RecognizedShape.CAR,
            normalizedPaths = listOf(
                listOf(
                    Offset(0.18f, 0.56f), Offset(0.24f, 0.45f), Offset(0.38f, 0.43f),
                    Offset(0.46f, 0.33f), Offset(0.68f, 0.33f), Offset(0.76f, 0.44f),
                    Offset(0.84f, 0.48f), Offset(0.84f, 0.56f), Offset(0.18f, 0.56f),
                ),
                circlePath(Offset(0.32f, 0.58f), 0.085f),
                circlePath(Offset(0.70f, 0.58f), 0.085f),
            ),
        ),
        // 2. صاروخ فضائي
        ChallengeTemplate(
            shape = RecognizedShape.ROCKET,
            normalizedPaths = listOf(
                listOf(
                    Offset(0.50f, 0.18f), Offset(0.62f, 0.34f), Offset(0.62f, 0.62f),
                    Offset(0.38f, 0.62f), Offset(0.38f, 0.34f), Offset(0.50f, 0.18f),
                ),
                listOf(Offset(0.38f, 0.52f), Offset(0.28f, 0.66f), Offset(0.38f, 0.62f)),
                listOf(Offset(0.62f, 0.52f), Offset(0.72f, 0.66f), Offset(0.62f, 0.62f)),
                circlePath(Offset(0.50f, 0.41f), 0.055f),
            ),
        ),
        // 3. منزل
        ChallengeTemplate(
            shape = RecognizedShape.HOUSE,
            normalizedPaths = listOf(
                listOf(Offset(0.22f, 0.42f), Offset(0.50f, 0.24f), Offset(0.78f, 0.42f)),
                listOf(Offset(0.27f, 0.42f), Offset(0.27f, 0.66f), Offset(0.73f, 0.66f), Offset(0.73f, 0.42f)),
                listOf(Offset(0.44f, 0.66f), Offset(0.44f, 0.53f), Offset(0.56f, 0.53f), Offset(0.56f, 0.66f)),
            ),
        ),
        // 4. طائرة
        ChallengeTemplate(
            shape = RecognizedShape.PLANE,
            normalizedPaths = listOf(
                listOf(
                    Offset(0.14f, 0.48f), Offset(0.82f, 0.48f), Offset(0.88f, 0.44f),
                    Offset(0.80f, 0.41f), Offset(0.22f, 0.41f), Offset(0.14f, 0.34f), Offset(0.14f, 0.48f),
                ),
                listOf(Offset(0.44f, 0.44f), Offset(0.56f, 0.28f), Offset(0.62f, 0.44f)),
                listOf(Offset(0.42f, 0.48f), Offset(0.54f, 0.62f), Offset(0.60f, 0.48f)),
            ),
        ),
        // 5. قارب شراعي
        ChallengeTemplate(
            shape = RecognizedShape.BOAT,
            normalizedPaths = listOf(
                listOf(Offset(0.18f, 0.54f), Offset(0.82f, 0.54f), Offset(0.72f, 0.66f), Offset(0.28f, 0.66f), Offset(0.18f, 0.54f)),
                listOf(Offset(0.50f, 0.54f), Offset(0.50f, 0.26f), Offset(0.74f, 0.50f), Offset(0.50f, 0.50f)),
            ),
        ),
        // 6. روبوت ذكي
        ChallengeTemplate(
            shape = RecognizedShape.ROBOT,
            normalizedPaths = listOf(
                listOf(Offset(0.36f, 0.24f), Offset(0.64f, 0.24f), Offset(0.64f, 0.40f), Offset(0.36f, 0.40f), Offset(0.36f, 0.24f)),
                listOf(Offset(0.32f, 0.42f), Offset(0.68f, 0.42f), Offset(0.68f, 0.64f), Offset(0.32f, 0.64f), Offset(0.32f, 0.42f)),
                listOf(Offset(0.40f, 0.64f), Offset(0.40f, 0.72f)),
                listOf(Offset(0.60f, 0.64f), Offset(0.60f, 0.72f)),
                circlePath(Offset(0.44f, 0.32f), 0.03f),
                circlePath(Offset(0.56f, 0.32f), 0.03f),
            ),
        ),
        // 7. قطة
        ChallengeTemplate(
            shape = RecognizedShape.CAT,
            normalizedPaths = listOf(
                circlePath(Offset(0.50f, 0.46f), 0.18f),
                listOf(Offset(0.34f, 0.36f), Offset(0.36f, 0.22f), Offset(0.44f, 0.31f)),
                listOf(Offset(0.56f, 0.31f), Offset(0.64f, 0.22f), Offset(0.66f, 0.36f)),
            ),
        ),
        // 8. كلب مرح
        ChallengeTemplate(
            shape = RecognizedShape.DOG,
            normalizedPaths = listOf(
                circlePath(Offset(0.50f, 0.44f), 0.16f),
                listOf(Offset(0.34f, 0.36f), Offset(0.24f, 0.50f), Offset(0.30f, 0.58f), Offset(0.36f, 0.48f)),
                listOf(Offset(0.66f, 0.36f), Offset(0.76f, 0.50f), Offset(0.70f, 0.58f), Offset(0.64f, 0.48f)),
                circlePath(Offset(0.50f, 0.50f), 0.045f),
            ),
        ),
        // 9. سمكة ملونة
        ChallengeTemplate(
            shape = RecognizedShape.FISH,
            normalizedPaths = listOf(
                listOf(
                    Offset(0.26f, 0.46f), Offset(0.42f, 0.34f), Offset(0.64f, 0.36f),
                    Offset(0.76f, 0.46f), Offset(0.64f, 0.56f), Offset(0.42f, 0.58f), Offset(0.26f, 0.46f),
                ),
                listOf(Offset(0.26f, 0.46f), Offset(0.14f, 0.34f), Offset(0.14f, 0.58f), Offset(0.26f, 0.46f)),
                circlePath(Offset(0.62f, 0.43f), 0.028f),
            ),
        ),
        // 10. فراشة ملونة
        ChallengeTemplate(
            shape = RecognizedShape.BUTTERFLY,
            normalizedPaths = listOf(
                listOf(Offset(0.50f, 0.30f), Offset(0.50f, 0.64f)),
                circlePath(Offset(0.32f, 0.38f), 0.13f),
                circlePath(Offset(0.68f, 0.38f), 0.13f),
                circlePath(Offset(0.35f, 0.56f), 0.10f),
                circlePath(Offset(0.65f, 0.56f), 0.10f),
            ),
        ),
        // 11. ديناصور مرح
        ChallengeTemplate(
            shape = RecognizedShape.DINOSAUR,
            normalizedPaths = listOf(
                listOf(
                    Offset(0.16f, 0.62f), Offset(0.32f, 0.52f), Offset(0.54f, 0.50f),
                    Offset(0.64f, 0.28f), Offset(0.80f, 0.28f), Offset(0.80f, 0.36f),
                    Offset(0.68f, 0.38f), Offset(0.64f, 0.62f), Offset(0.58f, 0.72f),
                    Offset(0.44f, 0.72f), Offset(0.42f, 0.62f), Offset(0.16f, 0.62f),
                ),
            ),
        ),
        // 12. طائر
        ChallengeTemplate(
            shape = RecognizedShape.BIRD,
            normalizedPaths = listOf(
                listOf(Offset(0.18f, 0.48f), Offset(0.32f, 0.34f), Offset(0.48f, 0.46f), Offset(0.66f, 0.32f), Offset(0.82f, 0.46f)),
                listOf(Offset(0.28f, 0.48f), Offset(0.44f, 0.56f), Offset(0.66f, 0.54f), Offset(0.78f, 0.48f)),
            ),
        ),
        // 13. زهرة
        ChallengeTemplate(
            shape = RecognizedShape.FLOWER,
            normalizedPaths = listOf(
                circlePath(Offset(0.50f, 0.36f), 0.08f),
                circlePath(Offset(0.50f, 0.24f), 0.07f),
                circlePath(Offset(0.61f, 0.33f), 0.07f),
                circlePath(Offset(0.39f, 0.33f), 0.07f),
                listOf(Offset(0.50f, 0.44f), Offset(0.50f, 0.69f)),
            ),
        ),
        // 14. شمس مشرقة
        ChallengeTemplate(
            shape = RecognizedShape.SUN,
            normalizedPaths = buildList {
                add(circlePath(Offset(0.50f, 0.46f), 0.14f))
                for (i in 0 until 8) {
                    val a = i * (PI / 4.0)
                    add(
                        listOf(
                            Offset(0.50f + (cos(a) * 0.19f).toFloat(), 0.46f + (sin(a) * 0.135f).toFloat()),
                            Offset(0.50f + (cos(a) * 0.29f).toFloat(), 0.46f + (sin(a) * 0.20f).toFloat()),
                        ),
                    )
                }
            },
        ),
        // 15. نجمة سحرية
        ChallengeTemplate(
            shape = RecognizedShape.STAR,
            normalizedPaths = listOf(starPath(Offset(0.50f, 0.46f), 0.26f, 0.11f)),
        ),
        // 16. قلب متوهج
        ChallengeTemplate(
            shape = RecognizedShape.HEART,
            normalizedPaths = listOf(heartPath(Offset(0.50f, 0.48f), 0.24f)),
        ),
        // 17. شجرة خضراء
        ChallengeTemplate(
            shape = RecognizedShape.TREE,
            normalizedPaths = listOf(
                circlePath(Offset(0.50f, 0.34f), 0.18f),
                listOf(Offset(0.45f, 0.48f), Offset(0.45f, 0.70f), Offset(0.55f, 0.70f), Offset(0.55f, 0.48f)),
            ),
        ),
        // 18. تاج ملكي
        ChallengeTemplate(
            shape = RecognizedShape.CROWN,
            normalizedPaths = listOf(
                listOf(
                    Offset(0.20f, 0.58f), Offset(0.20f, 0.36f), Offset(0.36f, 0.48f),
                    Offset(0.50f, 0.28f), Offset(0.64f, 0.48f), Offset(0.80f, 0.36f),
                    Offset(0.80f, 0.58f), Offset(0.20f, 0.58f),
                ),
            ),
        ),
        // 19. رجل ثلج
        ChallengeTemplate(
            shape = RecognizedShape.SNOWMAN,
            normalizedPaths = listOf(
                circlePath(Offset(0.50f, 0.28f), 0.085f),
                circlePath(Offset(0.50f, 0.45f), 0.12f),
                circlePath(Offset(0.50f, 0.64f), 0.15f),
            ),
        ),
    )

    private fun circlePath(center: Offset, radius: Float, steps: Int = 20): List<Offset> {
        return List(steps + 1) { i ->
            val a = (i.toFloat() / steps) * (2.0 * PI)
            Offset(
                x = center.x + (cos(a) * radius).toFloat(),
                y = center.y + (sin(a) * radius * 0.72f).toFloat(),
            )
        }
    }

    private fun starPath(center: Offset, outerR: Float, innerR: Float): List<Offset> {
        return List(11) { i ->
            val r = if (i % 2 == 0) outerR else innerR
            val a = -PI / 2.0 + i * (PI / 5.0)
            Offset(
                x = center.x + (cos(a) * r).toFloat(),
                y = center.y + (sin(a) * r * 0.74f).toFloat(),
            )
        }
    }

    private fun heartPath(center: Offset, scale: Float): List<Offset> {
        return List(28) { i ->
            val t = (i.toFloat() / 27f) * (2.0 * PI)
            val hx = 16.0 * Math.pow(sin(t), 3.0)
            val hy = -(13.0 * cos(t) - 5.0 * cos(2 * t) - 2.0 * cos(3 * t) - cos(4 * t))
            Offset(
                x = center.x + (hx / 18.0 * scale).toFloat(),
                y = center.y + (hy / 22.0 * scale).toFloat(),
            )
        }
    }
}
