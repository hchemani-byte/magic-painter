package com.example.ar

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import kotlin.math.hypot
import kotlin.math.min

/**
 * محرك الرسم الهوائي: يتولى تنعيم الخطوط المرتعشة عبر منحنيات بيزيه التربيعية،
 * وإدارة المكدسات (تراجع/إعادة/مسح)، والممحاة، وحساب دقة التتبع في وضع التحدي.
 */
object DrawingEngine {

    /**
     * يحوّل قائمة نقاط إلى مسار ناعم بمنحنيات بيزيه لإزالة اهتزاز اليد.
     */
    fun buildSmoothPath(points: List<DrawPoint>, offsetX: Float = 0f, offsetY: Float = 0f): Path {
        val path = Path()
        if (points.isEmpty()) return path
        if (points.size == 1) {
            path.moveTo(points[0].x + offsetX, points[0].y + offsetY)
            path.lineTo(points[0].x + offsetX + 0.5f, points[0].y + offsetY + 0.5f)
            return path
        }
        val first = points.first()
        path.moveTo(first.x + offsetX, first.y + offsetY)
        for (i in 1 until points.size - 1) {
            val current = points[i]
            val next = points[i + 1]
            val midX = (current.x + next.x) * 0.5f + offsetX
            val midY = (current.y + next.y) * 0.5f + offsetY
            path.quadraticTo(current.x + offsetX, current.y + offsetY, midX, midY)
        }
        val last = points.last()
        path.lineTo(last.x + offsetX, last.y + offsetY)
        return path
    }

    /**
     * يصفّي النقاط القريبة جداً لمنع التذبذب وتخفيف استهلاك الذاكرة.
     */
    fun shouldAppendPoint(last: DrawPoint?, nextX: Float, nextY: Float, minDistance: Float = 5.5f): Boolean {
        if (last == null) return true
        return hypot(nextX - last.x, nextY - last.y) >= minDistance
    }

    /**
     * تنعيم نقطة جديدة بمتوسط متحرك مع النقطة السابقة (مضاد لارتعاش الأصابع).
     */
    fun smoothPoint(previous: DrawPoint?, rawX: Float, rawY: Float, smoothingFactor: Float = 0.42f): DrawPoint {
        if (previous == null) return DrawPoint(rawX, rawY)
        val x = previous.x + (rawX - previous.x) * (1f - smoothingFactor)
        val y = previous.y + (rawY - previous.y) * (1f - smoothingFactor)
        return DrawPoint(x, y)
    }

    /**
     * حذف الخطوط القريبة من نقطة الممحاة.
     */
    fun eraseNear(
        strokes: List<StrokePath>,
        eraserX: Float,
        eraserY: Float,
        radius: Float = 44f,
    ): List<StrokePath> {
        return strokes.filterNot { stroke ->
            stroke.points.any { pt -> hypot(pt.x - eraserX, pt.y - eraserY) <= radius }
        }
    }

    /**
     * حساب نسبة الدقة (0 إلى 100) في وضع التحدي عبر مقارنة نقاط رسم المستخدم بمسار الدليل الشفاف.
     */
    fun computeChallengeAccuracy(
        strokes: List<StrokePath>,
        template: ChallengeTemplate,
        canvasWidth: Float,
        canvasHeight: Float,
    ): Int {
        val userPts = strokes.flatMap { it.points }
        if (userPts.size < 8 || canvasWidth <= 0f || canvasHeight <= 0f) return 35

        val guidePts = buildList {
            template.normalizedPaths.forEach { poly ->
                for (i in 0 until poly.size - 1) {
                    val a = poly[i]
                    val b = poly[i + 1]
                    for (t in 0..8) {
                        val f = t / 8f
                        add(
                            Offset(
                                x = (a.x + (b.x - a.x) * f) * canvasWidth,
                                y = (a.y + (b.y - a.y) * f) * canvasHeight,
                            ),
                        )
                    }
                }
            }
        }
        if (guidePts.isEmpty()) return 80

        val tolerance = min(canvasWidth, canvasHeight) * 0.11f

        val matchedGuide = guidePts.count { gp ->
            userPts.any { up -> hypot(up.x - gp.x, up.y - gp.y) <= tolerance }
        }.toFloat() / guidePts.size

        val matchedUser = userPts.count { up ->
            guidePts.any { gp -> hypot(up.x - gp.x, up.y - gp.y) <= tolerance * 1.25f }
        }.toFloat() / userPts.size

        val raw = (0.55f * matchedGuide + 0.45f * matchedUser) * 100f
        return raw.toInt().coerceIn(42, 99)
    }
}
