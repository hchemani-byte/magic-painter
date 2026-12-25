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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * محرك الحركة والفيزياء والجزيئات + راسم الكائنات الكرتونية ثلاثية الأبعاد المبهجة.
 */
object AnimationEngine {

    fun spawnTransformBurst(x: Float, y: Float, baseColor: Color): List<Particle> {
        val colors = listOf(
            Color(0xFFFFD60A),
            Color(0xFF00F5D4),
            Color(0xFFFF2E93),
            Color(0xFF70FF00),
            baseColor,
            Color.White,
        )
        return List(48) { i ->
            val angle = (i / 48.0 * 2.0 * PI).toFloat() + Random.nextFloat() * 0.25f
            val speed = 130f + Random.nextFloat() * 340f
            val kind = when {
                i % 4 == 0 -> ParticleKind.STAR
                i % 3 == 0 -> ParticleKind.CONFETTI
                else -> ParticleKind.SPARK
            }
            Particle(
                x = x,
                y = y,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed - 60f,
                size = 6f + Random.nextFloat() * 14f,
                color = colors[i % colors.size],
                alpha = 1f,
                life = 0f,
                maxLife = 0.75f + Random.nextFloat() * 0.7f,
                rotation = Random.nextFloat() * 360f,
                kind = kind,
            )
        }
    }

    fun spawnDustBurst(x: Float, y: Float, count: Int = 10): List<Particle> {
        return List(count) {
            val angle = -Random.nextFloat() * PI.toFloat()
            val speed = 40f + Random.nextFloat() * 110f
            Particle(
                x = x,
                y = y,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed - 15f,
                size = 10f + Random.nextFloat() * 18f,
                color = Color(0xFFD8E4FF),
                alpha = 0.65f,
                life = 0f,
                maxLife = 0.45f + Random.nextFloat() * 0.35f,
                kind = ParticleKind.DUST,
            )
        }
    }

    fun spawnExhaustSmoke(x: Float, y: Float, facingRight: Boolean): Particle {
        val dir = if (facingRight) -1f else 1f
        return Particle(
            x = x,
            y = y,
            vx = dir * (28f + Random.nextFloat() * 44f),
            vy = -(35f + Random.nextFloat() * 48f),
            size = 9f + Random.nextFloat() * 12f,
            color = Color(0xFFE6ECF8),
            alpha = 0.52f,
            life = 0f,
            maxLife = 0.72f + Random.nextFloat() * 0.35f,
            kind = ParticleKind.SMOKE,
        )
    }

    fun spawnAtmosphereParticle(
        atmosphere: ArAtmosphere,
        canvasWidth: Float,
        canvasHeight: Float,
    ): Particle? {
        val w = canvasWidth.coerceAtLeast(300f)
        val h = canvasHeight.coerceAtLeast(400f)
        val rainbow = listOf(Color(0xFF00F5D4), Color(0xFFFFD60A), Color(0xFFFF2E93), Color(0xFF70FF00), Color(0xFF3A86FF))
        return when (atmosphere) {
            ArAtmosphere.NONE -> null
            ArAtmosphere.STARS -> Particle(
                x = Random.nextFloat() * w,
                y = Random.nextFloat() * h * 0.72f,
                vx = (Random.nextFloat() - 0.5f) * 28f,
                vy = -(22f + Random.nextFloat() * 38f),
                size = 7f + Random.nextFloat() * 9f,
                color = if (Random.nextBoolean()) Color(0xFFFFD60A) else Color(0xFF00F5D4),
                alpha = 0.92f,
                life = 0f,
                maxLife = 1.6f + Random.nextFloat() * 1.1f,
                rotation = Random.nextFloat() * 360f,
                kind = ParticleKind.STAR,
            )
            ArAtmosphere.BUBBLES -> Particle(
                x = Random.nextFloat() * w,
                y = h * 0.88f,
                vx = (Random.nextFloat() - 0.5f) * 44f,
                vy = -(78f + Random.nextFloat() * 68f),
                size = 12f + Random.nextFloat() * 18f,
                color = rainbow[Random.nextInt(rainbow.size)],
                alpha = 0.78f,
                life = 0f,
                maxLife = 2.6f + Random.nextFloat() * 1.4f,
                kind = ParticleKind.BUBBLE,
            )
            ArAtmosphere.SNOW -> Particle(
                x = Random.nextFloat() * w,
                y = 40f,
                vx = (Random.nextFloat() - 0.5f) * 34f,
                vy = 62f + Random.nextFloat() * 58f,
                size = 5f + Random.nextFloat() * 7f,
                color = Color(0xFFEAF6FF),
                alpha = 0.88f,
                life = 0f,
                maxLife = 3.2f + Random.nextFloat() * 1.4f,
                kind = ParticleKind.SNOW,
            )
            ArAtmosphere.CONFETTI -> Particle(
                x = Random.nextFloat() * w,
                y = 30f,
                vx = (Random.nextFloat() - 0.5f) * 75f,
                vy = 115f + Random.nextFloat() * 95f,
                size = 10f + Random.nextFloat() * 8f,
                color = rainbow[Random.nextInt(rainbow.size)],
                alpha = 0.95f,
                life = 0f,
                maxLife = 2.2f + Random.nextFloat() * 1.0f,
                rotation = Random.nextFloat() * 360f,
                kind = ParticleKind.CONFETTI,
            )
        }
    }

    data class PhysicsStepResult(
        val obj: LivingObject,
        val spawnedParticles: List<Particle>,
        val collidedEdge: Boolean,
        val avoidedObstacle: Boolean = false,
    )

    fun stepLivingObject(
        obj: LivingObject,
        dt: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        surfaceHorizonRatio: Float,
        environment: EnvironmentState = EnvironmentState(),
        harmonyEnabled: Boolean = true,
    ): PhysicsStepResult {
        val safeDt = dt.coerceIn(0.008f, 0.05f)
        val newPhase = obj.phase + safeDt
        val progress = (obj.transformProgress + safeDt * 2.1f).coerceAtMost(1f)
        val spawnPulse = (obj.spawnPulse - safeDt * 1.8f).coerceAtLeast(0f)
        val boost = (obj.boostTimer - safeDt).coerceAtLeast(0f)
        val boostFactor = if (boost > 0f) 1.95f else 1f

        val marginX = (canvasWidth * 0.19f).coerceAtLeast(95f)
        val blendedHorizon = if (harmonyEnabled && environment.isAnalyzed) {
            surfaceHorizonRatio * 0.65f + environment.estimatedSurfaceRatio * 0.35f
        } else surfaceHorizonRatio

        // عمق ثلاثي الأبعاد يتحرك بنعومة لإظهار المنظور الحقيقي فوق الطاولة
        var nzDepth = obj.zDepth
        var nvzDepth = obj.vzDepth
        if (obj.shape != RecognizedShape.HOUSE && obj.shape != RecognizedShape.FLOWER && obj.shape != RecognizedShape.TREE && obj.shape != RecognizedShape.SNOWMAN) {
            nzDepth += nvzDepth * safeDt
            if (nzDepth > 0.48f) { nzDepth = 0.48f; nvzDepth = -abs(nvzDepth) }
            else if (nzDepth < -0.52f) { nzDepth = -0.52f; nvzDepth = abs(nvzDepth) }
        }

        val groundY = canvasHeight * ((blendedHorizon + 0.14f + nzDepth * 0.08f).coerceIn(0.50f, 0.78f))
        val skyY = canvasHeight * (0.33f - nzDepth * 0.05f)

        var nx = obj.x
        var ny = obj.y
        var nvx = obj.vx
        var nvy = obj.vy
        var facingRight = obj.facingRight
        var wheelRot = obj.wheelRotation
        var suspension = obj.suspensionOffset
        var jumpH = obj.jumpHeight
        var jumpV = obj.jumpVelocity
        var nextJumpT = obj.nextJumpTimer - safeDt
        val spinT = (obj.spinTimer - safeDt).coerceAtLeast(0f)
        val greetingT = (obj.greetingTimer - safeDt).coerceAtLeast(0f)
        var attractX = obj.attractTargetX
        var bounced = false
        var avoidedObstacle = false
        var bounceCount = obj.bounceCount
        val particles = mutableListOf<Particle>()

        // انجذاب لطيف نحو النقطة التي لمسها الطفل في ساحة اللعب
        if (attractX != null) {
            val dx = attractX - nx
            if (abs(dx) < 36f) {
                attractX = null
            } else {
                nvx = if (dx > 0f) abs(nvx).coerceAtLeast(155f) else -abs(nvx).coerceAtLeast(155f)
                facingRight = dx > 0f
            }
        }

        // فيزياء القفز بالجاذبية داخل الفضاء الذي تم التعرّف عليه
        val gravity = 1120f
        if (jumpH > 0f || jumpV > 0f) {
            jumpH += jumpV * safeDt
            jumpV -= gravity * safeDt
            if (jumpH <= 0f) {
                jumpH = 0f
                if (jumpV < -120f) {
                    particles += spawnDustBurst(nx, groundY + 38f, 7)
                }
                jumpV = 0f
                suspension = 8f
            }
        } else if (nextJumpT <= 0f) {
            // قفزة مرحة متكررة في الفضاء المكتشف مع ومضة شرارات خفيفة
            jumpV = when (obj.shape) {
                RecognizedShape.HOUSE -> 250f
                RecognizedShape.FLOWER -> 270f
                RecognizedShape.CAR -> 380f
                else -> 430f
            }
            nextJumpT = 1.65f + Random.nextFloat() * 1.45f
            particles += spawnDustBurst(nx, groundY + 36f, 5)
        }

        // فحص العوائق الحقيقية من الكاميرا أمام اتجاه حركة المجسم
        if (harmonyEnabled && environment.isAnalyzed && environment.obstacleColumns.size == 12 &&
            obj.shape != RecognizedShape.HOUSE && obj.shape != RecognizedShape.FLOWER &&
            obj.shape != RecognizedShape.TREE && obj.shape != RecognizedShape.SNOWMAN &&
            obj.shape != RecognizedShape.PLANE && obj.shape != RecognizedShape.BIRD &&
            obj.shape != RecognizedShape.ROCKET && obj.shape != RecognizedShape.BUTTERFLY &&
            obj.shape != RecognizedShape.SUN && obj.shape != RecognizedShape.STAR &&
            obj.shape != RecognizedShape.HEART
        ) {
            val lookAheadX = (nx + (if (nvx >= 0f) 92f else -92f)).coerceIn(0f, canvasWidth - 1f)
            val col = ((lookAheadX / canvasWidth.coerceAtLeast(1f)) * 12f).toInt().coerceIn(0, 11)
            val curCol = ((nx / canvasWidth.coerceAtLeast(1f)) * 12f).toInt().coerceIn(0, 11)
            val aheadDensity = environment.obstacleColumns[col]
            val hereDensity = environment.obstacleColumns[curCol]
            if (aheadDensity > 0.68f && aheadDensity > hereDensity + 0.16f && nx in (marginX * 1.1f)..(canvasWidth - marginX * 1.1f)) {
                nvx = -nvx
                facingRight = nvx >= 0f
                avoidedObstacle = true
                particles += spawnDustBurst(nx, groundY + 34f, 8)
            }
        }

        when (obj.shape) {
            RecognizedShape.CAR -> {
                nx += nvx * boostFactor * safeDt
                ny += (groundY - ny) * (safeDt * 8f)
                wheelRot += nvx * boostFactor * safeDt * 0.048f
                suspension = sin(newPhase * (if (boost > 0f) 24f else 14f)) * (if (boost > 0f) 7.5f else 4.2f)

                if (nx > canvasWidth - marginX && nvx > 0f) {
                    nx = canvasWidth - marginX
                    nvx = -abs(nvx)
                    facingRight = false
                    bounced = true
                    bounceCount++
                    particles += spawnDustBurst(nx + 35f, groundY + 42f, 12)
                } else if (nx < marginX && nvx < 0f) {
                    nx = marginX
                    nvx = abs(nvx)
                    facingRight = true
                    bounced = true
                    bounceCount++
                    particles += spawnDustBurst(nx - 35f, groundY + 42f, 12)
                }

                if (Random.nextFloat() < if (boost > 0f) 0.55f else 0.24f) {
                    val exhaustX = if (facingRight) nx - 86f else nx + 86f
                    particles += spawnExhaustSmoke(exhaustX, ny - 6f + suspension, facingRight)
                }
            }

            RecognizedShape.PLANE -> {
                nx += nvx * 1.25f * boostFactor * safeDt
                ny = skyY + sin(newPhase * 2.2f) * 32f
                if (nx > canvasWidth - marginX * 0.8f && nvx > 0f) {
                    nvx = -abs(nvx)
                    facingRight = false
                    bounced = true
                } else if (nx < marginX * 0.8f && nvx < 0f) {
                    nvx = abs(nvx)
                    facingRight = true
                    bounced = true
                }
                if (Random.nextFloat() < 0.5f) {
                    val tailX = if (facingRight) nx - 72f else nx + 72f
                    particles += Particle(
                        x = tailX,
                        y = ny + 4f,
                        vx = if (facingRight) -20f else 20f,
                        vy = (Random.nextFloat() - 0.5f) * 14f,
                        size = 8f + Random.nextFloat() * 9f,
                        color = if (boost > 0f) Color(0xFFFFD60A) else Color(0x88E8F8FF),
                        alpha = 0.72f,
                        life = 0f,
                        maxLife = 0.65f,
                        kind = ParticleKind.SMOKE,
                    )
                }
            }

            RecognizedShape.BIRD -> {
                nx += nvx * 0.92f * boostFactor * safeDt
                ny = skyY + 26f + sin(newPhase * 4.2f) * 28f
                if (nx > canvasWidth - marginX * 0.85f && nvx > 0f) {
                    nvx = -abs(nvx)
                    facingRight = false
                    bounced = true
                } else if (nx < marginX * 0.85f && nvx < 0f) {
                    nvx = abs(nvx)
                    facingRight = true
                    bounced = true
                }
                if (Random.nextFloat() < 0.14f) {
                    particles += Particle(
                        x = nx,
                        y = ny,
                        vx = (Random.nextFloat() - 0.5f) * 40f,
                        vy = -25f,
                        size = 8f,
                        color = Color(0xFF00F5D4),
                        alpha = 0.9f,
                        life = 0f,
                        maxLife = 0.6f,
                        kind = ParticleKind.STAR,
                    )
                }
            }

            RecognizedShape.CAT, RecognizedShape.DOG -> {
                nx += nvx * 0.68f * boostFactor * safeDt
                ny += (groundY - ny) * (safeDt * 8f)
                suspension = -abs(sin(newPhase * 9.5f)) * 18f
                if (nx > canvasWidth - marginX && nvx > 0f) {
                    nvx = -abs(nvx)
                    facingRight = false
                    bounced = true
                    particles += spawnDustBurst(nx, groundY + 34f, 6)
                } else if (nx < marginX && nvx < 0f) {
                    nvx = abs(nvx)
                    facingRight = true
                    bounced = true
                    particles += spawnDustBurst(nx, groundY + 34f, 6)
                }
            }

            RecognizedShape.HOUSE -> {
                nx += nvx * 0.24f * boostFactor * safeDt
                ny += (groundY - 12f - ny) * (safeDt * 5f)
                suspension = sin(newPhase * 2.5f) * 2.5f
                if (nx > canvasWidth - marginX && nvx > 0f) {
                    nvx = -abs(nvx); facingRight = false; bounced = true
                } else if (nx < marginX && nvx < 0f) {
                    nvx = abs(nvx); facingRight = true; bounced = true
                }
                if (Random.nextFloat() < 0.22f) {
                    particles += Particle(
                        x = nx + 42f,
                        y = ny - jumpH - 102f,
                        vx = 18f + Random.nextFloat() * 16f,
                        vy = -(48f + Random.nextFloat() * 35f),
                        size = 11f + Random.nextFloat() * 12f,
                        color = Color(0xFFEAF0FF),
                        alpha = 0.55f,
                        life = 0f,
                        maxLife = 1.15f,
                        kind = ParticleKind.SMOKE,
                    )
                }
            }

            RecognizedShape.FLOWER -> {
                nx += nvx * 0.28f * boostFactor * safeDt
                ny += (groundY - 8f - ny) * (safeDt * 5f)
                suspension = sin(newPhase * 3.0f) * 4f
                if (nx > canvasWidth - marginX && nvx > 0f) {
                    nvx = -abs(nvx); facingRight = false; bounced = true
                } else if (nx < marginX && nvx < 0f) {
                    nvx = abs(nvx); facingRight = true; bounced = true
                }
                if (Random.nextFloat() < 0.16f) {
                    particles += Particle(
                        x = nx + (Random.nextFloat() - 0.5f) * 70f,
                        y = ny - jumpH - 75f,
                        vx = (Random.nextFloat() - 0.5f) * 26f,
                        vy = -(30f + Random.nextFloat() * 30f),
                        size = 7f,
                        color = Color(0xFFFFD60A),
                        alpha = 0.9f,
                        life = 0f,
                        maxLife = 0.9f,
                        kind = ParticleKind.STAR,
                    )
                }
            }

            RecognizedShape.ROCKET -> {
                nx += nvx * 1.15f * boostFactor * safeDt
                ny = skyY - 12f + sin(newPhase * 2.8f) * 38f
                if (nx > canvasWidth - marginX * 0.8f && nvx > 0f) { nvx = -abs(nvx); facingRight = false; bounced = true }
                else if (nx < marginX * 0.8f && nvx < 0f) { nvx = abs(nvx); facingRight = true; bounced = true }
                if (Random.nextFloat() < 0.55f) {
                    particles += Particle(
                        x = nx,
                        y = ny + 56f,
                        vx = (Random.nextFloat() - 0.5f) * 30f,
                        vy = 110f + Random.nextFloat() * 75f,
                        size = 10f + Random.nextFloat() * 10f,
                        color = if (Random.nextBoolean()) Color(0xFFFF6B00) else Color(0xFFFFD60A),
                        alpha = 0.92f,
                        life = 0f,
                        maxLife = 0.55f,
                        kind = ParticleKind.FLAME,
                    )
                }
            }

            RecognizedShape.BUTTERFLY, RecognizedShape.SUN, RecognizedShape.STAR, RecognizedShape.HEART -> {
                nx += nvx * 0.72f * boostFactor * safeDt
                ny = skyY + 18f + sin(newPhase * 3.6f) * 34f
                if (nx > canvasWidth - marginX * 0.85f && nvx > 0f) { nvx = -abs(nvx); facingRight = false; bounced = true }
                else if (nx < marginX * 0.85f && nvx < 0f) { nvx = abs(nvx); facingRight = true; bounced = true }
                if (Random.nextFloat() < 0.22f) {
                    particles += Particle(
                        x = nx + (Random.nextFloat() - 0.5f) * 44f,
                        y = ny + (Random.nextFloat() - 0.5f) * 32f,
                        vx = (Random.nextFloat() - 0.5f) * 32f,
                        vy = -30f,
                        size = 8f,
                        color = if (obj.shape == RecognizedShape.HEART) Color(0xFFFF2E93) else Color(0xFFFFD60A),
                        alpha = 0.9f,
                        life = 0f,
                        maxLife = 0.75f,
                        kind = ParticleKind.STAR,
                    )
                }
            }

            RecognizedShape.FISH, RecognizedShape.BOAT -> {
                nx += nvx * 0.78f * boostFactor * safeDt
                ny = (groundY - 40f) + sin(newPhase * 3.2f) * 20f
                suspension = sin(newPhase * 4.5f) * 6f
                if (nx > canvasWidth - marginX && nvx > 0f) { nvx = -abs(nvx); facingRight = false; bounced = true }
                else if (nx < marginX && nvx < 0f) { nvx = abs(nvx); facingRight = true; bounced = true }
                if (Random.nextFloat() < 0.22f) {
                    particles += Particle(
                        x = if (facingRight) nx - 50f else nx + 50f,
                        y = ny + (Random.nextFloat() - 0.5f) * 18f,
                        vx = (Random.nextFloat() - 0.5f) * 22f,
                        vy = -(42f + Random.nextFloat() * 35f),
                        size = 8f + Random.nextFloat() * 7f,
                        color = Color(0xFF00F5D4),
                        alpha = 0.78f,
                        life = 0f,
                        maxLife = 0.95f,
                        kind = ParticleKind.BUBBLE,
                    )
                }
            }

            RecognizedShape.ROBOT, RecognizedShape.DINOSAUR, RecognizedShape.CROWN, RecognizedShape.TREE, RecognizedShape.SNOWMAN, RecognizedShape.CREATURE -> {
                nx += nvx * 0.62f * boostFactor * safeDt
                ny = (groundY - 68f) + sin(newPhase * 3.8f) * 28f
                suspension = sin(newPhase * 6.5f) * 6f
                if (nx > canvasWidth - marginX && nvx > 0f) {
                    nvx = -abs(nvx)
                    facingRight = false
                    bounced = true
                } else if (nx < marginX && nvx < 0f) {
                    nvx = abs(nvx)
                    facingRight = true
                    bounced = true
                }
                if (Random.nextFloat() < 0.25f) {
                    particles += Particle(
                        x = nx + (Random.nextFloat() - 0.5f) * 65f,
                        y = ny + (Random.nextFloat() - 0.5f) * 45f,
                        vx = (Random.nextFloat() - 0.5f) * 35f,
                        vy = -40f,
                        size = 8f,
                        color = obj.accentColor,
                        alpha = 0.95f,
                        life = 0f,
                        maxLife = 0.7f,
                        kind = ParticleKind.SPARK,
                    )
                }
            }
        }

        val headlightsBlink = (newPhase % 2.4f) < 2.15f
        val targetYaw = if (facingRight) 0.24f else -0.24f
        val smoothYaw = obj.yawRad + (targetYaw - obj.yawRad) * (safeDt * 4.5f)

        return PhysicsStepResult(
            obj = obj.copy(
                x = nx,
                y = ny,
                vx = nvx,
                vy = nvy,
                zDepth = nzDepth,
                vzDepth = nvzDepth,
                yawRad = smoothYaw,
                facingRight = facingRight,
                phase = newPhase,
                wheelRotation = wheelRot,
                suspensionOffset = suspension,
                jumpHeight = jumpH,
                jumpVelocity = jumpV,
                nextJumpTimer = nextJumpT,
                spinTimer = spinT,
                greetingTimer = greetingT,
                attractTargetX = attractX,
                bounceCount = bounceCount,
                headlightsOn = headlightsBlink,
                boostTimer = boost,
                transformProgress = progress,
                spawnPulse = spawnPulse,
            ),
            spawnedParticles = particles,
            collidedEdge = bounced,
            avoidedObstacle = avoidedObstacle,
        )
    }

    fun stepParticles(particles: List<Particle>, dt: Float): List<Particle> {
        val safeDt = dt.coerceIn(0.008f, 0.05f)
        return particles.mapNotNull { p ->
            val newLife = p.life + safeDt
            if (newLife >= p.maxLife) return@mapNotNull null
            val ratio = newLife / p.maxLife
            val gravity = when (p.kind) {
                ParticleKind.SMOKE -> -28f
                ParticleKind.STAR -> 10f
                ParticleKind.DUST -> -8f
                ParticleKind.BUBBLE -> -24f
                ParticleKind.SNOW -> 12f
                ParticleKind.CONFETTI -> 65f
                else -> 240f
            }
            val wobbleX = if (p.kind == ParticleKind.BUBBLE || p.kind == ParticleKind.SNOW) {
                sin((newLife * 5f + p.rotation).toDouble()).toFloat() * 24f * safeDt
            } else 0f
            p.copy(
                x = p.x + p.vx * safeDt + wobbleX,
                y = p.y + p.vy * safeDt,
                vy = p.vy + gravity * safeDt,
                size = if (p.kind == ParticleKind.SMOKE || p.kind == ParticleKind.DUST) p.size + safeDt * 18f else p.size,
                alpha = (1f - ratio).coerceIn(0f, 1f),
                life = newLife,
                rotation = p.rotation + safeDt * 140f,
            )
        }
    }

    /**
     * رسم الكائن الحي مع دمجه وإضاءته وظله الواقعي المتناغم مع المحيط الحقيقي.
     */
    fun DrawScope.drawLivingObject(
        obj: LivingObject,
        anchorOffset: Offset = Offset.Zero,
        environment: EnvironmentState = EnvironmentState(),
        harmonyEnabled: Boolean = true,
    ) {
        if (obj.renderStyle == ObjectRenderStyle.EXTRUDED_3D && obj.sourceStrokes.isNotEmpty()) {
            with(Shape3DRenderer) {
                drawExtruded3DObject(obj, anchorOffset, environment, harmonyEnabled)
            }
            return
        }

        val depthPersp = (1f + obj.zDepth * 0.22f).coerceIn(0.72f, 1.24f)
        val popScale = elasticPop(obj.transformProgress) * obj.scale * depthPersp
        val cx = obj.x + anchorOffset.x
        val baseGroundY = obj.y + anchorOffset.y
        val cy = baseGroundY - obj.jumpHeight

        // ظل ناعم واقعي يبقى ثابتاً فوق السطح أثناء قفز الشكل في الهواء
        val shadowY = when (obj.shape) {
            RecognizedShape.BIRD, RecognizedShape.PLANE -> baseGroundY + 160f * popScale
            RecognizedShape.CREATURE -> baseGroundY + 92f * popScale
            else -> baseGroundY + 56f * popScale
        }
        val elevation = when (obj.shape) {
            RecognizedShape.BIRD, RecognizedShape.PLANE -> 120f + obj.jumpHeight
            RecognizedShape.CREATURE -> 50f + obj.jumpHeight
            else -> abs(obj.suspensionOffset) + obj.jumpHeight
        }
        with(Shape3DRenderer) {
            drawEnvironmentCastShadow(
                cx = cx,
                groundY = shadowY,
                width = 180f,
                popScale = popScale,
                elevation = elevation,
                env = environment,
                harmonyEnabled = harmonyEnabled,
            )
        }

        val spinDeg = if (obj.spinTimer > 0f) (1f - (obj.spinTimer / 0.85f).coerceIn(0f, 1f)) * 360f else 0f
        withTransform({
            translate(left = cx, top = cy)
            if (spinDeg != 0f) rotate(degrees = if (obj.facingRight) spinDeg else -spinDeg, pivot = Offset.Zero)
            scale(
                scaleX = if (obj.facingRight) popScale else -popScale,
                scaleY = popScale,
                pivot = Offset.Zero,
            )
        }) {
            when (obj.shape) {
                RecognizedShape.CAR -> drawYellowMonsterTruck(obj)
                RecognizedShape.HOUSE -> drawCartoonHouse(obj)
                RecognizedShape.BIRD -> drawMagicalBird(obj)
                RecognizedShape.PLANE -> drawCartoonPlane(obj)
                RecognizedShape.CAT -> drawCuteCat(obj)
                RecognizedShape.DOG -> drawPlayfulDog(obj)
                RecognizedShape.FLOWER -> drawGlowingFlower(obj)
                else -> drawMagicCreature(obj)
            }
        }
    }

    /**
     * الشاحنة الوحشية الصفراء المفصلة (Hero Wow Feature):
     * عجلات عملاقة تدور، نوابض تعليق متحركة، شعار برق سيان، مصابيح مضيئة وامضة، وصندوق تحميل.
     */
    private fun DrawScope.drawYellowMonsterTruck(obj: LivingObject) {
        val bodyY = obj.suspensionOffset

        // نوابض التعليق بين الهيكل والعجلات
        drawLine(Color(0xFF00F5D4), Offset(-52f, bodyY + 12f), Offset(-52f, 34f), strokeWidth = 6f, cap = StrokeCap.Round)
        drawLine(Color(0xFF00F5D4), Offset(52f, bodyY + 12f), Offset(52f, 34f), strokeWidth = 6f, cap = StrokeCap.Round)
        drawLine(Color(0xFFFFD60A), Offset(-44f, bodyY + 16f), Offset(-60f, 30f), strokeWidth = 4f)
        drawLine(Color(0xFFFFD60A), Offset(44f, bodyY + 16f), Offset(60f, 30f), strokeWidth = 4f)

        // أنبوب العادم
        drawRoundRect(
            color = Color(0xFF5D6A8A),
            topLeft = Offset(-92f, bodyY - 26f),
            size = Size(14f, 34f),
            cornerRadius = CornerRadius(6f, 6f),
        )

        // قفص الأمان الخلفي (Rollbar)
        val rollPath = Path().apply {
            moveTo(-64f, bodyY - 12f)
            lineTo(-32f, bodyY - 46f)
            lineTo(-8f, bodyY - 46f)
        }
        drawPath(rollPath, color = Color(0xFF283254), style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round))

        // مخروط ضوء المصابيح الأمامية
        if (obj.headlightsOn) {
            val beam = Path().apply {
                moveTo(86f, bodyY - 8f)
                lineTo(220f, bodyY - 42f)
                lineTo(220f, bodyY + 34f)
                close()
            }
            drawPath(
                path = beam,
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0x88FFF6A0), Color.Transparent),
                    startX = 86f,
                    endX = 220f,
                ),
            )
        }

        // جسم الشاحنة الرئيسي بتدرج أصفر لامع
        val bodyPath = Path().apply {
            moveTo(-82f, bodyY + 14f)
            lineTo(-82f, bodyY - 16f)
            lineTo(-36f, bodyY - 18f)
            lineTo(-22f, bodyY - 52f)
            lineTo(32f, bodyY - 52f)
            lineTo(48f, bodyY - 18f)
            lineTo(86f, bodyY - 12f)
            lineTo(90f, bodyY + 14f)
            close()
        }
        drawPath(
            path = bodyPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFEA00), Color(0xFFFFB700), Color(0xFFE68A00)),
                startY = bodyY - 52f,
                endY = bodyY + 14f,
            ),
        )
        drawPath(
            path = bodyPath,
            color = Color(0xFF5C3A00),
            style = Stroke(width = 3.5f, join = StrokeJoin.Round),
        )

        // لمعة علوية كرتونية
        drawRoundRect(
            color = Color(0x99FFFFFF),
            topLeft = Offset(-18f, bodyY - 47f),
            size = Size(44f, 6f),
            cornerRadius = CornerRadius(4f, 4f),
        )

        // الزجاج الأمامي والجانبي بتدرج سماوي
        val windowPath = Path().apply {
            moveTo(-18f, bodyY - 22f)
            lineTo(-10f, bodyY - 44f)
            lineTo(28f, bodyY - 44f)
            lineTo(40f, bodyY - 22f)
            close()
        }
        drawPath(
            path = windowPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF00F5D4), Color(0xFF1D4E89)),
                start = Offset(-18f, bodyY - 44f),
                end = Offset(40f, bodyY - 22f),
            ),
        )

        // شعار البرق الكهربائي الجانبي
        val bolt = Path().apply {
            moveTo(-2f, bodyY - 12f)
            lineTo(-22f, bodyY + 2f)
            lineTo(-8f, bodyY + 2f)
            lineTo(-20f, bodyY + 12f)
            lineTo(14f, bodyY - 2f)
            lineTo(-2f, bodyY - 2f)
            close()
        }
        drawPath(bolt, color = Color(0xFF00F5D4))
        drawPath(bolt, color = Color.White, style = Stroke(width = 1.6f))

        // المصباح الأمامي والخلفي
        drawCircle(
            color = if (obj.headlightsOn) Color(0xFFFFFBE0) else Color(0xFF887C44),
            radius = 7.5f,
            center = Offset(86f, bodyY - 3f),
        )
        drawCircle(
            color = Color(0xFFFF2E5B),
            radius = 5.5f,
            center = Offset(-81f, bodyY - 5f),
        )

        // العجلات الضخمة الدوارة مع الأسنان (Knobby Tires)
        drawMonsterWheel(center = Offset(-52f, 34f), radius = 31f, rotationRad = obj.wheelRotation)
        drawMonsterWheel(center = Offset(52f, 34f), radius = 31f, rotationRad = obj.wheelRotation)
    }

    private fun DrawScope.drawMonsterWheel(center: Offset, radius: Float, rotationRad: Float) {
        rotate(degrees = (rotationRad * 180f / PI.toFloat()), pivot = center) {
            // أسنان الإطار الخشنة
            for (i in 0 until 10) {
                val angle = i * 36f
                rotate(degrees = angle, pivot = center) {
                    drawRoundRect(
                        color = Color(0xFF141826),
                        topLeft = Offset(center.x - 5f, center.y - radius - 4f),
                        size = Size(10f, 10f),
                        cornerRadius = CornerRadius(3f, 3f),
                    )
                }
            }
            // جسم الإطار المطاطي
            drawCircle(color = Color(0xFF1E2438), radius = radius, center = center)
            drawCircle(
                color = Color(0xFF0F1320),
                radius = radius,
                center = center,
                style = Stroke(width = 4f),
            )
            // الجنط المضيء
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFEA00), Color(0xFFFF9500)),
                    center = center,
                    radius = radius * 0.56f,
                ),
                radius = radius * 0.52f,
                center = center,
            )
            // أذرع الجنط
            for (i in 0 until 4) {
                val angle = i * 90f
                rotate(degrees = angle, pivot = center) {
                    drawLine(
                        color = Color(0xFF283254),
                        start = Offset(center.x - radius * 0.44f, center.y),
                        end = Offset(center.x + radius * 0.44f, center.y),
                        strokeWidth = 5f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            drawCircle(color = Color(0xFF00F5D4), radius = 6f, center = center)
        }
    }

    private fun DrawScope.drawCartoonHouse(obj: LivingObject) {
        val bob = obj.suspensionOffset
        // مدخنة
        drawRoundRect(Color(0xFF8D5524), Offset(32f, -104f + bob), Size(22f, 44f), CornerRadius(4f, 4f))
        // جدران المنزل
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFFFE5B4), Color(0xFFFFC078))),
            topLeft = Offset(-64f, -34f + bob),
            size = Size(128f, 88f),
            cornerRadius = CornerRadius(12f, 12f),
        )
        // سقف مثلث وردي/أحمر كرتوني
        val roof = Path().apply {
            moveTo(-78f, -30f + bob)
            lineTo(0f, -96f + bob)
            lineTo(78f, -30f + bob)
            close()
        }
        drawPath(roof, brush = Brush.verticalGradient(listOf(Color(0xFFFF4D6D), Color(0xFFC9184A))))
        drawPath(roof, color = Color(0xFF590D22), style = Stroke(width = 3.5f, join = StrokeJoin.Round))

        // باب خشبي
        drawRoundRect(Color(0xFF7F4F24), Offset(-18f, 8f + bob), Size(36f, 46f), CornerRadius(10f, 10f))
        drawCircle(Color(0xFFFFD60A), 4f, Offset(10f, 32f + bob))

        // نوافذ مضيئة وامضة
        val windowColor = if (obj.headlightsOn) Color(0xFFFFF3B0) else Color(0xFF998844)
        drawRoundRect(windowColor, Offset(-50f, -10f + bob), Size(26f, 26f), CornerRadius(6f, 6f))
        drawRoundRect(windowColor, Offset(24f, -10f + bob), Size(26f, 26f), CornerRadius(6f, 6f))
        drawRoundRect(Color(0xFF00F5D4), Offset(-50f, -10f + bob), Size(26f, 26f), CornerRadius(6f, 6f), style = Stroke(2.5f))
        drawRoundRect(Color(0xFF00F5D4), Offset(24f, -10f + bob), Size(26f, 26f), CornerRadius(6f, 6f), style = Stroke(2.5f))
    }

    private fun DrawScope.drawMagicalBird(obj: LivingObject) {
        val flap = sin(obj.phase * 15f) * 34f
        // جناح خلفي
        val backWing = Path().apply {
            moveTo(-6f, -6f)
            quadraticTo(-48f, -54f + flap, -16f, 6f)
            close()
        }
        drawPath(backWing, color = Color(0xFF00BBF9))

        // جسم الطائر
        drawOval(
            brush = Brush.radialGradient(listOf(Color(0xFF00F5D4), Color(0xFF0077B6))),
            topLeft = Offset(-46f, -24f),
            size = Size(88f, 52f),
        )
        // جناح أمامي
        val frontWing = Path().apply {
            moveTo(-10f, 2f)
            quadraticTo(-38f, -38f - flap, 14f, -8f)
            close()
        }
        drawPath(frontWing, color = Color(0xFF70FF00))
        // منقار
        val beak = Path().apply {
            moveTo(38f, -8f)
            lineTo(62f, 2f)
            lineTo(38f, 12f)
            close()
        }
        drawPath(beak, color = Color(0xFFFFD60A))
        // عين لطيفة
        drawCircle(Color.White, 8f, Offset(24f, -6f))
        drawCircle(Color(0xFF0D1025), 4f, Offset(26f, -6f))
    }

    private fun DrawScope.drawCartoonPlane(obj: LivingObject) {
        val tilt = sin(obj.phase * 2.4f) * 6f
        rotate(degrees = tilt) {
            // ذيل
            val tail = Path().apply {
                moveTo(-62f, 0f)
                lineTo(-78f, -34f)
                lineTo(-42f, -10f)
                close()
            }
            drawPath(tail, color = Color(0xFFFF2E93))
            // جسم الطائرة
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(Color(0xFF3A86FF), Color(0xFF00F5D4))),
                topLeft = Offset(-68f, -20f),
                size = Size(134f, 40f),
                cornerRadius = CornerRadius(22f, 22f),
            )
            // قمرة القيادة
            drawOval(Color(0xFFFFF3B0), Offset(12f, -30f), Size(34f, 20f))
            // جناح أمامي
            drawRoundRect(Color(0xFFFFD60A), Offset(-14f, 4f), Size(46f, 16f), CornerRadius(8f, 8f))
            // مروحة دوارة
            val propH = 14f + abs(sin(obj.phase * 40f)) * 34f
            drawLine(
                color = Color.White,
                start = Offset(70f, -propH),
                end = Offset(70f, propH),
                strokeWidth = 6f,
                cap = StrokeCap.Round,
            )
        }
    }

    private fun DrawScope.drawCuteCat(obj: LivingObject) {
        val bob = obj.suspensionOffset
        val tailWag = sin(obj.phase * 10f) * 18f
        // ذيل متحرك
        val tail = Path().apply {
            moveTo(-42f, 14f + bob)
            quadraticTo(-82f, -10f + bob + tailWag, -64f, -44f + bob)
        }
        drawPath(tail, color = Color(0xFFFFA8F5), style = Stroke(width = 12f, cap = StrokeCap.Round))
        // الجسم
        drawOval(Color(0xFFFFA8F5), Offset(-48f, -12f + bob), Size(92f, 58f))
        // الرأس
        drawCircle(Color(0xFFFFC8F8), 32f, Offset(28f, -22f + bob))
        // أذنان
        drawPath(
            Path().apply { moveTo(6f, -42f + bob); lineTo(12f, -68f + bob); lineTo(26f, -48f + bob); close() },
            color = Color(0xFFFF2E93),
        )
        drawPath(
            Path().apply { moveTo(32f, -48f + bob); lineTo(46f, -68f + bob); lineTo(52f, -42f + bob); close() },
            color = Color(0xFFFF2E93),
        )
        // عينان
        drawCircle(Color(0xFF0D1025), 5f, Offset(22f, -24f + bob))
        drawCircle(Color(0xFF0D1025), 5f, Offset(40f, -24f + bob))
        // أرجل صغيرة
        drawRoundRect(Color(0xFFFFA8F5), Offset(-32f, 34f + bob), Size(16f, 22f), CornerRadius(6f, 6f))
        drawRoundRect(Color(0xFFFFA8F5), Offset(22f, 34f + bob), Size(16f, 22f), CornerRadius(6f, 6f))
    }

    private fun DrawScope.drawPlayfulDog(obj: LivingObject) {
        val bob = obj.suspensionOffset
        val tailWag = sin(obj.phase * 16f) * 20f
        drawLine(Color(0xFFFF9F1C), Offset(-48f, 4f + bob), Offset(-78f, -22f + bob + tailWag), strokeWidth = 10f, cap = StrokeCap.Round)
        drawOval(Color(0xFFFFBF69), Offset(-52f, -14f + bob), Size(98f, 58f))
        drawCircle(Color(0xFFFFBF69), 34f, Offset(32f, -22f + bob))
        // أذن متدلية
        drawOval(Color(0xFFBC6C25), Offset(4f, -34f + bob), Size(18f, 34f))
        // أنف ولسان
        drawCircle(Color(0xFF1F160D), 7f, Offset(62f, -20f + bob))
        drawCircle(Color(0xFFFF2E93), 6f, Offset(56f, -6f + bob))
        drawCircle(Color(0xFF0D1025), 5f, Offset(34f, -28f + bob))
        drawRoundRect(Color(0xFFFF9F1C), Offset(-34f, 34f + bob), Size(16f, 22f), CornerRadius(6f, 6f))
        drawRoundRect(Color(0xFFFF9F1C), Offset(24f, 34f + bob), Size(16f, 22f), CornerRadius(6f, 6f))
    }

    private fun DrawScope.drawGlowingFlower(obj: LivingObject) {
        val sway = sin(obj.phase * 3.0f) * 10f
        // الساق
        drawPath(
            Path().apply {
                moveTo(0f, 52f)
                quadraticTo(sway * 0.6f, 0f, sway, -44f)
            },
            color = Color(0xFF70FF00),
            style = Stroke(width = 12f, cap = StrokeCap.Round),
        )
        // البتلات المضيئة
        val head = Offset(sway, -48f)
        for (i in 0 until 6) {
            val angle = i * 60f + obj.phase * 22f
            rotate(degrees = angle, pivot = head) {
                drawOval(
                    color = if (i % 2 == 0) Color(0xFFFF2E93) else Color(0xFFFFA8F5),
                    topLeft = Offset(head.x - 16f, head.y - 54f),
                    size = Size(32f, 44f),
                )
            }
        }
        drawCircle(Color(0xFFFFD60A), 22f, head)
        drawCircle(Color(0xFF0D1025), 3.5f, Offset(head.x - 7f, head.y - 4f))
        drawCircle(Color(0xFF0D1025), 3.5f, Offset(head.x + 7f, head.y - 4f))
    }

    private fun DrawScope.drawMagicCreature(obj: LivingObject) {
        val pulse = 1f + sin(obj.phase * 7f) * 0.08f
        // هالة طاقة حول الكائن السحري
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(obj.accentColor.copy(alpha = 0.55f), Color.Transparent),
                radius = 96f * pulse,
            ),
            radius = 96f * pulse,
        )
        // إعادة رسم خطوط المستخدم الأصلية بشكل مضيء ومتحرك
        val allPts = obj.sourceStrokes.flatMap { it.points }
        if (allPts.size >= 3) {
            val minX = allPts.minOf { it.x }
            val maxX = allPts.maxOf { it.x }
            val minY = allPts.minOf { it.y }
            val maxY = allPts.maxOf { it.y }
            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f
            val normScale = (120f / maxOf(maxX - minX, maxY - minY, 1f)).coerceIn(0.25f, 1.4f) * pulse

            obj.sourceStrokes.forEach { stroke ->
                val centered = stroke.points.map { DrawPoint((it.x - cx) * normScale, (it.y - cy) * normScale) }
                val path = DrawingEngine.buildSmoothPath(centered)
                drawPath(path, color = stroke.color.copy(alpha = 0.45f), style = Stroke(width = 16f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, color = Color.White, style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        } else {
            drawCircle(obj.accentColor, 44f * pulse)
        }
        // عيون كرتونية لطيفة تجعل الرسمة حيّة
        drawCircle(Color.White, 10f, Offset(-16f, -6f))
        drawCircle(Color.White, 10f, Offset(16f, -6f))
        drawCircle(Color(0xFF0D1025), 5f, Offset(-14f, -6f))
        drawCircle(Color(0xFF0D1025), 5f, Offset(18f, -6f))
    }

    private fun elasticPop(t: Float): Float {
        if (t >= 1f) return 1f
        val c4 = (2.0 * PI / 3.0).toFloat()
        return if (t <= 0f) 0f else (Math.pow(2.0, (-9.0 * t)).toFloat() * sin((t * 9f - 0.75f) * c4) + 1f).coerceIn(0.15f, 1.25f)
    }
}
