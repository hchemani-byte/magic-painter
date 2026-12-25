package com.example.core

import androidx.compose.ui.graphics.Color

/**
 * الثوابت العامة وحقوق الملكية لتطبيق الرسام السحري (AirDraw AR).
 */
object AppConstants {
    const val AUTHOR_NAME = "المهندس شماني حميد"
    const val WATERMARK_TEXT = "Chemani Hamid ©"
    const val COPYRIGHT_YEAR = 2026
    const val APP_VERSION = "1.0.0"

    // مسارات التنقل
    const val ROUTE_SPLASH = "splash"
    const val ROUTE_ONBOARDING = "onboarding"
    const val ROUTE_STUDIO = "studio"
    const val ROUTE_GALLERY = "gallery"
    const val ROUTE_SETTINGS = "settings"
    const val ROUTE_ABOUT = "about"

    // أسماء الحزم للمشاركة المباشرة
    const val PACKAGE_WHATSAPP = "com.whatsapp"
    const val PACKAGE_TIKTOK = "com.zhiliaoapp.musically"
    const val PACKAGE_INSTAGRAM = "com.instagram.android"

    // 12 لون نيون سحري للرسم الهوائي
    val NEON_COLORS: List<Color> = listOf(
        Color(0xFF00F5D4), // سيان كهربائي
        Color(0xFFFFD60A), // ذهبي سحري
        Color(0xFFFF2E93), // وردي نيون
        Color(0xFF8A4FFF), // بنفسجي طيفي
        Color(0xFF3A86FF), // أزرق ليزري
        Color(0xFF70FF00), // أخضر فسفوري
        Color(0xFFFF6B00), // برتقالي ناري
        Color(0xFFFF1E42), // أحمر ياقوتي
        Color(0xFF00D4FF), // سماوي جليدي
        Color(0xFFFFA8F5), // لؤلؤي وردي
        Color(0xFF38F9D7), // نعناعي مضيء
        Color(0xFFFFFFFF), // أبيض نقي
    )

    // ألوان مبسطة وكبيرة لوضع الأطفال
    val KIDS_COLORS: List<Color> = listOf(
        Color(0xFFFFD60A),
        Color(0xFF00F5D4),
        Color(0xFFFF2E93),
        Color(0xFF70FF00),
        Color(0xFFFF6B00),
        Color(0xFF3A86FF),
    )
}
