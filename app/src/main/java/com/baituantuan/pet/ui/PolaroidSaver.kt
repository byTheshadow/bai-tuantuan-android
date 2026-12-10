package com.baituantuan.pet.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.DrawableRes
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 本地绘制白团团拍立得纪念照并保存到手机系统相册（Pictures/白团团）。
 * Android 10+ 通过 MediaStore 直接写入，无需额外存储权限。
 */
object PolaroidSaver {
    @Synchronized
    fun saveToGallery(
        context: Context,
        @DrawableRes petResId: Int,
        userName: String?,
        subtitle: String
    ): Result<String> = runCatching {
        val now = Date()
        val dateLabel = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(now)
        val fileStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(now)
        val fileName = "baituantuan_photo_$fileStamp.png"
        val bitmap = renderPolaroidBitmap(
            context = context,
            petResId = petResId,
            title = if (userName.isNullOrBlank()) "白团团的小纪念" else "团团 & $userName",
            dateLabel = dateLabel,
            subtitle = subtitle
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/白团团")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("无法创建相册文件")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) { "写入图片失败" }
                    } ?: error("无法打开相册输出流")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
            } else {
                @Suppress("DEPRECATION")
                val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                val targetDir = File(picturesDir, "白团团").apply { if (!exists()) mkdirs() }
                val outFile = File(targetDir, fileName)
                FileOutputStream(outFile).use { out ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) { "写入图片失败" }
                }
                MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("image/png"), null)
            }
            "已保存到手机相册（白团团）啦～"
        } finally {
            bitmap.recycle()
        }
    }

    private fun renderPolaroidBitmap(
        context: Context,
        @DrawableRes petResId: Int,
        title: String,
        dateLabel: String,
        subtitle: String
    ): Bitmap {
        val width = 900
        val height = 1120
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
        val canvas = Canvas(bitmap)

        // 1. 柔和纸白背景 + 淡淡浅蓝边框
        canvas.drawColor(Color.rgb(253, 251, 255))
        val frameBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.rgb(220, 232, 250)
        }
        canvas.drawRoundRect(RectF(18f, 18f, width - 18f, height - 18f), 46f, 46f, frameBorderPaint)

        // 2. 照片主画幅（浅蓝到樱花粉渐变圆角）
        val photoRect = RectF(64f, 64f, width - 64f, 836f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                photoRect.left, photoRect.top, photoRect.right, photoRect.bottom,
                intArrayOf(Color.rgb(232, 244, 255), Color.rgb(241, 236, 255), Color.rgb(252, 235, 244)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(photoRect, 36f, 36f, bgPaint)

        // 3. 淡淡星光点缀
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 255, 255, 255)
            textSize = 44f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("✦", 140f, 165f, starPaint)
        canvas.drawText("✧", width - 145f, 195f, starPaint)
        starPaint.textSize = 32f
        canvas.drawText("✦", 175f, 755f, starPaint)
        canvas.drawText("♡", width - 160f, 745f, starPaint.apply { color = Color.argb(165, 242, 114, 159) })

        // 4. 居中绘制白团团立绘
        val petBitmap = BitmapFactory.decodeResource(context.resources, petResId)
        if (petBitmap != null) {
            try {
                val targetSize = 620f
                val scale = minOf(targetSize / petBitmap.width.toFloat(), targetSize / petBitmap.height.toFloat())
                val drawW = petBitmap.width * scale
                val drawH = petBitmap.height * scale
                val left = (width - drawW) / 2f
                val top = photoRect.top + (photoRect.height() - drawH) / 2f + 10f
                val dst = RectF(left, top, left + drawW, top + drawH)
                val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(petBitmap, Rect(0, 0, petBitmap.width, petBitmap.height), dst, imgPaint)
            } finally {
                petBitmap.recycle()
            }
        }

        // 5. 拍立得底部文字区
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(54, 68, 108)
            textSize = 44f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.LEFT
        }
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(138, 150, 184)
            textSize = 34f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.RIGHT
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(123, 136, 173)
            textSize = 30f
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText(title, 76f, 940f, titlePaint)
        canvas.drawText(dateLabel, width - 76f, 938f, datePaint)
        canvas.drawText(subtitle, 76f, 1008f, subPaint)

        return bitmap
        } catch (error: Throwable) {
            bitmap.recycle()
            throw error
        }
    }
}
