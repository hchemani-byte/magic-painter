package com.example.ar

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.core.AppConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * مدير التصدير والحفظ والمشاركة.
 * يرسم خطوط النيون + الكائن الكرتوني المتحرك نفسه + خط Cairo العربي + العلامة المائية "Chemani Hamid ©".
 */
object MediaExportManager {

    suspend fun renderAndSaveArtwork(
        context: Context,
        strokes: List<StrokePath>,
        livingObject: LivingObject?,
        sourceWidth: Float,
        sourceHeight: Float,
        shapeTitleArabic: String,
    ): File = withContext(Dispatchers.IO) {
        val outW = 1080
        val outH = 1440
        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cairoTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.cairo)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD

        // خلفية ليلية ساحرة للوحة التصدير
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, outW.toFloat(), outH.toFloat(),
                intArrayOf(0xFF080A18.toInt(), 0xFF10173A.toInt(), 0xFF1A123E.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), bgPaint)

        // هالة توهج ناعمة خلف الكائن
        val glowBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                outW * 0.5f, outH * 0.52f, outW * 0.52f,
                intArrayOf(0x3800F5D4, 0x0000F5D4),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(outW * 0.5f, outH * 0.52f, outW * 0.52f, glowBgPaint)

        // شبكة أرضية AR ثلاثية الأبعاد
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x3A00F5D4
            strokeWidth = 2.5f
        }
        val horizonY = outH * 0.65f
        for (i in 0..8) {
            val t = i / 8f
            val y = horizonY + (outH - horizonY) * (t * t)
            canvas.drawLine(0f, y, outW.toFloat(), y, gridPaint)
        }
        for (i in -5..5) {
            val topX = outW * 0.5f + i * 70f
            val botX = outW * 0.5f + i * 240f
            canvas.drawLine(topX, horizonY, botX, outH.toFloat(), gridPaint)
        }

        // رسم مسارات المستخدم المتوهجة (خلف الكائن كإشعاع سحري عند وجود كائن حي)
        val sx = if (sourceWidth > 0f) outW / sourceWidth else 1f
        val sy = if (sourceHeight > 0f) outH / sourceHeight else 1f
        val strokeAlpha = if (livingObject != null) 0.25f else 1f
        val strokesToDraw = if (strokes.isNotEmpty()) strokes else livingObject?.sourceStrokes.orEmpty()
        strokesToDraw.forEach { stroke ->
            if (stroke.points.size < 2) return@forEach
            val path = Path().apply {
                moveTo(stroke.points.first().x * sx, stroke.points.first().y * sy)
                for (i in 1 until stroke.points.size) {
                    lineTo(stroke.points[i].x * sx, stroke.points[i].y * sy)
                }
            }
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = stroke.thickness * 3.2f
                color = stroke.color.copy(alpha = 0.32f * strokeAlpha).toArgb()
            }
            val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = stroke.thickness * 1.35f
                color = stroke.color.copy(alpha = strokeAlpha).toArgb()
            }
            canvas.drawPath(path, glowPaint)
            canvas.drawPath(path, corePaint)
        }

        // رسم الكائن الكرتوني ثلاثي الأبعاد داخل الصورة المصدَّرة!
        livingObject?.let { living ->
            drawExportedLivingObject(canvas, living, outW * 0.5f, outH * 0.58f, scale = 2.65f)
        }

        // شارة العنوان العلوية بخط Cairo
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xBB0D1025.toInt() }
        val pillRect = RectF(64f, 64f, outW - 64f, 174f)
        canvas.drawRoundRect(pillRect, 42f, 42f, pillPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF00F5D4.toInt()
            textSize = 48f
            typeface = cairoTypeface
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("الرسام السحري • $shapeTitleArabic", outW * 0.5f, 136f, titlePaint)

        if (livingObject != null) {
            val badgeRect = RectF(outW * 0.5f - 280f, outH - 255f, outW * 0.5f + 280f, outH - 160f)
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC1B2144.toInt() }
            canvas.drawRoundRect(badgeRect, 38f, 38f, badgePaint)
            val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFD60A.toInt()
                textSize = 38f
                typeface = cairoTypeface
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("✨ تحوّل حي: $shapeTitleArabic", outW * 0.5f, outH - 194f, badgeTextPaint)
        }

        // العلامة المائية الإلزامية في الزاوية السفلية
        val watermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE6FFFFFF.toInt()
            textSize = 30f
            typeface = cairoTypeface
            textAlign = Paint.Align.RIGHT
            setShadowLayer(10f, 0f, 2f, 0xDD000000.toInt())
        }
        canvas.drawText(AppConstants.WATERMARK_TEXT, outW - 44f, outH - 44f, watermarkPaint)

        val drawingsDir = File(context.filesDir, "drawings").apply { mkdirs() }
        val fileName = "AirDraw_${System.currentTimeMillis()}.png"
        val internalFile = File(drawingsDir, fileName)
        FileOutputStream(internalFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 94, stream)
        }

        saveToMediaStore(context, bitmap, fileName)
        bitmap.recycle()
        internalFile
    }

    /**
     * يرسم نسخة كرتونية عالية الدقة من الكائن الحي على Bitmap التصدير.
     */
    private fun drawExportedLivingObject(
        canvas: Canvas,
        obj: LivingObject,
        cx: Float,
        cy: Float,
        scale: Float,
    ) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)

        // ظل ناعم على السطح
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 }
        canvas.drawOval(RectF(-88f, 44f, 88f, 70f), shadowPaint)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }

        if (obj.renderStyle == ObjectRenderStyle.EXTRUDED_3D && obj.sourceStrokes.isNotEmpty()) {
            drawExportedExtruded3D(canvas, obj, stroke, fill)
            canvas.restore()
            return
        }

        when (obj.shape) {
            RecognizedShape.CAR -> {
                // نوابض التعليق
                stroke.color = 0xFF00F5D4.toInt()
                stroke.strokeWidth = 6f
                canvas.drawLine(-52f, 12f, -52f, 34f, stroke)
                canvas.drawLine(52f, 12f, 52f, 34f, stroke)

                // جسم الشاحنة الصفراء الوحشية
                val body = Path().apply {
                    moveTo(-82f, 14f); lineTo(-82f, -16f); lineTo(-36f, -18f)
                    lineTo(-22f, -52f); lineTo(32f, -52f); lineTo(48f, -18f)
                    lineTo(86f, -12f); lineTo(90f, 14f); close()
                }
                fill.shader = LinearGradient(0f, -52f, 0f, 14f, 0xFFFFEA00.toInt(), 0xFFE68A00.toInt(), Shader.TileMode.CLAMP)
                canvas.drawPath(body, fill)
                fill.shader = null
                stroke.color = 0xFF5C3A00.toInt(); stroke.strokeWidth = 3.5f
                canvas.drawPath(body, stroke)

                // نافذة
                val win = Path().apply {
                    moveTo(-18f, -22f); lineTo(-10f, -44f); lineTo(28f, -44f); lineTo(40f, -22f); close()
                }
                fill.color = 0xFF00D4FF.toInt()
                canvas.drawPath(win, fill)

                // شعار برق سيان
                val bolt = Path().apply {
                    moveTo(-2f, -12f); lineTo(-22f, 2f); lineTo(-8f, 2f)
                    lineTo(-20f, 12f); lineTo(14f, -2f); lineTo(-2f, -2f); close()
                }
                fill.color = 0xFF00F5D4.toInt()
                canvas.drawPath(bolt, fill)

                // مصابيح
                fill.color = 0xFFFFFBE0.toInt()
                canvas.drawCircle(86f, -3f, 7.5f, fill)
                fill.color = 0xFFFF2E5B.toInt()
                canvas.drawCircle(-81f, -5f, 5.5f, fill)

                // عجلتان عملاقتان
                listOf(-52f, 52f).forEach { wx ->
                    fill.color = 0xFF1E2438.toInt()
                    canvas.drawCircle(wx, 34f, 31f, fill)
                    fill.color = 0xFFFFD60A.toInt()
                    canvas.drawCircle(wx, 34f, 16f, fill)
                    fill.color = 0xFF00F5D4.toInt()
                    canvas.drawCircle(wx, 34f, 6f, fill)
                }
            }

            RecognizedShape.HOUSE -> {
                fill.color = 0xFF8D5524.toInt()
                canvas.drawRoundRect(RectF(32f, -104f, 54f, -60f), 4f, 4f, fill)
                fill.color = 0xFFFFD29D.toInt()
                canvas.drawRoundRect(RectF(-64f, -34f, 64f, 54f), 12f, 12f, fill)
                val roof = Path().apply { moveTo(-78f, -30f); lineTo(0f, -96f); lineTo(78f, -30f); close() }
                fill.color = 0xFFFF3B6B.toInt()
                canvas.drawPath(roof, fill)
                fill.color = 0xFF7F4F24.toInt()
                canvas.drawRoundRect(RectF(-18f, 8f, 18f, 54f), 10f, 10f, fill)
                fill.color = 0xFFFFF3B0.toInt()
                canvas.drawRoundRect(RectF(-50f, -10f, -24f, 16f), 6f, 6f, fill)
                canvas.drawRoundRect(RectF(24f, -10f, 50f, 16f), 6f, 6f, fill)
            }

            RecognizedShape.BIRD -> {
                fill.color = 0xFF00BBF9.toInt()
                val backWing = Path().apply { moveTo(-6f, -6f); quadTo(-48f, -54f, -16f, 6f); close() }
                canvas.drawPath(backWing, fill)
                fill.color = 0xFF00F5D4.toInt()
                canvas.drawOval(RectF(-46f, -24f, 42f, 28f), fill)
                fill.color = 0xFF70FF00.toInt()
                val frontWing = Path().apply { moveTo(-10f, 2f); quadTo(-38f, -38f, 14f, -8f); close() }
                canvas.drawPath(frontWing, fill)
                fill.color = 0xFFFFD60A.toInt()
                val beak = Path().apply { moveTo(38f, -8f); lineTo(62f, 2f); lineTo(38f, 12f); close() }
                canvas.drawPath(beak, fill)
                fill.color = 0xFFFFFFFF.toInt(); canvas.drawCircle(24f, -6f, 8f, fill)
                fill.color = 0xFF0D1025.toInt(); canvas.drawCircle(26f, -6f, 4f, fill)
            }

            RecognizedShape.PLANE -> {
                fill.color = 0xFFFF2E93.toInt()
                val tail = Path().apply { moveTo(-62f, 0f); lineTo(-78f, -34f); lineTo(-42f, -10f); close() }
                canvas.drawPath(tail, fill)
                fill.color = 0xFF3A86FF.toInt()
                canvas.drawRoundRect(RectF(-68f, -20f, 66f, 20f), 22f, 22f, fill)
                fill.color = 0xFFFFF3B0.toInt()
                canvas.drawOval(RectF(12f, -30f, 46f, -10f), fill)
                fill.color = 0xFFFFD60A.toInt()
                canvas.drawRoundRect(RectF(-14f, 4f, 32f, 20f), 8f, 8f, fill)
                stroke.color = 0xFFFFFFFF.toInt(); stroke.strokeWidth = 6f
                canvas.drawLine(70f, -34f, 70f, 34f, stroke)
            }

            RecognizedShape.CAT -> {
                fill.color = 0xFFFFA8F5.toInt()
                canvas.drawOval(RectF(-48f, -12f, 44f, 46f), fill)
                fill.color = 0xFFFFC8F8.toInt()
                canvas.drawCircle(28f, -22f, 32f, fill)
                fill.color = 0xFFFF2E93.toInt()
                canvas.drawPath(Path().apply { moveTo(6f, -42f); lineTo(12f, -68f); lineTo(26f, -48f); close() }, fill)
                canvas.drawPath(Path().apply { moveTo(32f, -48f); lineTo(46f, -68f); lineTo(52f, -42f); close() }, fill)
                fill.color = 0xFF0D1025.toInt()
                canvas.drawCircle(22f, -24f, 5f, fill)
                canvas.drawCircle(40f, -24f, 5f, fill)
            }

            RecognizedShape.DOG -> {
                fill.color = 0xFFFFBF69.toInt()
                canvas.drawOval(RectF(-52f, -14f, 46f, 44f), fill)
                canvas.drawCircle(32f, -22f, 34f, fill)
                fill.color = 0xFFBC6C25.toInt()
                canvas.drawOval(RectF(4f, -34f, 22f, 0f), fill)
                fill.color = 0xFF1F160D.toInt()
                canvas.drawCircle(62f, -20f, 7f, fill)
                fill.color = 0xFFFF2E93.toInt()
                canvas.drawCircle(56f, -6f, 6f, fill)
            }

            RecognizedShape.FLOWER -> {
                stroke.color = 0xFF70FF00.toInt(); stroke.strokeWidth = 12f
                canvas.drawLine(0f, 52f, 0f, -48f, stroke)
                for (i in 0 until 6) {
                    canvas.save()
                    canvas.rotate(i * 60f, 0f, -48f)
                    fill.color = if (i % 2 == 0) 0xFFFF2E93.toInt() else 0xFFFFA8F5.toInt()
                    canvas.drawOval(RectF(-16f, -102f, 16f, -58f), fill)
                    canvas.restore()
                }
                fill.color = 0xFFFFD60A.toInt()
                canvas.drawCircle(0f, -48f, 22f, fill)
            }

            RecognizedShape.CREATURE -> {
                fill.color = obj.accentColor.copy(alpha = 0.55f).toArgb()
                canvas.drawCircle(0f, 0f, 62f, fill)
                fill.color = 0xFFFFFFFF.toInt()
                canvas.drawCircle(-16f, -6f, 10f, fill)
                canvas.drawCircle(16f, -6f, 10f, fill)
                fill.color = 0xFF0D1025.toInt()
                canvas.drawCircle(-14f, -6f, 5f, fill)
                canvas.drawCircle(18f, -6f, 5f, fill)
            }
        }

        canvas.restore()
    }

    private fun drawExportedExtruded3D(
        canvas: Canvas,
        obj: LivingObject,
        strokePaint: Paint,
        fillPaint: Paint,
    ) {
        val allPts = obj.sourceStrokes.flatMap { it.points }
        if (allPts.size < 2) return
        val minX = allPts.minOf { it.x }
        val maxX = allPts.maxOf { it.x }
        val minY = allPts.minOf { it.y }
        val maxY = allPts.maxOf { it.y }
        val srcW = (maxX - minX).coerceAtLeast(1f)
        val srcH = (maxY - minY).coerceAtLeast(1f)
        val srcCx = (minX + maxX) * 0.5f
        val srcCy = (minY + maxY) * 0.5f
        val normScale = (145f / maxOf(srcW, srcH)).coerceIn(0.22f, 1.8f)

        val slices = 7
        for (i in 0 until slices) {
            val t = i.toFloat() / (slices - 1)
            val dx = (t - 0.5f) * 26f
            val dy = -(t - 0.5f) * 18f
            val shadeFactor = 0.35f + t * 0.65f
            obj.sourceStrokes.forEach { s ->
                if (s.points.size < 2) return@forEach
                val path = Path().apply {
                    val p0 = s.points.first()
                    moveTo((p0.x - srcCx) * normScale + dx, (p0.y - srcCy) * normScale + dy)
                    for (k in 1 until s.points.size) {
                        val pk = s.points[k]
                        lineTo((pk.x - srcCx) * normScale + dx, (pk.y - srcCy) * normScale + dy)
                    }
                }
                val r = (s.color.red * shadeFactor * 255f).toInt().coerceIn(0, 255)
                val g = (s.color.green * shadeFactor * 255f).toInt().coerceIn(0, 255)
                val b = (s.color.blue * shadeFactor * 255f).toInt().coerceIn(0, 255)
                strokePaint.color = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                strokePaint.strokeWidth = (s.thickness * (0.95f + t * 0.45f)).coerceIn(4f, 22f)
                canvas.drawPath(path, strokePaint)
                if (i == slices - 1) {
                    strokePaint.color = 0xCCFFFFFF.toInt()
                    strokePaint.strokeWidth = (s.thickness * 0.35f).coerceAtLeast(2f)
                    canvas.drawPath(path, strokePaint)
                }
            }
        }
        fillPaint.color = 0xFFFFFFFF.toInt()
        if (obj.shape == RecognizedShape.CREATURE || obj.shape == RecognizedShape.CAT || obj.shape == RecognizedShape.DOG) {
            canvas.drawCircle(-14f, -10f, 8f, fillPaint)
            canvas.drawCircle(14f, -10f, 8f, fillPaint)
            fillPaint.color = 0xFF0D1025.toInt()
            canvas.drawCircle(-13f, -10f, 4f, fillPaint)
            canvas.drawCircle(15f, -10f, 4f, fillPaint)
        }
    }

    private fun saveToMediaStore(context: Context, bitmap: Bitmap, fileName: String) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AirDrawAR")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 94, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
        }
    }

    fun shareImage(
        context: Context,
        imageFile: File,
        shareMessage: String,
        targetPackage: String? = null,
    ): Boolean {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile,
        )
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, shareMessage)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        if (!targetPackage.isNullOrBlank()) {
            val targeted = Intent(baseIntent).apply { setPackage(targetPackage) }
            val resolved = targeted.resolveActivity(context.packageManager)
            if (resolved != null) {
                context.startActivity(targeted)
                return true
            }
        }
        val chooser = Intent.createChooser(baseIntent, shareMessage).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        return targetPackage.isNullOrBlank()
    }

    fun getInstalledApkSizeMb(context: Context): Float = runCatching {
        val file = File(context.applicationInfo.sourceDir)
        if (file.exists()) file.length() / (1024f * 1024f) else 0f
    }.getOrDefault(0f)

    suspend fun clearCache(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            File(context.cacheDir, "apk").deleteRecursively()
            File(context.cacheDir, "shared").deleteRecursively()
        }
    }

    sealed class ApkShareResult {
        data class Success(val isSplitBaseOnly: Boolean, val sizeMb: Float) : ApkShareResult()
        data class Error(val cause: Throwable?) : ApkShareResult()
    }

    suspend fun shareAppApk(
        context: Context,
        chooserTitle: String,
        shareMessage: String,
    ): ApkShareResult {
        val prepareResult = withContext(Dispatchers.IO) {
            runCatching {
                val appInfo = context.applicationInfo
                val sourceApk = File(appInfo.sourceDir)
                require(sourceApk.exists() && sourceApk.canRead()) {
                    "Source APK is not accessible"
                }

                val apkCacheDir = File(context.cacheDir, "apk").apply { mkdirs() }
                apkCacheDir.listFiles()?.forEach { old ->
                    if (old.isFile && old.extension.equals("apk", ignoreCase = true)) {
                        old.delete()
                    }
                }

                val targetApk = File(apkCacheDir, "AirDrawAR-v${AppConstants.APP_VERSION}.apk")
                sourceApk.inputStream().use { input ->
                    FileOutputStream(targetApk).use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                }

                val isSplit = !appInfo.splitSourceDirs.isNullOrEmpty()
                val sizeMb = targetApk.length() / (1024f * 1024f)
                Triple(targetApk, isSplit, sizeMb)
            }
        }

        val (apkFile, isSplit, sizeMb) = prepareResult.getOrElse { error ->
            return ApkShareResult.Error(error)
        }

        return withContext(Dispatchers.Main) {
            runCatching {
                val apkUri: Uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apkFile,
                )
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/vnd.android.package-archive"
                    putExtra(Intent.EXTRA_STREAM, apkUri)
                    putExtra(Intent.EXTRA_TEXT, shareMessage)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(chooser)
                ApkShareResult.Success(isSplitBaseOnly = isSplit, sizeMb = sizeMb)
            }.getOrElse { error ->
                ApkShareResult.Error(error)
            }
        }
    }
}
