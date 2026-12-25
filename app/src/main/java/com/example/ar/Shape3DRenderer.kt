package com.example.ar

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * محرك عرض ثلاثي الأبعاد حقيقي للرسم الأصلي للمستخدم (Extruded & Perspective-Projected 3D Mesh).
 * يحوّل خطوط المستخدم الفعلية إلى مجسم ثلاثي الأبعاد بعمق وتظليل وإضاءة متناغمة مع المحيط الحقيقي،
 * مع ظل موجّه عكس مصدر الضوء في الغرفة وانعكاس لوني ناعم من الطاولة،
 * وإضافات حيوية مناسبة لنوع الشكل (عجلات دوارة، مروحة طائرة، نوافذ مضيئة، عيون، ذيل).
 */
object Shape3DRenderer {

    private data class Vec3(val x: Float, val y: Float, val z: Float)
    private data class ProjectedPoint(val x: Float, val y: Float, val scale: Float, val z: Float)

    private const val FOV = 520f

    /**
     * يمزج لون المجسم مع لون إضاءة الغرفة الحقيقي وسطوعها ليبدو منسجماً مع المشهد.
     */
    fun harmonizeColor(
        base: Color,
        env: EnvironmentState,
        depthFactor: Float = 0f, // 0 = وجه أمامي, 1 = عمق خلفي
        enabled: Boolean = true,
    ): Color {
        if (!enabled || !env.isAnalyzed) {
            return lerp(base, Color(0xFF101528), depthFactor * 0.55f)
        }
        // دمج خفيف مع لون إضاءة الغرفة مع الحفاظ على حيوية الرسمة
        val tintStrength = (env.colorHarmonyStrength * 0.36f).coerceIn(0.12f, 0.38f)
        val tinted = Color(
            red = (base.red * (1f - tintStrength) + base.red * env.ambientTint.red * tintStrength).coerceIn(0f, 1f),
            green = (base.green * (1f - tintStrength) + base.green * env.ambientTint.green * tintStrength).coerceIn(0f, 1f),
            blue = (base.blue * (1f - tintStrength) + base.blue * env.ambientTint.blue * tintStrength).coerceIn(0f, 1f),
            alpha = base.alpha,
        )
        // تكييف السطوع: الغرف المعتمة تحافظ على وهج لطيف، الغرف المضيئة تظهر تبايناً واقعياً
        val exposure = (0.72f + env.ambientBrightness * 0.42f).coerceIn(0.68f, 1.12f)
        val lit = Color(
            red = (tinted.red * exposure).coerceIn(0f, 1f),
            green = (tinted.green * exposure).coerceIn(0f, 1f),
            blue = (tinted.blue * exposure).coerceIn(0f, 1f),
            alpha = tinted.alpha,
        )
        val shadowBase = lerp(Color(0xFF0A0D1C), env.surfaceColor, 0.35f)
        return lerp(lit, shadowBase, depthFactor * 0.62f)
    }

    /**
     * يرسم الظل الساقط على الطاولة باتجاه معاكس لمصدر الضوء الحقيقي في الغرفة.
     */
    fun DrawScope.drawEnvironmentCastShadow(
        cx: Float,
        groundY: Float,
        width: Float,
        popScale: Float,
        elevation: Float,
        env: EnvironmentState,
        harmonyEnabled: Boolean,
    ) {
        val dirX = if (harmonyEnabled && env.isAnalyzed) -env.lightDirX else 0.25f
        val shiftX = dirX * (24f + elevation * 0.28f) * popScale
        val softness = if (harmonyEnabled && env.isAnalyzed) {
            (1.18f - env.ambientBrightness * 0.36f).coerceIn(0.82f, 1.25f)
        } else 1f
        val shadowW = width * popScale * (1f - (elevation / 420f).coerceIn(0f, 0.35f)) * softness
        val shadowH = (26f + elevation * 0.04f) * popScale
        val baseShadowColor = if (harmonyEnabled && env.isAnalyzed) {
            lerp(Color.Black, env.surfaceColor, 0.22f)
        } else Color.Black

        val shadowAlpha = (0.48f - (elevation / 520f).coerceIn(0f, 0.25f)) *
            if (env.isAnalyzed) (0.72f + env.ambientBrightness * 0.32f).coerceIn(0.65f, 1.0f) else 0.85f

        val shadowCenterX = cx + shiftX
        // هالة ظل خارجية ناعمة
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    baseShadowColor.copy(alpha = shadowAlpha * 0.9f),
                    baseShadowColor.copy(alpha = shadowAlpha * 0.35f),
                    Color.Transparent,
                ),
                center = Offset(shadowCenterX, groundY),
                radius = (shadowW * 0.62f).coerceAtLeast(18f),
            ),
            topLeft = Offset(shadowCenterX - shadowW * 0.62f, groundY - shadowH * 0.72f),
            size = Size(shadowW * 1.24f, shadowH * 1.44f),
        )
        // نواة ظل التلامس الداكنة أسفل المجسم مباشرة
        drawOval(
            color = baseShadowColor.copy(alpha = (shadowAlpha * 0.75f).coerceIn(0f, 0.62f)),
            topLeft = Offset(cx + shiftX * 0.35f - shadowW * 0.36f, groundY - shadowH * 0.34f),
            size = Size(shadowW * 0.72f, shadowH * 0.68f),
        )
    }

    /**
     * يرسم المجسم ثلاثي الأبعاد المنبثق من خطوط المستخدم الأصلية مع إضاءة وتفاعل كامل مع المحيط.
     */
    fun DrawScope.drawExtruded3DObject(
        obj: LivingObject,
        anchorOffset: Offset,
        env: EnvironmentState,
        harmonyEnabled: Boolean,
    ) {
        val depthPersp = (1f + obj.zDepth * 0.24f).coerceIn(0.68f, 1.26f)
        val popScale = elasticPop(obj.transformProgress) * obj.scale * depthPersp
        val cx = obj.x + anchorOffset.x
        val baseY = obj.y + anchorOffset.y
        val cy = baseY + obj.suspensionOffset - obj.jumpHeight

        val groundY = when (obj.shape) {
            RecognizedShape.BIRD, RecognizedShape.PLANE, RecognizedShape.ROCKET, RecognizedShape.BUTTERFLY, RecognizedShape.SUN, RecognizedShape.STAR -> baseY + 150f * popScale
            RecognizedShape.CREATURE, RecognizedShape.HEART, RecognizedShape.FISH -> baseY + 88f * popScale
            else -> baseY + 62f * popScale
        }
        val elevation = (groundY - (cy + 58f * popScale)).coerceAtLeast(0f) + obj.jumpHeight * 0.65f

        drawEnvironmentCastShadow(
            cx = cx,
            groundY = groundY,
            width = 188f,
            popScale = popScale,
            elevation = elevation,
            env = env,
            harmonyEnabled = harmonyEnabled,
        )

        val allPts = obj.sourceStrokes.flatMap { it.points }
        if (allPts.size < 3) {
            // حالة احتياطية إذا كانت النقاط قليلة جداً
            val fallbackColor = harmonizeColor(obj.accentColor, env, 0f, harmonyEnabled)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, fallbackColor, lerp(fallbackColor, Color.Black, 0.5f)),
                    center = Offset(cx - 12f * popScale, cy - 12f * popScale),
                    radius = 56f * popScale,
                ),
                radius = 52f * popScale,
                center = Offset(cx, cy),
            )
            return
        }

        val minX = allPts.minOf { it.x }
        val maxX = allPts.maxOf { it.x }
        val minY = allPts.minOf { it.y }
        val maxY = allPts.maxOf { it.y }
        val srcW = (maxX - minX).coerceAtLeast(1f)
        val srcH = (maxY - minY).coerceAtLeast(1f)
        val srcCx = (minX + maxX) * 0.5f
        val srcCy = (minY + maxY) * 0.5f

        val targetExtent = 165f
        val normScale = (targetExtent / max(srcW, srcH)).coerceIn(0.28f, 1.8f)
        val halfW = (srcW * normScale * 0.5f).coerceIn(30f, 92f)
        val halfH = (srcH * normScale * 0.5f).coerceIn(26f, 82f)

        // دوران ثلاثي الأبعاد حي وواقعي يستجيب للاتجاه والحركة والطفو + حركة الشقلبة 360°
        val spinProgress = if (obj.spinTimer > 0f) (1f - (obj.spinTimer / 0.85f).coerceIn(0f, 1f)) else 0f
        val spinAngle = spinProgress * (2f * PI.toFloat())
        val yaw = obj.yawRad + sin(obj.phase * 1.4f) * 0.22f + spinAngle
        val pitch = obj.pitchRad + sin(obj.phase * 2.1f) * 0.08f
        val roll = when (obj.shape) {
            RecognizedShape.PLANE, RecognizedShape.ROCKET -> sin(obj.phase * 2.4f) * 0.14f
            RecognizedShape.BIRD, RecognizedShape.BUTTERFLY -> sin(obj.phase * 5.0f) * 0.10f
            RecognizedShape.BOAT, RecognizedShape.FISH -> sin(obj.phase * 3.4f) * 0.11f
            RecognizedShape.FLOWER, RecognizedShape.TREE -> sin(obj.phase * 2.8f) * 0.09f
            RecognizedShape.CAR -> sin(obj.phase * 12f) * 0.025f
            else -> sin(obj.phase * 3.0f) * 0.045f
        } + sin(spinAngle) * 0.35f
        val flipSign = if (obj.facingRight) 1f else -1f

        // سمك المجسم ثلاثي الأبعاد (يختلف قليلاً حسب نوع الشكل لإحساس واقعي)
        val extrusionDepth = when (obj.shape) {
            RecognizedShape.HOUSE, RecognizedShape.ROBOT -> 46f
            RecognizedShape.CAR, RecognizedShape.DINOSAUR, RecognizedShape.SNOWMAN -> 42f
            RecognizedShape.BOAT, RecognizedShape.ROCKET, RecognizedShape.TREE -> 36f
            RecognizedShape.CAT, RecognizedShape.DOG, RecognizedShape.CROWN -> 32f
            RecognizedShape.PLANE, RecognizedShape.FISH, RecognizedShape.SUN -> 28f
            RecognizedShape.BIRD, RecognizedShape.BUTTERFLY, RecognizedShape.STAR, RecognizedShape.HEART -> 24f
            RecognizedShape.FLOWER -> 20f
            RecognizedShape.CREATURE -> 36f
        }

        // تحضير نسخة مخففة من نقاط كل مسار لضمان سلاسة 60fps
        val normalizedStrokes = obj.sourceStrokes.map { stroke ->
            val sampled = resampleStroke(stroke.points, maxPoints = 32).map { p ->
                val lx = (p.x - srcCx) * normScale * flipSign
                val ly = (p.y - srcCy) * normScale
                // تحريك أطراف الأجنحة في حالة الطائر والفراشة
                val wingFlapY = if (obj.shape == RecognizedShape.BIRD || obj.shape == RecognizedShape.BUTTERFLY) {
                    val wingDist = abs(lx) / halfW.coerceAtLeast(1f)
                    if (wingDist > 0.32f) sin(obj.phase * 14f) * wingDist * 22f else 0f
                } else 0f
                Vec3(lx, ly + wingFlapY, 0f)
            }
            stroke to sampled
        }

        // مخروط ضوء أمامي متكيّف مع ظلمة الغرفة للسيارة أو الطائرة
        if (obj.shape == RecognizedShape.CAR && obj.headlightsOn) {
            val dimBoost = if (env.isAnalyzed) (1.35f - env.ambientBrightness * 0.9f).coerceIn(0.32f, 1.0f) else 0.72f
            val beamOrigin = project3D(
                Vec3(halfW * 0.92f * flipSign, halfH * 0.14f, extrusionDepth * 0.25f),
                yaw, pitch, roll, cx, cy, popScale,
            )
            val beamEndTop = Offset(beamOrigin.x + flipSign * 175f * popScale, beamOrigin.y - 42f * popScale)
            val beamEndBot = Offset(beamOrigin.x + flipSign * 175f * popScale, beamOrigin.y + 44f * popScale)
            val beam = Path().apply {
                moveTo(beamOrigin.x, beamOrigin.y)
                lineTo(beamEndTop.x, beamEndTop.y)
                lineTo(beamEndBot.x, beamEndBot.y)
                close()
            }
            drawPath(
                path = beam,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFFFFF6B0).copy(alpha = 0.55f * dimBoost),
                        Color.Transparent,
                    ),
                    startX = beamOrigin.x,
                    endX = beamEndTop.x,
                ),
            )
        }

        // إضاءة انعكاسية ناعمة من سطح الطاولة أسفل المجسم
        if (harmonyEnabled && env.isAnalyzed) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        env.surfaceColor.copy(alpha = 0.34f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy + halfH * 0.65f * popScale),
                    radius = max(halfW, halfH) * 1.15f * popScale,
                ),
                topLeft = Offset(cx - halfW * 1.1f * popScale, cy + halfH * 0.1f * popScale),
                size = Size(halfW * 2.2f * popScale, halfH * 1.0f * popScale),
            )
        }

        // 1) طبقة التظليل الخلفية المعمّقة (تملأ داخل المجسم وتمنحه جسماً حقيقياً لا مجرد أسلاك)
        val slices = 7
        for (i in 0 until slices) {
            val layerT = i.toFloat() / (slices - 1) // 0 = خلفي, 1 = أمامي
            val zOff = (layerT - 0.5f) * extrusionDepth
            val isFront = i == slices - 1
            val isBack = i == 0

            normalizedStrokes.forEach { (stroke, pts) ->
                if (pts.size < 2) return@forEach
                val projected = pts.map { v ->
                    project3D(Vec3(v.x, v.y, zOff), yaw, pitch, roll, cx, cy, popScale)
                }
                val path = buildPathFromProjected(projected)

                val strokeBaseColor = when (stroke.style) {
                    BrushStyle.FIRE -> lerp(Color(0xFFFF4D00), Color(0xFFFFD60A), layerT)
                    BrushStyle.RAINBOW -> lerp(stroke.color, Color(0xFF00F5D4), layerT * 0.4f)
                    else -> stroke.color
                }

                // تلوين كل طبقة عمق وفقاً لاتجاه الضوء الحقيقي ولون الغرفة
                val depthShade = (1f - layerT).coerceIn(0f, 1f)
                val layerColor = harmonizeColor(strokeBaseColor, env, depthShade * 0.92f, harmonyEnabled)
                val widthFactor = (1.65f + layerT * 0.95f) * popScale
                val thickness = (stroke.thickness * widthFactor).coerceIn(5f, 38f * popScale)

                // تعبئة خفيفة شبه شفافة للأشكال المغلقة لإظهار الكتلة الحقيقية
                val isClosed = hypot(pts.first().x - pts.last().x, pts.first().y - pts.last().y) < max(halfW, halfH) * 0.72f
                if (isClosed && (isBack || isFront || i == slices / 2)) {
                    val fillColor = if (isFront) {
                        harmonizeColor(strokeBaseColor, env, 0.14f, harmonyEnabled).copy(alpha = 0.52f)
                    } else {
                        harmonizeColor(strokeBaseColor, env, 0.72f, harmonyEnabled).copy(alpha = 0.32f)
                    }
                    drawPath(path = path, color = fillColor)
                }

                if (isFront) {
                    // هالة إضاءة محيطية خفيفة تتأقلم مع سطوع الغرفة
                    val glowAlpha = if (env.isAnalyzed) (0.42f - env.ambientBrightness * 0.24f).coerceIn(0.14f, 0.38f) else 0.28f
                    drawPath(
                        path = path,
                        color = layerColor.copy(alpha = glowAlpha),
                        style = Stroke(width = thickness * 2.15f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                // خط الطبقة المظللة ثلاثي الأبعاد
                drawPath(
                    path = path,
                    color = if (isFront) layerColor else layerColor.copy(alpha = 0.96f),
                    style = Stroke(width = thickness, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )

                // لمعة إضاءة علوية (Specular Rim) باتجاه الضوء الحقيقي في الغرفة على الوجه الأمامي فقط
                if (isFront) {
                    val lightTint = if (harmonyEnabled && env.isAnalyzed) lerp(Color.White, env.ambientTint, 0.45f) else Color.White
                    val highlightOffset = Offset(env.lightDirX * 2.6f * popScale, env.lightDirY * 2.2f * popScale)
                    val highlightPath = Path().apply {
                        addPath(path, highlightOffset)
                    }
                    drawPath(
                        path = highlightPath,
                        color = lightTint.copy(alpha = 0.78f),
                        style = Stroke(width = (thickness * 0.30f).coerceAtLeast(2.2f), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }

            // رسم أضلاع الربط الجانبية (Side Extrusion Ribbons) بين الوجه الخلفي والأمامي لإبراز السمك
            if (isBack) {
                normalizedStrokes.forEach { (stroke, pts) ->
                    val ribStep = max(1, pts.size / 8)
                    val ribColor = harmonizeColor(stroke.color, env, 0.68f, harmonyEnabled).copy(alpha = 0.58f)
                    for (k in pts.indices step ribStep) {
                        val p = pts[k]
                        val backPt = project3D(Vec3(p.x, p.y, -extrusionDepth * 0.5f), yaw, pitch, roll, cx, cy, popScale)
                        val frontPt = project3D(Vec3(p.x, p.y, extrusionDepth * 0.5f), yaw, pitch, roll, cx, cy, popScale)
                        drawLine(
                            color = ribColor,
                            start = Offset(backPt.x, backPt.y),
                            end = Offset(frontPt.x, frontPt.y),
                            strokeWidth = (stroke.thickness * 0.9f * popScale).coerceAtLeast(2.5f),
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
        }

        // 2) إضافات ثلاثية الأبعاد متحركة تلتصق تلقائياً بالمجسم حسب نوع الشكل المكتشف!
        drawSemantic3DAttachments(
            obj = obj,
            halfW = halfW,
            halfH = halfH,
            extrusionDepth = extrusionDepth,
            yaw = yaw,
            pitch = pitch,
            roll = roll,
            cx = cx,
            cy = cy,
            popScale = popScale,
            flipSign = flipSign,
            env = env,
            harmonyEnabled = harmonyEnabled,
        )
    }

    private fun DrawScope.drawSemantic3DAttachments(
        obj: LivingObject,
        halfW: Float,
        halfH: Float,
        extrusionDepth: Float,
        yaw: Float,
        pitch: Float,
        roll: Float,
        cx: Float,
        cy: Float,
        popScale: Float,
        flipSign: Float,
        env: EnvironmentState,
        harmonyEnabled: Boolean,
    ) {
        val frontZ = extrusionDepth * 0.54f
        val backZ = -extrusionDepth * 0.42f

        when (obj.shape) {
            RecognizedShape.CAR -> {
                // عجلات ثلاثية الأبعاد دوارة أسفل الهيكل الذي رسمه المستخدم
                val wheelPositions = listOf(
                    Vec3(-halfW * 0.56f, halfH * 0.72f, frontZ),
                    Vec3(halfW * 0.56f, halfH * 0.72f, frontZ),
                    Vec3(-halfW * 0.56f, halfH * 0.72f, backZ),
                    Vec3(halfW * 0.56f, halfH * 0.72f, backZ),
                )
                wheelPositions.forEachIndexed { idx, wp ->
                    val proj = project3D(wp, yaw, pitch, roll, cx, cy, popScale)
                    val isBackWheel = idx >= 2
                    val r = 24f * proj.scale * (if (isBackWheel) 0.90f else 1.0f)
                    val center = Offset(proj.x, proj.y)
                    rotate(degrees = obj.wheelRotation * 180f / PI.toFloat() * flipSign, pivot = center) {
                        drawCircle(
                            color = harmonizeColor(Color(0xFF1A2033), env, if (isBackWheel) 0.45f else 0.1f, harmonyEnabled),
                            radius = r,
                            center = center,
                        )
                        drawCircle(
                            color = harmonizeColor(Color(0xFFFFD60A), env, if (isBackWheel) 0.35f else 0f, harmonyEnabled),
                            radius = r * 0.54f,
                            center = center,
                        )
                        drawLine(
                            color = Color(0xFF0E1322),
                            start = Offset(center.x - r * 0.44f, center.y),
                            end = Offset(center.x + r * 0.44f, center.y),
                            strokeWidth = 3.5f * proj.scale,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = Color(0xFF0E1322),
                            start = Offset(center.x, center.y - r * 0.44f),
                            end = Offset(center.x, center.y + r * 0.44f),
                            strokeWidth = 3.5f * proj.scale,
                            cap = StrokeCap.Round,
                        )
                        drawCircle(Color(0xFF00F5D4), r * 0.18f, center)
                    }
                }
            }

            RecognizedShape.HOUSE -> {
                // نوافذ دافئة متوهجة تنير أكثر عندما تكون الغرفة مظلمة
                val glowFactor = if (env.isAnalyzed) (1.25f - env.ambientBrightness * 0.7f).coerceIn(0.45f, 1.0f) else 0.85f
                val winColor = if (obj.headlightsOn) Color(0xFFFFF3B0).copy(alpha = glowFactor) else Color(0xFFB5A05A)
                listOf(-halfW * 0.34f, halfW * 0.34f).forEach { wx ->
                    val proj = project3D(Vec3(wx, halfH * 0.12f, frontZ), yaw, pitch, roll, cx, cy, popScale)
                    val s = 20f * proj.scale
                    drawRoundRect(
                        color = winColor,
                        topLeft = Offset(proj.x - s * 0.5f, proj.y - s * 0.5f),
                        size = Size(s, s),
                        cornerRadius = CornerRadius(4f * proj.scale, 4f * proj.scale),
                    )
                    drawRoundRect(
                        color = Color(0xFFFFFFFF).copy(alpha = 0.65f),
                        topLeft = Offset(proj.x - s * 0.5f, proj.y - s * 0.5f),
                        size = Size(s, s),
                        cornerRadius = CornerRadius(4f * proj.scale, 4f * proj.scale),
                        style = Stroke(width = 2f * proj.scale),
                    )
                }
            }

            RecognizedShape.PLANE -> {
                // مروحة دوارة في مقدمة الطائرة ثلاثية الأبعاد
                val nose = project3D(Vec3(halfW * 0.96f * flipSign, 0f, frontZ * 0.5f), yaw, pitch, roll, cx, cy, popScale)
                val propH = (16f + abs(sin(obj.phase * 42f)) * 30f) * nose.scale
                drawLine(
                    color = Color.White.copy(alpha = 0.92f),
                    start = Offset(nose.x, nose.y - propH),
                    end = Offset(nose.x, nose.y + propH),
                    strokeWidth = 5.5f * nose.scale,
                    cap = StrokeCap.Round,
                )
                drawCircle(Color(0xFFFFD60A), 6.5f * nose.scale, Offset(nose.x, nose.y))
            }

            RecognizedShape.BIRD -> {
                val eye = project3D(Vec3(halfW * 0.42f * flipSign, -halfH * 0.14f, frontZ), yaw, pitch, roll, cx, cy, popScale)
                drawCircle(Color.White, 8f * eye.scale, Offset(eye.x, eye.y))
                drawCircle(Color(0xFF0D1025), 4f * eye.scale, Offset(eye.x + flipSign * 1.5f, eye.y))
                val beakTip = project3D(Vec3(halfW * 0.98f * flipSign, -halfH * 0.02f, frontZ * 0.6f), yaw, pitch, roll, cx, cy, popScale)
                drawCircle(Color(0xFFFFD60A), 6f * beakTip.scale, Offset(beakTip.x, beakTip.y))
            }

            RecognizedShape.CAT, RecognizedShape.DOG -> {
                // عيون حية ترمش فوق الوجه الأمامي + لمعان
                val blink = (obj.phase % 3.4f) > 3.24f
                val eyeY = -halfH * 0.16f
                listOf(-halfW * 0.22f, halfW * 0.22f).forEach { ex ->
                    val proj = project3D(Vec3(ex, eyeY, frontZ), yaw, pitch, roll, cx, cy, popScale)
                    if (blink) {
                        drawLine(
                            Color.White,
                            Offset(proj.x - 8f * proj.scale, proj.y),
                            Offset(proj.x + 8f * proj.scale, proj.y),
                            strokeWidth = 3f * proj.scale,
                            cap = StrokeCap.Round,
                        )
                    } else {
                        drawCircle(Color.White, 9.5f * proj.scale, Offset(proj.x, proj.y))
                        drawCircle(Color(0xFF0D1025), 4.8f * proj.scale, Offset(proj.x + flipSign * 1.8f, proj.y))
                        drawCircle(Color.White, 2f * proj.scale, Offset(proj.x - 1.5f, proj.y - 2f))
                    }
                }
            }

            RecognizedShape.FLOWER -> {
                val center = project3D(Vec3(0f, -halfH * 0.34f, frontZ), yaw, pitch, roll, cx, cy, popScale)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFF3A0), Color(0xFFFFD60A), Color.Transparent),
                        center = Offset(center.x, center.y),
                        radius = 30f * center.scale,
                    ),
                    radius = 30f * center.scale,
                    center = Offset(center.x, center.y),
                )
            }

            RecognizedShape.ROCKET -> {
                // لهب متوهج متحرك أسفل الصاروخ الفضائي
                val flameLen = (26f + abs(sin(obj.phase * 28f)) * 24f) * popScale
                val base = project3D(Vec3(0f, halfH * 0.88f, 0f), yaw, pitch, roll, cx, cy, popScale)
                val flamePath = Path().apply {
                    moveTo(base.x - 16f * popScale, base.y)
                    lineTo(base.x, base.y + flameLen)
                    lineTo(base.x + 16f * popScale, base.y)
                    close()
                }
                drawPath(flamePath, color = Color(0xFFFF6B00))
                drawCircle(Color(0xFFFFD60A), 10f * popScale, Offset(base.x, base.y + 8f * popScale))
            }

            RecognizedShape.FISH -> {
                val eye = project3D(Vec3(halfW * 0.45f * flipSign, -halfH * 0.10f, frontZ), yaw, pitch, roll, cx, cy, popScale)
                drawCircle(Color.White, 9f * eye.scale, Offset(eye.x, eye.y))
                drawCircle(Color(0xFF0D1025), 4.5f * eye.scale, Offset(eye.x + flipSign * 1.5f, eye.y))
            }

            RecognizedShape.ROBOT -> {
                val eyeColor = if (obj.headlightsOn) Color(0xFF00F5D4) else Color(0xFFFF2E93)
                listOf(-halfW * 0.24f, halfW * 0.24f).forEach { ex ->
                    val proj = project3D(Vec3(ex, -halfH * 0.30f, frontZ), yaw, pitch, roll, cx, cy, popScale)
                    val s = 16f * proj.scale
                    drawRoundRect(eyeColor, Offset(proj.x - s * 0.5f, proj.y - s * 0.5f), Size(s, s * 0.7f), CornerRadius(3f, 3f))
                }
            }

            RecognizedShape.SUN, RecognizedShape.STAR, RecognizedShape.CROWN, RecognizedShape.HEART -> {
                val center = project3D(Vec3(0f, -halfH * 0.08f, frontZ), yaw, pitch, roll, cx, cy, popScale)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFF3A0).copy(alpha = 0.85f), Color.Transparent),
                        center = Offset(center.x, center.y),
                        radius = 36f * center.scale,
                    ),
                    radius = 36f * center.scale,
                    center = Offset(center.x, center.y),
                )
            }

            RecognizedShape.CREATURE,
            RecognizedShape.TREE,
            RecognizedShape.BUTTERFLY,
            RecognizedShape.DINOSAUR,
            RecognizedShape.BOAT,
            RecognizedShape.SNOWMAN,
            -> {
                // عيون سحرية نابضة على الوجه الأمامي مع هالة طاقة منسجمة مع المحيط
                val blink = (obj.phase % 2.9f) > 2.75f
                listOf(-18f, 18f).forEach { ex ->
                    val proj = project3D(Vec3(ex, -8f, frontZ), yaw, pitch, roll, cx, cy, popScale)
                    if (blink) {
                        drawLine(
                            Color.White,
                            Offset(proj.x - 7f * proj.scale, proj.y),
                            Offset(proj.x + 7f * proj.scale, proj.y),
                            strokeWidth = 3f * proj.scale,
                            cap = StrokeCap.Round,
                        )
                    } else {
                        drawCircle(Color.White, 9.5f * proj.scale, Offset(proj.x, proj.y))
                        drawCircle(Color(0xFF0D1025), 4.8f * proj.scale, Offset(proj.x + flipSign * 1.5f, proj.y))
                    }
                }
            }
        }
    }

    private fun project3D(
        v: Vec3,
        yaw: Float,
        pitch: Float,
        roll: Float,
        cx: Float,
        cy: Float,
        scale: Float,
    ): ProjectedPoint {
        // 1) دوران Yaw حول المحور Y
        val cosY = cos(yaw)
        val sinY = sin(yaw)
        val x1 = v.x * cosY + v.z * sinY
        val z1 = -v.x * sinY + v.z * cosY
        val y1 = v.y

        // 2) دوران Pitch حول المحور X
        val cosP = cos(pitch)
        val sinP = sin(pitch)
        val y2 = y1 * cosP - z1 * sinP
        val z2 = y1 * sinP + z1 * cosP

        // 3) دوران Roll حول المحور Z
        val cosR = cos(roll)
        val sinR = sin(roll)
        val x3 = x1 * cosR - y2 * sinR
        val y3 = x1 * sinR + y2 * cosR

        val persp = (FOV / (FOV + z2 * scale).coerceAtLeast(120f)).coerceIn(0.65f, 1.45f)
        return ProjectedPoint(
            x = cx + x3 * scale * persp,
            y = cy + y3 * scale * persp,
            scale = scale * persp,
            z = z2,
        )
    }

    private fun buildPathFromProjected(points: List<ProjectedPoint>): Path {
        val path = Path()
        if (points.isEmpty()) return path
        path.moveTo(points.first().x, points.first().y)
        for (i in 1 until points.size - 1) {
            val cur = points[i]
            val nxt = points[i + 1]
            path.quadraticTo(cur.x, cur.y, (cur.x + nxt.x) * 0.5f, (cur.y + nxt.y) * 0.5f)
        }
        path.lineTo(points.last().x, points.last().y)
        return path
    }

    private fun resampleStroke(points: List<DrawPoint>, maxPoints: Int): List<DrawPoint> {
        if (points.size <= maxPoints) return points
        val step = (points.size - 1).toFloat() / (maxPoints - 1)
        return List(maxPoints) { i ->
            val idx = (i * step).toInt().coerceIn(0, points.lastIndex)
            points[idx]
        }
    }

    private fun elasticPop(t: Float): Float {
        if (t >= 1f) return 1f
        val c4 = (2.0 * PI / 3.0).toFloat()
        return if (t <= 0f) 0f else (Math.pow(2.0, (-9.0 * t)).toFloat() * sin((t * 9f - 0.75f) * c4) + 1f).coerceIn(0.15f, 1.25f)
    }
}
