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
 * into memory-safe framed/center-cropped Bitmaps.
 *
 * Hardened (SEC-04):
 * - Validates image MIME types and 15 MB import cap.
 * - Re-encodes imported photos (<= 1080px for widgets, <= 2800px for custom wallpaper) to JPEG
 *   (strips personal EXIF/GPS metadata).
 * - Guards against decompression bombs (> 16384px), extreme aspect ratios, OOM, and path traversal.
 */
object WallpaperBitmapHelper {

    const val MAX_CUSTOM_PHOTOS = 30
    const val MAX_IMPORT_BYTES = 15 * 1024 * 1024 // 15 MB
    const val MAX_IMPORT_DIMENSION = 1080
    const val MAX_WALLPAPER_IMPORT_DIMENSION = 2800
    const val MAX_DECODE_DIMENSION = 16384

    private const val DIR_DOOM_PHOTOS = "doom_photos"
    private const val DIR_DOOM_WALLPAPER = "doom_wallpaper"

    fun loadFramedWallpaper(
        context: Context,
        choiceId: String,
        customPath: String?,
        targetWidth: Int,
        targetHeight: Int,
        zoom: Float = WallpaperFramingMath.DEFAULT_ZOOM,
        panX: Float = WallpaperFramingMath.DEFAULT_PAN_X,
        @DrawableRes overrideBuiltInDrawableRes: Int? = null
    ): Bitmap {
        if (choiceId == WallpaperCatalog.ID_CUSTOM && !customPath.isNullOrBlank()) {
            loadFramedFile(
                context = context,
                path = customPath,
                targetWidth = targetWidth,
                targetHeight = targetHeight,
                zoom = zoom,
                panX = panX
            )?.let { return it }
        }
        val resId = overrideBuiltInDrawableRes ?: WallpaperCatalog.resolveDrawable(choiceId)
        return loadFramedDrawable(
            context = context,
            drawableRes = resId,
            targetWidth = targetWidth,
            targetHeight = targetHeight,
            zoom = zoom,
            panX = panX
        )
    }

    fun loadPreviewBitmap(
        context: Context,
        choiceId: String,
        customPath: String?,
        maxDim: Int = 1280,
        @DrawableRes overrideBuiltInDrawableRes: Int? = null
    ): Bitmap {
        val safeMax = maxDim.coerceIn(256, 2048)
        if (choiceId == WallpaperCatalog.ID_CUSTOM && !customPath.isNullOrBlank()) {
            decodeRawSafeFile(context, customPath, safeMax, safeMax)?.let { return it }
        }
        val resId = overrideBuiltInDrawableRes ?: WallpaperCatalog.resolveDrawable(choiceId)
        decodeRawSafeDrawable(context, resId, safeMax, safeMax)?.let { return it }
        return loadFramedDrawable(context, resId, safeMax, (safeMax * 16) / 9)
    }

    fun loadCenterCroppedDrawable(
        context: Context,
        @DrawableRes drawableRes: Int,
        targetWidth: Int,
        targetHeight: Int,
        horizontalFocusBias: Float = WallpaperFramingMath.DEFAULT_PAN_X
    ): Bitmap = loadFramedDrawable(
        context = context,
        drawableRes = drawableRes,
        targetWidth = targetWidth,
        targetHeight = targetHeight,
        zoom = WallpaperFramingMath.DEFAULT_ZOOM,
        panX = horizontalFocusBias
    )

    fun loadFramedDrawable(
        context: Context,
        @DrawableRes drawableRes: Int,
        targetWidth: Int,
        targetHeight: Int,
        zoom: Float = WallpaperFramingMath.DEFAULT_ZOOM,
        panX: Float = WallpaperFramingMath.DEFAULT_PAN_X
    ): Bitmap {
        val safeW = targetWidth.coerceAtLeast(1)
        val safeH = targetHeight.coerceAtLeast(1)
        val clampedZoom = WallpaperFramingMath.clampZoom(zoom)
        val clampedPanX = WallpaperFramingMath.clampPanX(panX)

        val raw = decodeRawSafeDrawable(context, drawableRes, safeW, safeH)
        if (raw != null) {
            val cropped = cropBitmapWithFraming(raw, safeW, safeH, clampedZoom, clampedPanX)
            if (cropped !== raw) raw.recycle()
            return cropped
        }

        val drawable = ContextCompat.getDrawable(context, drawableRes)
        val output = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        if (drawable != null) {
            val canvas = Canvas(output)
            val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: safeW
            val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: safeH
            val transform = WallpaperFramingMath.computeCropTransform(
                sourceWidth = intrinsicW,
                sourceHeight = intrinsicH,
                targetWidth = safeW,
                targetHeight = safeH,
                zoom = clampedZoom,
                panX = clampedPanX
            )
            val left = transform.translateX.roundToInt()
            val top = transform.translateY.roundToInt()
            val drawW = transform.scaledWidth.roundToInt()
            val drawH = transform.scaledHeight.roundToInt()
            drawable.setBounds(left, top, left + drawW, top + drawH)
            drawable.draw(canvas)
        }
        return output
    }

    fun loadCenterCroppedFile(
        context: Context,
        path: String,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? = loadFramedFile(
        context = context,
        path = path,
        targetWidth = targetWidth,
        targetHeight = targetHeight,
        zoom = WallpaperFramingMath.DEFAULT_ZOOM,
        panX = WallpaperFramingMath.DEFAULT_PAN_X
    )

    fun loadFramedFile(
        context: Context,
        path: String,
        targetWidth: Int,
        targetHeight: Int,
        zoom: Float = WallpaperFramingMath.DEFAULT_ZOOM,
        panX: Float = WallpaperFramingMath.DEFAULT_PAN_X
    ): Bitmap? {
        val safeW = targetWidth.coerceAtLeast(1)
        val safeH = targetHeight.coerceAtLeast(1)
        val raw = decodeRawSafeFile(context, path, safeW, safeH) ?: return null
        val cropped = cropBitmapWithFraming(raw, safeW, safeH, zoom, panX)
        if (cropped !== raw) raw.recycle()
        return cropped
    }

    fun customWallpaperFile(context: Context): File {
        val dir = File(context.applicationContext.filesDir, DIR_DOOM_WALLPAPER).apply { mkdirs() }
        return File(dir, "custom_wallpaper.jpg")
    }

    fun importSanitizedPhoto(
        context: Context,
        uri: Uri,
        destFile: File,
        maxDimension: Int = MAX_IMPORT_DIMENSION
    ): Boolean {
        val safeMaxDim = maxDimension.coerceIn(512, MAX_WALLPAPER_IMPORT_DIMENSION)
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
                safeMaxDim,
                safeMaxDim
            )
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = try {
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
        } catch (_: OutOfMemoryError) {
            null
        } ?: return false

        val resized = fitInsideSquare(decoded, safeMaxDim)
        if (resized !== decoded) decoded.recycle()

        return try {
            destFile.parentFile?.mkdirs()
            FileOutputStream(destFile).use { fos ->
                if (!resized.compress(Bitmap.CompressFormat.JPEG, 90, fos)) {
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

    private fun isAllowedLocalImageFile(context: Context, path: String): File? {
        val file = try {
            File(path).canonicalFile
        } catch (_: Exception) {
            return null
        }
        if (!file.isFile) return null
        val filesRoot = context.applicationContext.filesDir
        val photosRoot = File(filesRoot, DIR_DOOM_PHOTOS).canonicalFile
        val wallpaperRoot = File(filesRoot, DIR_DOOM_WALLPAPER).canonicalFile
        val allowed = file.path.startsWith(photosRoot.path + File.separator) ||
            file.path.startsWith(wallpaperRoot.path + File.separator)
        return if (allowed) file else null
    }

    private fun decodeRawSafeDrawable(
        context: Context,
        @DrawableRes drawableRes: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, drawableRes, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 ||
            bounds.outWidth > MAX_DECODE_DIMENSION || bounds.outHeight > MAX_DECODE_DIMENSION
        ) {
            return null
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return try {
            BitmapFactory.decodeResource(context.resources, drawableRes, decodeOpts)
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun decodeRawSafeFile(
        context: Context,
        path: String,
        reqWidth: Int,
        reqHeight: Int
    ): Bitmap? {
        val file = isAllowedLocalImageFile(context, path) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 ||
            bounds.outWidth > MAX_DECODE_DIMENSION || bounds.outHeight > MAX_DECODE_DIMENSION
        ) {
            return null
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return try {
            BitmapFactory.decodeFile(file.path, decodeOpts)
        } catch (_: OutOfMemoryError) {
            null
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

    private fun cropBitmapWithFraming(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        zoom: Float,
        panX: Float
    ): Bitmap {
        val clampedZoom = WallpaperFramingMath.clampZoom(zoom)
        if (source.width == targetWidth && source.height == targetHeight && clampedZoom == 1.0f) {
            return source
        }
        val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val transform = WallpaperFramingMath.computeCropTransform(
            sourceWidth = source.width,
            sourceHeight = source.height,
            targetWidth = targetWidth,
            targetHeight = targetHeight,
            zoom = clampedZoom,
            panX = panX
        )
        val matrix = Matrix().apply {
            setScale(transform.scale, transform.scale)
            postTranslate(transform.translateX, transform.translateY)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return output
    }

    fun roundBitmapCorners(source: Bitmap, cornerRadiusPx: Float): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val r = cornerRadiusPx.coerceIn(0f, minOf(w, h) * 0.5f)
        if (r <= 0f) return source

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val path = android.graphics.Path().apply {
            addRoundRect(
                0f, 0f, w.toFloat(), h.toFloat(),
                r, r,
                android.graphics.Path.Direction.CW
            )
        }
        canvas.clipPath(path)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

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
