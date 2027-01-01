package com.jkos.app.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Loads drawable resources (4K JPG/PNG or VectorDrawable) and sanitized local user photos
 * into memory-safe center-cropped Bitmaps.
 *
 * Hardened (SEC-04):
 * - Validates image MIME types and 15 MB import cap.
 * - Re-encodes imported photos to <= 1080px JPEG (strips personal EXIF/GPS metadata).
 * - Guards against decompression bombs (> 16384px), extreme aspect ratios, OOM, and path traversal.
 */
object WallpaperBitmapHelper {

    const val MAX_CUSTOM_PHOTOS = 30
    const val MAX_IMPORT_BYTES = 15 * 1024 * 1024 // 15 MB
    const val MAX_IMPORT_DIMENSION = 1080
    const val MAX_DECODE_DIMENSION = 16384

    fun loadCenterCroppedDrawable(
        context: Context,
        @DrawableRes drawableRes: Int,
        targetWidth: Int,
        targetHeight: Int,
        horizontalFocusBias: Float = 0.5f
    ): Bitmap {
        val safeW = targetWidth.coerceAtLeast(1)
        val safeH = targetHeight.coerceAtLeast(1)
        val bias = horizontalFocusBias.coerceIn(0f, 1f)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, drawableRes, bounds)
        if (bounds.outWidth > 0 && bounds.outHeight > 0 &&
            bounds.outWidth <= MAX_DECODE_DIMENSION && bounds.outHeight <= MAX_DECODE_DIMENSION
        ) {
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, safeW, safeH)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = try {
                BitmapFactory.decodeResource(context.resources, drawableRes, decodeOpts)
            } catch (_: OutOfMemoryError) {
                null
            }
            if (raw != null) {
                val cropped = centerCropBitmap(raw, safeW, safeH, bias)
                if (cropped !== raw) raw.recycle()
                return cropped
            }
        }

        val drawable = ContextCompat.getDrawable(context, drawableRes)
        val output = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        if (drawable != null) {
            val canvas = Canvas(output)
            val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: safeW
            val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: safeH
            val scale = max(safeW.toFloat() / intrinsicW, safeH.toFloat() / intrinsicH)
            val drawW = (intrinsicW * scale).roundToInt()
            val drawH = (intrinsicH * scale).roundToInt()
            val left = ((safeW - drawW) * bias).roundToInt()
            val top = (safeH - drawH) / 2
            drawable.setBounds(left, top, left + drawW, top + drawH)
            drawable.draw(canvas)
        }
        return output
    }

    /**
     * Loads a local custom photo strictly constrained to `filesDir/doom_photos` with
     * decompression-bomb, extreme-aspect-ratio, and OOM protections.
     */
    fun loadCenterCroppedFile(
        context: Context,
        path: String,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? {
        val photosRoot = File(context.applicationContext.filesDir, "doom_photos").canonicalFile
        val file = File(path).canonicalFile
        if (!file.path.startsWith(photosRoot.path + File.separator) || !file.isFile) {
            return null
        }

        val safeW = targetWidth.coerceAtLeast(1)
        val safeH = targetHeight.coerceAtLeast(1)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 ||
            bounds.outWidth > MAX_DECODE_DIMENSION || bounds.outHeight > MAX_DECODE_DIMENSION
        ) {
            return null
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, safeW, safeH)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = try {
            BitmapFactory.decodeFile(file.path, decodeOpts)
        } catch (_: OutOfMemoryError) {
            null
        } ?: return null

        val cropped = centerCropBitmap(raw, safeW, safeH, 0.5f)
        if (cropped !== raw) raw.recycle()
        return cropped
    }

    /**
     * Validates image MIME types, reads at most [MAX_IMPORT_BYTES], downsamples & re-encodes
     * into a clean <= 1080px JPEG inside `filesDir/doom_photos` (stripping EXIF/GPS metadata).
     * Cleans up any partial file on error.
     */
    fun importSanitizedPhoto(context: Context, uri: Uri, destFile: File): Boolean {
        val mime = context.contentResolver.getType(uri)
        if (mime != null && !mime.startsWith("image/", ignoreCase = true)) {
            return false
        }

        val rawBytes = try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > MAX_IMPORT_BYTES) return false
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            } ?: return false
        } catch (_: Exception) {
            return false
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 ||
            bounds.outWidth > MAX_DECODE_DIMENSION || bounds.outHeight > MAX_DECODE_DIMENSION
        ) {
            return false
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                MAX_IMPORT_DIMENSION,
                MAX_IMPORT_DIMENSION
            )
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = try {
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
        } catch (_: OutOfMemoryError) {
            null
        } ?: return false

        val resized = fitInsideSquare(decoded, MAX_IMPORT_DIMENSION)
        if (resized !== decoded) decoded.recycle()

        return try {
            FileOutputStream(destFile).use { fos ->
                if (!resized.compress(Bitmap.CompressFormat.JPEG, 88, fos)) {
                    destFile.delete()
                    return false
                }
            }
            destFile.exists() && destFile.length() > 0L
        } catch (_: Exception) {
            destFile.delete()
            false
        } finally {
            if (!resized.isRecycled) resized.recycle()
        }
    }

    private fun fitInsideSquare(source: Bitmap, maxDim: Int): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDim) return source
        val scale = maxDim.toFloat() / largest.toFloat()
        val newW = (source.width * scale).roundToInt().coerceAtLeast(1)
        val newH = (source.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    private fun centerCropBitmap(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        horizontalFocusBias: Float
    ): Bitmap {
        if (source.width == targetWidth && source.height == targetHeight) return source
        val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val scale = max(
            targetWidth.toFloat() / source.width.toFloat(),
            targetHeight.toFloat() / source.height.toFloat()
        )
        val dx = (targetWidth - source.width * scale) * horizontalFocusBias.coerceIn(0f, 1f)
        val dy = (targetHeight - source.height * scale) * 0.5f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return output
    }

    /**
     * Computes power-of-2 sample size while also bounding extreme aspect ratios so
     * neither decoded dimension exceeds `max(reqW, reqH) * 2`.
     */
    internal fun calculateInSampleSize(rawW: Int, rawH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        val maxAllowedDim = (max(reqW, reqH) * 2).coerceAtLeast(512)
        if (rawH > reqH || rawW > reqW) {
            val halfH = rawH / 2
            val halfW = rawW / 2
            while (((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) ||
                (rawW / inSampleSize) > maxAllowedDim ||
                (rawH / inSampleSize) > maxAllowedDim
            ) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
