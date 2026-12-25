package com.alamin.smartmediapicker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object WatermarkEngine {
    private const val MAX_OUTPUT_DIMENSION = 2048
    private const val CACHE_SUBDIR = "watermarked"
    private const val CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    fun applyWatermark(
        source: Bitmap,
        config: WatermarkConfig,
        logoBitmap: Bitmap? = null,
    ): Bitmap {
        val output = source.copy(Bitmap.Config.ARGB_8888, true)
        val hasText = config.mode != WatermarkMode.LOGO && config.text.trim().isNotEmpty()
        val activeLogo = if (config.mode != WatermarkMode.TEXT) logoBitmap else null
        if (!hasText && activeLogo == null) return output

        val canvas = Canvas(output)
        val w = output.width.toFloat()
        val h = output.height.toFloat()
        val minSide = minOf(w, h)
        val padding = (minSide * 0.042f).coerceIn(14f, 96f)
        val alphaInt = (config.opacityPercent.coerceIn(0.2f, 1f) * 255f).roundToInt()

        val text = config.text.trim()
        val computedTextSize = (minSide * (0.030f + config.sizePercent * 0.055f)).coerceIn(18f, 150f)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = computedTextSize
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            color = when (config.style) {
                WatermarkStyle.LIGHT_BADGE -> Color.argb(alphaInt, 15, 23, 42)
                else -> Color.argb(alphaInt, 255, 255, 255)
            }
            if (config.style == WatermarkStyle.CLEAN_WHITE) {
                setShadowLayer(
                    computedTextSize * 0.20f,
                    1.5f,
                    2f,
                    Color.argb((alphaInt * 0.85f).roundToInt(), 0, 0, 0)
                )
            }
        }

        val logoTargetHeight = (minSide * (0.055f + config.sizePercent * 0.12f)).coerceIn(28f, 340f)
        var logoW = 0f
        var logoH = 0f
        if (activeLogo != null && activeLogo.height > 0 && activeLogo.width > 0) {
            val ratio = activeLogo.width.toFloat() / activeLogo.height.toFloat()
            logoH = logoTargetHeight
            logoW = logoTargetHeight * ratio
            val maxLogoW = w * 0.42f
            if (logoW > maxLogoW) {
                val scale = maxLogoW / logoW
                logoW *= scale
                logoH *= scale
            }
        }

        var textW = 0f
        var textH = 0f
        val textBounds = Rect()
        if (hasText) {
            textPaint.getTextBounds(text, 0, text.length, textBounds)
            textW = textPaint.measureText(text)
            textH = max(textBounds.height().toFloat(), computedTextSize * 0.9f)
        }

        val gap = if (activeLogo != null && hasText) padding * 0.42f else 0f
        val contentW = logoW + gap + textW
        val contentH = max(logoH, textH)

        val badgePadH = if (config.style == WatermarkStyle.CLEAN_WHITE) 0f else (computedTextSize * 0.52f).coerceIn(10f, 32f)
        val badgePadV = if (config.style == WatermarkStyle.CLEAN_WHITE) 0f else (computedTextSize * 0.34f).coerceIn(8f, 24f)

        val boxW = contentW + badgePadH * 2
        val boxH = contentH + badgePadV * 2

        val boxLeft = when (config.position) {
            WatermarkPosition.TOP_LEFT, WatermarkPosition.BOTTOM_LEFT -> padding
            WatermarkPosition.TOP_RIGHT, WatermarkPosition.BOTTOM_RIGHT -> w - boxW - padding
            WatermarkPosition.CENTER -> (w - boxW) / 2f
        }.coerceIn(0f, max(0f, w - boxW))

        val boxTop = when (config.position) {
            WatermarkPosition.TOP_LEFT, WatermarkPosition.TOP_RIGHT -> padding
            WatermarkPosition.BOTTOM_LEFT, WatermarkPosition.BOTTOM_RIGHT -> h - boxH - padding
            WatermarkPosition.CENTER -> (h - boxH) / 2f
        }.coerceIn(0f, max(0f, h - boxH))

        if (config.style != WatermarkStyle.CLEAN_WHITE) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (config.style == WatermarkStyle.DARK_BADGE) {
                    Color.argb((alphaInt * 0.58f).roundToInt(), 15, 23, 42)
                } else {
                    Color.argb((alphaInt * 0.82f).roundToInt(), 255, 255, 255)
                }
            }
            val radius = (boxH * 0.28f).coerceIn(8f, 36f)
            canvas.drawRoundRect(
                RectF(boxLeft, boxTop, boxLeft + boxW, boxTop + boxH),
                radius,
                radius,
                bgPaint
            )
        }

        var cursorX = boxLeft + badgePadH
        val centerY = boxTop + boxH / 2f

        if (activeLogo != null && logoW > 0f && logoH > 0f) {
            val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = alphaInt
            }
            val dest = RectF(
                cursorX,
                centerY - logoH / 2f,
                cursorX + logoW,
                centerY + logoH / 2f
            )
            canvas.drawBitmap(activeLogo, null, dest, logoPaint)
            cursorX += logoW + gap
        }

        if (hasText) {
            val fm = textPaint.fontMetrics
            val baseline = centerY - (fm.ascent + fm.descent) / 2f
            canvas.drawText(text, cursorX, baseline, textPaint)
        }

        return output
    }

    suspend fun createWatermarkedUri(
        context: Context,
        sourceUri: Uri,
        config: WatermarkConfig,
    ): Uri = withContext(Dispatchers.IO) {
        cleanupOldCacheFiles(context)

        val decoded = decodeSampledBitmapWithExif(context, sourceUri, MAX_OUTPUT_DIMENSION)
            ?: throw IllegalStateException("Could not open this image")

        val logoBitmap = if (config.mode != WatermarkMode.TEXT && !config.logoPath.isNullOrBlank()) {
            loadLogoBitmap(config.logoPath)
        } else {
            null
        }

        val watermarked = applyWatermark(decoded, config, logoBitmap)
        if (watermarked !== decoded) decoded.recycle()
        logoBitmap?.recycle()

        val folder = File(context.cacheDir, CACHE_SUBDIR).apply { mkdirs() }
        val tag = sourceUri.lastPathSegment?.filter { it.isLetterOrDigit() }?.take(10) ?: "img"
        val file = File(folder, "smp_${System.currentTimeMillis()}_$tag.jpg")
        FileOutputStream(file).use { out ->
            watermarked.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        watermarked.recycle()

        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun loadLogoBitmap(logoPath: String?): Bitmap? {
        if (logoPath.isNullOrBlank()) return null
        val file = File(logoPath)
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(logoPath, bounds)
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, 512)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(logoPath, opts)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeSampledBitmapWithExif(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        return try {
            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return null

            applyExifTransform(raw, orientation)
        } catch (_: Exception) {
            null
        }
    }

    private fun applyExifTransform(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return try {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        } catch (_: Exception) {
            bitmap
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val longest = max(width, height)
        while (longest / inSampleSize > maxDim) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun cleanupOldCacheFiles(context: Context) {
        val dir = File(context.cacheDir, CACHE_SUBDIR)
        if (!dir.exists()) return
        val cutoff = System.currentTimeMillis() - CACHE_MAX_AGE_MS
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                runCatching { file.delete() }
            }
        }
    }
}
