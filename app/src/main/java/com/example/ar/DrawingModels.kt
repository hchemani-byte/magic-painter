package com.example.ar

import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.R

data class DrawPoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1f,
    val timestampMs: Long = System.currentTimeMillis(),
) {
    fun toOffset(): Offset = Offset(x, y)
}

enum class BrushStyle(@StringRes val labelRes: Int) {
    NEON(R.string.brush_neon),
    RAINBOW(R.string.brush_rainbow),
    FIRE(R.string.brush_fire),
    CHALK(R.string.brush_chalk),
    LASER(R.string.brush_laser),
}

data class StrokePath(
    val id: Long,
    val points: List<DrawPoint>,
    val color: Color,
    val thickness: Float,
    val style: BrushStyle,
    val glowIntensity: Float,
)

enum class HandGesture(@StringRes val labelRes: Int) {
    DRAW(R.string.gesture_draw),
    PAUSE(R.string.gesture_pause),
    PINCH(R.string.gesture_pinch),
    ERASE(R.string.gesture_erase),
    CLEAR(R.string.gesture_clear),
}

enum class AppMode(@StringRes val labelRes: Int) {
    FREE(R.string.mode_free),
    CHALLENGE(R.string.mode_challenge),
    KIDS(R.string.mode_kids),
}

enum class ShapeCategory(@StringRes val labelRes: Int) {
    ALL(R.string.category_all),
    VEHICLES_SPACE(R.string.category_vehicles),
    ANIMALS(R.string.category_animals),
    NATURE_MAGIC(R.string.category_nature_magic),
}

enum class RecognizedShape(
    @StringRes val labelRes: Int,
    val emoji: String,
    val category: ShapeCategory,
) {
    CAR(R.string.shape_car, "🚙", ShapeCategory.VEHICLES_SPACE),
    HOUSE(R.string.shape_house, "🏠", ShapeCategory.NATURE_MAGIC),
    BIRD(R.string.shape_bird, "🐦", ShapeCategory.ANIMALS),
    PLANE(R.string.shape_plane, "✈️", ShapeCategory.VEHICLES_SPACE),
    CAT(R.string.shape_cat, "🐱", ShapeCategory.ANIMALS),
    DOG(R.string.shape_dog, "🐶", ShapeCategory.ANIMALS),
    FLOWER(R.string.shape_flower, "🌸", ShapeCategory.NATURE_MAGIC),
    FISH(R.string.shape_fish, "🐟", ShapeCategory.ANIMALS),
    ROCKET(R.string.shape_rocket, "🚀", ShapeCategory.VEHICLES_SPACE),
    SUN(R.string.shape_sun, "☀️", ShapeCategory.NATURE_MAGIC),
    STAR(R.string.shape_star, "⭐", ShapeCategory.NATURE_MAGIC),
    HEART(R.string.shape_heart, "💖", ShapeCategory.NATURE_MAGIC),
    TREE(R.string.shape_tree, "🌳", ShapeCategory.NATURE_MAGIC),
    ROBOT(R.string.shape_robot, "🤖", ShapeCategory.VEHICLES_SPACE),
    BUTTERFLY(R.string.shape_butterfly, "🦋", ShapeCategory.ANIMALS),
    DINOSAUR(R.string.shape_dinosaur, "🦕", ShapeCategory.ANIMALS),
    CROWN(R.string.shape_crown, "👑", ShapeCategory.NATURE_MAGIC),
    BOAT(R.string.shape_boat, "⛵", ShapeCategory.VEHICLES_SPACE),
    SNOWMAN(R.string.shape_snowman, "⛄", ShapeCategory.NATURE_MAGIC),
    CREATURE(R.string.shape_creature, "✨", ShapeCategory.NATURE_MAGIC),
}

data class SurfaceState(
    val isDetected: Boolean = false,
    val horizonRatio: Float = 0.58f,
    val tiltX: Float = 0f,
    val tiltY: Float = 0f,
    val anchorOffsetX: Float = 0f,
    val anchorOffsetY: Float = 0f,
)

data class HandTrackingState(
    val isTrackingActive: Boolean = false,
    val cursorNormalized: Offset? = null,
    val landmarksNormalized: List<Offset> = emptyList(),
    val detectedGesture: HandGesture = HandGesture.PAUSE,
    val extendedFingerCount: Int = 0,
    val usingMediaPipe: Boolean = false,
    val confidence: Float = 0f,
)

data class EnvironmentState(
    val isAnalyzed: Boolean = false,
    val ambientBrightness: Float = 0.65f,      // 0.15 (معتم) .. 1.0 (ساطع)
    val ambientTint: Color = Color(0xFFDCEEFF), // لون إضاءة الغرفة الحقيقي
    val surfaceColor: Color = Color(0xFF424A5E), // لون السطح/الطاولة أسفل المجسم
    val lightDirX: Float = -0.35f,             // اتجاه مصدر الضوء أفقياً (-1 يسار .. +1 يمين)
    val lightDirY: Float = -0.78f,             // اتجاه مصدر الضوء رأسياً
    val estimatedSurfaceRatio: Float = 0.64f,  // تقدير خط السطح من حواف الكاميرا
    val obstacleColumns: List<Float> = List(12) { 0f }, // كثافة العوائق في 12 عموداً أفقياً
    val obstacleAhead: Boolean = false,
    val colorHarmonyStrength: Float = 0.65f,
)

enum class ObjectRenderStyle(@StringRes val labelRes: Int) {
    EXTRUDED_3D(R.string.render_style_3d),
    CARTOON(R.string.render_style_cartoon),
}

data class ShapeRecognitionResult(
    val shape: RecognizedShape,
    val confidence: Float,
    val customNameArabic: String? = null,
    val greetingArabic: String? = null,
    val funFactArabic: String? = null,
    val bonusStars: Int = 10,
    val isFromAi: Boolean = false,
)

enum class ArAtmosphere(@StringRes val labelRes: Int) {
    NONE(R.string.atmosphere_none),
    STARS(R.string.atmosphere_stars),
    BUBBLES(R.string.atmosphere_bubbles),
    SNOW(R.string.atmosphere_snow),
    CONFETTI(R.string.atmosphere_confetti),
}

data class LivingObject(
    val id: Long = 1L,
    val shape: RecognizedShape,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val scale: Float = 1f,
    val zDepth: Float = 0f,          // -1 (بعيد في المشهد) .. +1 (قريب من الكاميرا)
    val vzDepth: Float = 0.18f,
    val yawRad: Float = 0.25f,       // دوران ثلاثي الأبعاد حول المحور العمودي
    val pitchRad: Float = -0.14f,    // ميلان أمامي/خلفي واقعي
    val renderStyle: ObjectRenderStyle = ObjectRenderStyle.EXTRUDED_3D,
    val facingRight: Boolean = true,
    val phase: Float = 0f,
    val wheelRotation: Float = 0f,
    val suspensionOffset: Float = 0f,
    val jumpHeight: Float = 0f,       // ارتفاع القفزة فوق السطح الحقيقي (>= 0)
    val jumpVelocity: Float = 0f,     // سرعة القفز الرأسية
    val nextJumpTimer: Float = 1.4f,  // عداد القفزة التالية داخل الفضاء
    val spinTimer: Float = 0f,        // عداد حركة الشقلبة / الرقصة 360 درجة
    val greetingTimer: Float = 0f,    // مدة عرض فقاعة الترحيب «مرحباً بك يا صديقي»
    val displayNameArabic: String? = null, // اسم الشكل المخصص من الذكاء الاصطناعي
    val aiGreeting: String? = null,        // رسالة الترحيب المولدة بالذكاء الاصطناعي
    val aiFunFact: String? = null,         // معلومة مرحة أو تشجيعية من الذكاء الاصطناعي
    val isAiRecognized: Boolean = false,
    val attractTargetX: Float? = null, // نقطة ينجذب إليها الكائن عند لمس الطفل للشاشة
    val bounceCount: Int = 0,
    val headlightsOn: Boolean = true,
    val boostTimer: Float = 0f,
    val recognitionConfidence: Float = 0.85f,
    val accentColor: Color = Color(0xFFFFD60A),
    val sourceStrokes: List<StrokePath> = emptyList(),
    val transformProgress: Float = 0f,
    val spawnPulse: Float = 1f,
)

enum class ParticleKind { SPARK, STAR, SMOKE, DUST, CONFETTI, FLAME, BUBBLE, SNOW }

data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val color: Color,
    val alpha: Float,
    val life: Float,
    val maxLife: Float,
    val rotation: Float = 0f,
    val kind: ParticleKind = ParticleKind.SPARK,
)

data class ChallengeTemplate(
    val shape: RecognizedShape,
    val normalizedPaths: List<List<Offset>>,
)
