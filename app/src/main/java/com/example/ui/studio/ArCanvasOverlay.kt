package com.example.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import com.example.ar.AnimationEngine.drawLivingObject
import com.example.ar.AppMode
import com.example.ar.BrushStyle
import com.example.ar.ChallengeTemplate
import com.example.ar.DrawingEngine
import com.example.ar.HandGesture
import com.example.ar.Particle
import com.example.ar.ParticleKind
import com.example.ar.StrokePath
import com.example.ar.SurfaceState
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonOrange
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val RainbowBrushColors = listOf(
    Color(0xFFFF2E93),
    Color(0xFFFF6B00),
    Color(0xFFFFD60A),
    Color(0xFF70FF00),
    Color(0xFF00F5D4),
    Color(0xFF3A86FF),
    Color(0xFF8A4FFF),
)

private val ChallengeDashEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
private val ChalkDashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 5f, 4f, 6f), 0f)

private val HandBoneConnections = listOf(
    0 to 1, 1 to 2, 2 to 3, 3 to 4,         // الإبهام
    0 to 5, 5 to 6, 6 to 7, 7 to 8,         // السبابة
    5 to 9, 9 to 10, 10 to 11, 11 to 12,    // الوسطى
    9 to 13, 13 to 14, 14 to 15, 15 to 16,  // البنصر
    13 to 17, 17 to 18, 18 to 19, 19 to 20, // الخنصر
    0 to 17,                                // قاعدة الكف
)

/**
 * طبقة الواقع المعزز التفاعلية فوق الكاميرا (محسّنة لأداء 60fps بتخزين المسارات المنعّمة مؤقتاً).
 * تدعم الرسم الحر + النقر والسحب والتكبير بإصبعين على الكائن الكرتوني الحي.
 */
@Composable
fun ArCanvasOverlay(
    uiState: StudioUiState,
    surfaceState: SurfaceState,
    showArGrid: Boolean,
    glowIntensity: Float,
    environmentHarmonyEnabled: Boolean,
    onCanvasSizeChanged: (Float, Float) -> Unit,
    onStrokeStart: (Offset) -> Unit,
    onStrokeDrag: (Offset) -> Unit,
    onStrokeEnd: () -> Unit,
    onObjectTap: (Offset) -> Unit,
    onObjectDrag: (Offset) -> Unit,
    onObjectScale: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasLivingObject = uiState.livingObject != null

    // تخزين مسارات بيزيه للخطوط المكتملة لتفادي إعادة الحساب في كل إطار
    val cachedPaths = remember(uiState.strokes) {
        uiState.strokes.associate { stroke ->
            stroke.id to DrawingEngine.buildSmoothPath(stroke.points)
        }
    }

    val gestureModifier = if (hasLivingObject) {
        Modifier
            .pointerInput(Unit) {
                detectTapGestures(onTap = { pos -> onObjectTap(pos) })
            }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    if (kotlin.math.abs(zoom - 1f) > 0.01f) {
                        onObjectScale(zoom)
                    }
                    if (pan.getDistance() > 1.5f) {
                        onObjectDrag(centroid)
                    }
                }
            }
    } else {
        Modifier.pointerInput(uiState.activeGesture) {
            detectDragGestures(
                onDragStart = { offset -> onStrokeStart(offset) },
                onDrag = { change, _ ->
                    change.consume()
                    onStrokeDrag(change.position)
                },
                onDragEnd = { onStrokeEnd() },
                onDragCancel = { onStrokeEnd() },
            )
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                onCanvasSizeChanged(size.width.toFloat(), size.height.toFloat())
            }
            .then(gestureModifier),
    ) {
        val anchor = Offset(surfaceState.anchorOffsetX, surfaceState.anchorOffsetY)
        val env = uiState.environmentState

        if (showArGrid) {
            drawPerspectiveSurfaceGrid(surfaceState, env, environmentHarmonyEnabled)
        }

        if (uiState.mode == AppMode.CHALLENGE && !hasLivingObject) {
            drawChallengeGuide(uiState.currentChallenge)
        }

        if (!hasLivingObject) {
            uiState.strokes.forEach { stroke ->
                val basePath = cachedPaths[stroke.id] ?: DrawingEngine.buildSmoothPath(stroke.points)
                val shiftedPath = if (anchor.x != 0f || anchor.y != 0f) {
                    Path().apply {
                        addPath(basePath, anchor)
                    }
                } else {
                    basePath
                }
                drawStyledPath(shiftedPath, stroke, glowIntensity)
            }
            uiState.activeStroke?.let { active ->
                val activePath = DrawingEngine.buildSmoothPath(active.points, anchor.x, anchor.y)
                drawStyledPath(activePath, active, glowIntensity)
            }
        }

        // رسم جميع الأصدقاء (المرافقين + الشكل الرئيسي) مرتبين حسب العمق zDepth
        val allCharacters = buildList {
            addAll(uiState.companions)
            uiState.livingObject?.let { add(it) }
        }.sortedBy { it.zDepth }
        allCharacters.forEach { character ->
            drawLivingObject(character, anchor, env, environmentHarmonyEnabled)
        }

        uiState.particles.forEach { p ->
            drawParticle(p)
        }

        val isMediaPipeActive = uiState.handState.usingMediaPipe && uiState.handState.landmarksNormalized.size >= 21
        val effectiveGesture = if (isMediaPipeActive) uiState.handState.detectedGesture else uiState.activeGesture

        // رسم الهيكل العظمي المضيء لليد (21 مفصلاً) في الوقت الفعلي لتأكيد دقة التتبّع
        if (!hasLivingObject && isMediaPipeActive) {
            drawHandSkeletonOverlay(
                landmarks = uiState.handState.landmarksNormalized,
                gesture = effectiveGesture,
                drawColor = uiState.selectedColor,
            )
        }

        uiState.cursorPosition?.let { cursor ->
            if (!hasLivingObject) {
                val cursorColor = when (effectiveGesture) {
                    HandGesture.ERASE -> Color(0xFFFF3B5C)
                    HandGesture.PAUSE, HandGesture.PINCH -> NeonGold
                    HandGesture.CLEAR -> Color(0xFFFF3B5C)
                    else -> uiState.selectedColor
                }
                val outerRadius = when (effectiveGesture) {
                    HandGesture.ERASE -> 56f
                    HandGesture.DRAW -> 44f
                    else -> 38f
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(cursorColor.copy(alpha = 0.72f), Color.Transparent),
                        center = cursor,
                        radius = outerRadius,
                    ),
                    radius = outerRadius,
                    center = cursor,
                )
                drawCircle(
                    color = Color.White,
                    radius = if (effectiveGesture == HandGesture.ERASE) 12f else 9f,
                    center = cursor,
                )
                drawCircle(
                    color = cursorColor,
                    radius = if (effectiveGesture == HandGesture.ERASE) 26f else 18f,
                    center = cursor,
                    style = Stroke(width = 3.5f),
                )
            }
        }
    }
}

private fun DrawScope.drawHandSkeletonOverlay(
    landmarks: List<Offset>,
    gesture: HandGesture,
    drawColor: Color,
) {
    val boneColor = when (gesture) {
        HandGesture.DRAW -> drawColor
        HandGesture.ERASE, HandGesture.CLEAR -> Color(0xFFFF3B5C)
        HandGesture.PINCH -> NeonGold
        HandGesture.PAUSE -> NeonGold.copy(alpha = 0.85f)
    }

    val points = landmarks.map { Offset(it.x * size.width, it.y * size.height) }

    // خطوط عظام اليد المتوهجة
    HandBoneConnections.forEach { (startIdx, endIdx) ->
        if (startIdx < points.size && endIdx < points.size) {
            drawLine(
                color = boneColor.copy(alpha = 0.28f),
                start = points[startIdx],
                end = points[endIdx],
                strokeWidth = 9f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = boneColor.copy(alpha = 0.82f),
                start = points[startIdx],
                end = points[endIdx],
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )
        }
    }

    // المفاصل الـ 21
    points.forEachIndexed { idx, pt ->
        val isKeyTip = idx == 8 || (gesture == HandGesture.ERASE && idx == 12) || (gesture == HandGesture.PINCH && idx == 4)
        if (isKeyTip) {
            drawCircle(
                color = boneColor.copy(alpha = 0.35f),
                radius = 22f,
                center = pt,
                style = Stroke(width = 3f),
            )
            drawCircle(
                color = Color.White,
                radius = 7f,
                center = pt,
            )
        } else {
            drawCircle(
                color = boneColor,
                radius = 5.5f,
                center = pt,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = 2.5f,
                center = pt,
            )
        }
    }
}

private fun DrawScope.drawPerspectiveSurfaceGrid(
    surfaceState: SurfaceState,
    env: com.example.ar.EnvironmentState,
    harmonyEnabled: Boolean,
) {
    val blendedRatio = if (harmonyEnabled && env.isAnalyzed) {
        surfaceState.horizonRatio * 0.65f + env.estimatedSurfaceRatio * 0.35f
    } else surfaceState.horizonRatio
    val horizonY = size.height * blendedRatio
    val baseGridColor = if (surfaceState.isDetected) NeonCyan else NeonGold
    val gridColor = if (harmonyEnabled && env.isAnalyzed) {
        androidx.compose.ui.graphics.lerp(baseGridColor, env.ambientTint, 0.30f)
    } else baseGridColor
    val baseAlpha = if (surfaceState.isDetected) 0.24f else 0.14f
    val shiftX = surfaceState.tiltX * 55f

    drawLine(
        brush = Brush.horizontalGradient(
            listOf(Color.Transparent, gridColor.copy(alpha = baseAlpha * 1.9f), Color.Transparent),
        ),
        start = Offset(0f, horizonY),
        end = Offset(size.width, horizonY),
        strokeWidth = 2.5f,
    )

    val rows = 8
    for (i in 1..rows) {
        val t = i.toFloat() / rows
        val y = horizonY + (size.height - horizonY) * (t * t)
        drawLine(
            color = gridColor.copy(alpha = baseAlpha * (0.35f + t * 0.65f)),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.2f + t * 1.2f,
        )
    }

    val vanishX = size.width * 0.5f + shiftX
    for (i in -5..5) {
        val topX = vanishX + i * (size.width * 0.055f)
        val botX = vanishX + i * (size.width * 0.26f)
        drawLine(
            color = gridColor.copy(alpha = baseAlpha),
            start = Offset(topX, horizonY),
            end = Offset(botX, size.height),
            strokeWidth = 1.6f,
        )
    }
}

private fun DrawScope.drawChallengeGuide(template: ChallengeTemplate) {
    template.normalizedPaths.forEach { pts ->
        if (pts.size < 2) return@forEach
        val path = Path().apply {
            moveTo(pts.first().x * size.width, pts.first().y * size.height)
            for (i in 1 until pts.size) {
                lineTo(pts[i].x * size.width, pts[i].y * size.height)
            }
        }
        drawPath(
            path = path,
            color = NeonCyan.copy(alpha = 0.26f),
            style = Stroke(width = 18f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = ChallengeDashEffect),
        )
        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.68f),
            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = ChallengeDashEffect),
        )
    }
}

private fun DrawScope.drawStyledPath(
    path: Path,
    stroke: StrokePath,
    glowMultiplier: Float,
) {
    if (stroke.points.isEmpty()) return
    val glow = (stroke.glowIntensity * glowMultiplier).coerceIn(0.1f, 2f)

    when (stroke.style) {
        BrushStyle.NEON -> {
            drawPath(
                path = path,
                color = stroke.color.copy(alpha = 0.24f * glow.coerceAtMost(1.3f)),
                style = Stroke(width = stroke.thickness * (3.2f + glow), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = path,
                color = stroke.color.copy(alpha = 0.62f),
                style = Stroke(width = stroke.thickness * 1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.92f),
                style = Stroke(width = stroke.thickness * 0.62f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        BrushStyle.RAINBOW -> {
            val brush = Brush.linearGradient(colors = RainbowBrushColors)
            drawPath(
                path = path,
                brush = brush,
                alpha = 0.36f * glow.coerceAtMost(1.3f),
                style = Stroke(width = stroke.thickness * 3.1f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = path,
                brush = brush,
                style = Stroke(width = stroke.thickness * 1.25f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        BrushStyle.FIRE -> {
            drawPath(
                path = path,
                color = Color(0xFFFF1E00).copy(alpha = 0.38f),
                style = Stroke(width = stroke.thickness * 3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = path,
                color = NeonOrange,
                style = Stroke(width = stroke.thickness * 1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = path,
                color = NeonGold,
                style = Stroke(width = stroke.thickness * 0.72f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        BrushStyle.CHALK -> {
            drawPath(
                path = path,
                color = stroke.color.copy(alpha = 0.85f),
                style = Stroke(width = stroke.thickness * 1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = ChalkDashEffect),
            )
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.35f),
                style = Stroke(width = stroke.thickness * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        BrushStyle.LASER -> {
            drawPath(
                path = path,
                color = stroke.color.copy(alpha = 0.55f),
                style = Stroke(width = stroke.thickness * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = path,
                color = Color.White,
                style = Stroke(width = (stroke.thickness * 0.38f).coerceAtLeast(3f), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

private fun DrawScope.drawParticle(p: Particle) {
    val c = p.color.copy(alpha = p.alpha)
    when (p.kind) {
        ParticleKind.STAR -> {
            rotate(degrees = p.rotation, pivot = Offset(p.x, p.y)) {
                val star = Path().apply {
                    for (i in 0 until 8) {
                        val r = if (i % 2 == 0) p.size else p.size * 0.38f
                        val angle = (i * PI / 4.0)
                        val px = p.x + (cos(angle) * r).toFloat()
                        val py = p.y + (sin(angle) * r).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(star, color = c)
            }
        }
        ParticleKind.CONFETTI -> {
            rotate(degrees = p.rotation, pivot = Offset(p.x, p.y)) {
                drawRect(
                    color = c,
                    topLeft = Offset(p.x - p.size * 0.5f, p.y - p.size * 0.25f),
                    size = androidx.compose.ui.geometry.Size(p.size, p.size * 0.5f),
                )
            }
        }
        ParticleKind.SMOKE, ParticleKind.DUST -> {
            drawCircle(color = c.copy(alpha = p.alpha * 0.52f), radius = p.size, center = Offset(p.x, p.y))
        }
        ParticleKind.BUBBLE -> {
            drawCircle(color = c.copy(alpha = p.alpha * 0.22f), radius = p.size, center = Offset(p.x, p.y))
            drawCircle(color = c.copy(alpha = p.alpha * 0.85f), radius = p.size, center = Offset(p.x, p.y), style = Stroke(width = 2.6f))
            drawCircle(color = Color.White.copy(alpha = p.alpha * 0.82f), radius = p.size * 0.26f, center = Offset(p.x - p.size * 0.34f, p.y - p.size * 0.34f))
        }
        ParticleKind.SNOW -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = p.alpha), Color.Transparent),
                    center = Offset(p.x, p.y),
                    radius = p.size * 1.4f,
                ),
                radius = p.size * 1.4f,
                center = Offset(p.x, p.y),
            )
        }
        else -> {
            drawCircle(color = c, radius = p.size * 0.6f, center = Offset(p.x, p.y))
        }
    }
}
