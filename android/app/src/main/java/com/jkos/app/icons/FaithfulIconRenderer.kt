package com.jkos.app.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import com.jkos.app.theme.IconTinter
import com.jkos.app.theme.ThemeEngine
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure JVM-testable pixel, transparency, and inset styling math for [FaithfulIconRenderer].
 *
 * Converts any real Android app icon or bundled classic icon into jkOS v2.0.0's true clear
 * tinted glass aesthetic:
 * - Sleeker inset footprint (`12.5%` transparent margin per side → `75%` visible rounded card)
 * - `doom_emerald`: true clear dark-emerald glass (`#050C08`, `alpha = 68..88/255`) + thin emerald rim (`#10E068` → `#00C853` → `#087838`)
 * - `phantom_violet`: true clear deep-plum glass (`#12061B`, `alpha = 68..88/255`) + electric violet/magenta rim (`#E040FB` → `#A855F7` → `#6B21A8`)
 * - Razor-thin top specular sheen (`#48FFFFFF` → `#00FFFFFF`)
 * - 100% opaque luminous white/silver official logo (`alpha = 255`) floating cleanly inside
 */
object FaithfulIconStyleMath {

    /** True clear glass plate mid opacity (~30.6% opaque, strictly within 64..96/255). */
    const val FRAME_PLATE_ALPHA: Int = 78

    /** Top edge clear glass opacity (~34.5% opaque, strictly within 64..96/255). */
    const val FRAME_TOP_ALPHA: Int = 88

    /** Bottom edge clear glass opacity (~26.7% opaque, strictly within 64..96/255). */
    const val FRAME_BOTTOM_ALPHA: Int = 68

    /** Matching translucent glass alpha for classic icon mode (~30.6% opaque). */
    const val CLASSIC_ICON_ALPHA: Int = FRAME_PLATE_ALPHA

    /** Transparent outer margin fraction on each side (12.5% per side → 75% visible card width). */
    const val ICON_INSET_FRACTION: Float = 0.125f

    /** True clear dark-emerald tinted glass gradient (`#050C08` core, zero grey wash). */
    const val FRAME_TOP_ARGB: Int = (FRAME_TOP_ALPHA shl 24) or 0x0007120C
    const val FRAME_MID_ARGB: Int = (FRAME_PLATE_ALPHA shl 24) or 0x00050C08
    const val FRAME_BOTTOM_ARGB: Int = (FRAME_BOTTOM_ALPHA shl 24) or 0x00040A06

    /** True clear deep-plum tinted glass gradient for `phantom_violet` (`#12061B` core). */
    const val VIOLET_FRAME_TOP_ARGB: Int = (FRAME_TOP_ALPHA shl 24) or 0x00180824
    const val VIOLET_FRAME_MID_ARGB: Int = (FRAME_PLATE_ALPHA shl 24) or 0x0012061B
    const val VIOLET_FRAME_BOTTOM_ARGB: Int = (FRAME_BOTTOM_ALPHA shl 24) or 0x000C0412

    /** Razor-thin top specular sheen (`#48FFFFFF` → `#00FFFFFF`). */
    const val SPECULAR_TOP_ARGB: Int = 0x48FFFFFF
    const val SPECULAR_BOTTOM_ARGB: Int = 0x00FFFFFF

    const val EMERALD_VIVID_ARGB: Int = 0xFF10E068.toInt()
    const val EMERALD_PRIMARY_ARGB: Int = 0xFF00C853.toInt()
    const val EMERALD_DEEP_ARGB: Int = 0xFF087838.toInt()

    const val VIOLET_VIVID_ARGB: Int = 0xFFE040FB.toInt()
    const val VIOLET_PRIMARY_ARGB: Int = 0xFFA855F7.toInt()
    const val VIOLET_DEEP_ARGB: Int = 0xFF6B21A8.toInt()

    const val LOGO_WHITE_R = 0xF5
    const val LOGO_WHITE_G = 0xFF
    const val LOGO_WHITE_B = 0xF8

    const val LOGO_SILVER_R = 0xCE
    const val LOGO_SILVER_G = 0xDC
    const val LOGO_SILVER_B = 0xD4

    const val LOGO_MID_R = 0xA4
    const val LOGO_MID_G = 0xBA
    const val LOGO_MID_B = 0xAE

    const val LOGO_ETCH_R = 0x10
    const val LOGO_ETCH_G = 0x1C
    const val LOGO_ETCH_B = 0x15

    data class StyledLogoResult(
        val pixels: IntArray,
        val isFullArtwork: Boolean,
        val visiblePixelCount: Int
    )

    fun computeOuterInsetPx(sizePx: Int): Float = sizePx.coerceAtLeast(1) * ICON_INSET_FRACTION

    fun computeVisibleCardSizePx(sizePx: Int): Float =
        (sizePx.coerceAtLeast(1) - 2f * computeOuterInsetPx(sizePx)).coerceAtLeast(1f)

    fun computeCornerRadiusPx(sizePx: Int): Float = computeVisibleCardSizePx(sizePx) * 0.255f

    fun computeRimStrokeWidthPx(sizePx: Int): Float =
        (computeVisibleCardSizePx(sizePx) * 0.020f).coerceAtLeast(1.6f)

    fun relativeLuminance(argb: Int): Float {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0f, 1f)
    }

    fun rgbDistance(argbA: Int, argbB: Int): Float {
        val dr = (((argbA ushr 16) and 0xFF) - ((argbB ushr 16) and 0xFF)) / 255f
        val dg = (((argbA ushr 8) and 0xFF) - ((argbB ushr 8) and 0xFF)) / 255f
        val db = ((argbA and 0xFF) - (argbB and 0xFF)) / 255f
        return (sqrt(dr * dr + dg * dg + db * db) / 1.7320508f).coerceIn(0f, 1f)
    }

    fun emeraldRimColorAt(t: Float): Int {
        val clamped = t.coerceIn(0f, 1f)
        return if (clamped <= 0.5f) {
            lerpArgb(EMERALD_VIVID_ARGB, EMERALD_PRIMARY_ARGB, clamped * 2f)
        } else {
            lerpArgb(EMERALD_PRIMARY_ARGB, EMERALD_DEEP_ARGB, (clamped - 0.5f) * 2f)
        }
    }

    fun violetRimColorAt(t: Float): Int {
        val clamped = t.coerceIn(0f, 1f)
        return if (clamped <= 0.5f) {
            lerpArgb(VIOLET_VIVID_ARGB, VIOLET_PRIMARY_ARGB, clamped * 2f)
        } else {
            lerpArgb(VIOLET_PRIMARY_ARGB, VIOLET_DEEP_ARGB, (clamped - 0.5f) * 2f)
        }
    }

    fun frameMidArgb(isVioletTheme: Boolean): Int =
        if (isVioletTheme) VIOLET_FRAME_MID_ARGB else FRAME_MID_ARGB

    fun lerpArgb(argbA: Int, argbB: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val a = (((argbA ushr 24) and 0xFF) + (((argbB ushr 24) and 0xFF) - ((argbA ushr 24) and 0xFF)) * f).roundToInt().coerceIn(0, 255)
        val r = (((argbA ushr 16) and 0xFF) + (((argbB ushr 16) and 0xFF) - ((argbA ushr 16) and 0xFF)) * f).roundToInt().coerceIn(0, 255)
        val g = (((argbA ushr 8) and 0xFF) + (((argbB ushr 8) and 0xFF) - ((argbA ushr 8) and 0xFF)) * f).roundToInt().coerceIn(0, 255)
        val b = ((argbA and 0xFF) + ((argbB and 0xFF) - (argbA and 0xFF)) * f).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge1 == edge0) return if (x < edge0) 0f else 1f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun detectOpaqueEdgeBackground(pixels: IntArray, width: Int, height: Int): Int? {
        if (width < 4 || height < 4 || pixels.size < width * height) return null

        var borderTotal = 0
        var borderTransparent = 0
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var opaqueCount = 0

        for (x in 0 until width) {
            for (y in intArrayOf(0, 1, height - 2, height - 1)) {
                val p = pixels[y * width + x]
                val a = (p ushr 24) and 0xFF
                borderTotal++
                if (a < 128) {
                    borderTransparent++
                } else {
                    sumR += (p ushr 16) and 0xFF
                    sumG += (p ushr 8) and 0xFF
                    sumB += p and 0xFF
                    opaqueCount++
                }
            }
        }
        for (y in 2 until height - 2) {
            for (x in intArrayOf(0, 1, width - 2, width - 1)) {
                val p = pixels[y * width + x]
                val a = (p ushr 24) and 0xFF
                borderTotal++
                if (a < 128) {
                    borderTransparent++
                } else {
                    sumR += (p ushr 16) and 0xFF
                    sumG += (p ushr 8) and 0xFF
                    sumB += p and 0xFF
                    opaqueCount++
                }
            }
        }

        if (borderTotal == 0 || borderTransparent.toFloat() / borderTotal > 0.22f || opaqueCount == 0) {
            return null
        }

        val avgBg = (0xFF shl 24) or
            (((sumR / opaqueCount).toInt() and 0xFF) shl 16) or
            (((sumG / opaqueCount).toInt() and 0xFF) shl 8) or
            ((sumB / opaqueCount).toInt() and 0xFF)

        var matching = 0
        for (x in 0 until width) {
            for (y in intArrayOf(0, height - 1)) {
                val p = pixels[y * width + x]
                if (((p ushr 24) and 0xFF) >= 128 && rgbDistance(p, avgBg) <= 0.16f) matching++
            }
        }
        for (y in 1 until height - 1) {
            for (x in intArrayOf(0, width - 1)) {
                val p = pixels[y * width + x]
                if (((p ushr 24) and 0xFF) >= 128 && rgbDistance(p, avgBg) <= 0.16f) matching++
            }
        }
        val perimeterCount = 2 * width + 2 * (height - 2)
        return if (perimeterCount > 0 && matching.toFloat() / perimeterCount >= 0.72f) {
            avgBg
        } else {
            null
        }
    }

    fun styleLogoPixels(pixels: IntArray, width: Int, height: Int): StyledLogoResult {
        val total = width * height
        if (width <= 0 || height <= 0 || pixels.size < total) {
            return StyledLogoResult(IntArray(0), isFullArtwork = false, visiblePixelCount = 0)
        }

        var transparentCount = 0
        for (i in 0 until total) {
            if (((pixels[i] ushr 24) and 0xFF) < 128) transparentCount++
        }
        val transparentRatio = transparentCount.toFloat() / total.toFloat()

        val edgeBg: Int? = if (transparentRatio < 0.12f) {
            detectOpaqueEdgeBackground(pixels, width, height)
        } else {
            null
        }
        val isFullArtwork = (transparentRatio < 0.12f && edgeBg == null)

        val effAlpha = IntArray(total)
        val lumArray = FloatArray(total)
        var minLum = 1f
        var maxLum = 0f
        var visibleCount = 0

        for (i in 0 until total) {
            val p = pixels[i]
            val srcA = (p ushr 24) and 0xFF
            val a = if (edgeBg != null && srcA > 0) {
                val dist = rgbDistance(p, edgeBg)
                val mask = smoothstep(0.08f, 0.22f, dist)
                (srcA * mask).roundToInt().coerceIn(0, 255)
            } else {
                srcA
            }
            effAlpha[i] = a
            val lum = relativeLuminance(p)
            lumArray[i] = lum
            if (a >= 96) {
                visibleCount++
                if (lum < minLum) minLum = lum
                if (lum > maxLum) maxLum = lum
            }
        }

        if (visibleCount == 0) {
            return StyledLogoResult(IntArray(total), isFullArtwork = false, visiblePixelCount = 0)
        }

        val lumSpread = (maxLum - minLum).coerceAtLeast(0f)
        val isMonochromeOrDarkGlyph = !isFullArtwork && (lumSpread < 0.14f || maxLum < 0.28f)
        val out = IntArray(total)
        val invH = 1f / (height - 1).coerceAtLeast(1).toFloat()

        for (y in 0 until height) {
            val yNorm = y * invH
            val sheenR = LOGO_WHITE_R + (LOGO_SILVER_R - LOGO_WHITE_R) * yNorm
            val sheenG = LOGO_WHITE_G + (LOGO_SILVER_G - LOGO_WHITE_G) * yNorm
            val sheenB = LOGO_WHITE_B + (LOGO_SILVER_B - LOGO_WHITE_B) * yNorm

            val rowOffset = y * width
            for (x in 0 until width) {
                val i = rowOffset + x
                val a = effAlpha[i]
                if (a == 0) {
                    out[i] = 0
                    continue
                }

                val lum = lumArray[i]
                val normLum = if (lumSpread > 0.001f) {
                    ((lum - minLum) / lumSpread).coerceIn(0f, 1f)
                } else {
                    1f
                }

                val rOut: Int
                val gOut: Int
                val bOut: Int

                when {
                    isMonochromeOrDarkGlyph -> {
                        rOut = sheenR.roundToInt()
                        gOut = sheenG.roundToInt()
                        bOut = sheenB.roundToInt()
                    }
                    isFullArtwork -> {
                        val contrasted = smoothstep(0.08f, 0.92f, normLum)
                        val t = contrasted.pow(0.85f)
                        rOut = (LOGO_ETCH_R + (sheenR - LOGO_ETCH_R) * t).roundToInt()
                        gOut = (LOGO_ETCH_G + (sheenG - LOGO_ETCH_G) * t).roundToInt()
                        bOut = (LOGO_ETCH_B + (sheenB - LOGO_ETCH_B) * t).roundToInt()
                    }
                    lum < 0.14f && maxLum > 0.35f -> {
                        val carve = (lum / 0.14f).coerceIn(0f, 1f)
                        rOut = (LOGO_ETCH_R + 18 * carve).roundToInt()
                        gOut = (LOGO_ETCH_G + 24 * carve).roundToInt()
                        bOut = (LOGO_ETCH_B + 20 * carve).roundToInt()
                    }
                    else -> {
                        val brightT = normLum.pow(0.72f)
                        rOut = (LOGO_MID_R + (sheenR - LOGO_MID_R) * brightT).roundToInt()
                        gOut = (LOGO_MID_G + (sheenG - LOGO_MID_G) * brightT).roundToInt()
                        bOut = (LOGO_MID_B + (sheenB - LOGO_MID_B) * brightT).roundToInt()
                    }
                }

                out[i] = (a shl 24) or
                    (rOut.coerceIn(0, 255) shl 16) or
                    (gOut.coerceIn(0, 255) shl 8) or
                    bOut.coerceIn(0, 255)
            }
        }

        return StyledLogoResult(
            pixels = out,
            isFullArtwork = isFullArtwork,
            visiblePixelCount = visibleCount
        )
    }

    fun extractClassicLogoPixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        isVioletTheme: Boolean = false
    ): StyledLogoResult {
        val total = width * height
        if (width <= 0 || height <= 0 || pixels.size < total) {
            return StyledLogoResult(IntArray(0), isFullArtwork = false, visiblePixelCount = 0)
        }

        val marginX = (width * 0.15f).roundToInt()
        val marginY = (height * 0.15f).roundToInt()
        val out = IntArray(total)
        var visibleCount = 0

        for (y in marginY until (height - marginY)) {
            val rowOffset = y * width
            for (x in marginX until (width - marginX)) {
                val i = rowOffset + x
                val p = pixels[i]
                val srcA = (p ushr 24) and 0xFF
                if (srcA < 32) continue

                val lum = relativeLuminance(p)
                if (lum <= 0.13f) continue

                val mask = smoothstep(0.13f, 0.27f, lum)
                val rawA = (srcA * mask).roundToInt().coerceIn(0, 255)
                val finalA = if (rawA >= 196) 255 else rawA
                if (finalA == 0) continue

                if (finalA >= 96) visibleCount++

                val r = ((p ushr 16) and 0xFF)
                val g = ((p ushr 8) and 0xFF)
                val b = (p and 0xFF)
                val isEmeraldAccent = g > r + 40 && g > b + 20
                val rOut: Int
                val gOut: Int
                val bOut: Int
                if (isEmeraldAccent) {
                    rOut = r
                    gOut = (g * 1.06f).roundToInt().coerceIn(0, 255)
                    bOut = b
                } else {
                    rOut = (r * 1.08f + 10f).roundToInt().coerceIn(0, 255)
                    gOut = (g * 1.08f + 12f).roundToInt().coerceIn(0, 255)
                    bOut = (b * 1.08f + 10f).roundToInt().coerceIn(0, 255)
                }

                val argb = (finalA shl 24) or (rOut shl 16) or (gOut shl 8) or bOut
                out[i] = if (isVioletTheme) {
                    IconTinter.tintPixelForTheme(argb, ThemeEngine.THEME_PHANTOM_VIOLET)
                } else {
                    argb
                }
            }
        }

        return StyledLogoResult(
            pixels = out,
            isFullArtwork = false,
            visiblePixelCount = visibleCount
        )
    }
}

/**
 * Real-time theme-aware translucent clear-glass icon renderer for jkOS v2.0.0.
 *
 * - `doom_emerald`: clear dark-emerald glass (`#050C08`, `alpha=68..88/255`) + thin emerald rim (`#10E068`/`#00C853`).
 * - `phantom_violet`: clear deep-plum glass (`#12061B`, `alpha=68..88/255`) + thin electric violet/magenta rim (`#E040FB`/`#A855F7`).
 */
object FaithfulIconRenderer {

    private const val MAX_CACHE_BYTES = 10 * 1024 * 1024 // 10 MiB

    private val bitmapCache = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            value.allocationByteCount.coerceAtLeast(1)
    }

    private fun themeTag(isVioletTheme: Boolean): String = if (isVioletTheme) "violet" else "emerald"

    fun cacheKey(packageName: String, sizePx: Int, isVioletTheme: Boolean = false): String =
        "faithful_v2:${themeTag(isVioletTheme)}:$packageName@$sizePx"

    fun classicCacheKey(@DrawableRes drawableRes: Int, sizePx: Int, isVioletTheme: Boolean = false): String =
        "classic_v2:${themeTag(isVioletTheme)}:$drawableRes@$sizePx"

    fun getCached(packageName: String, sizePx: Int, isVioletTheme: Boolean = false): Bitmap? {
        val bmp = bitmapCache.get(cacheKey(packageName, sizePx, isVioletTheme))
        return if (bmp != null && !bmp.isRecycled) bmp else null
    }

    fun getCachedClassic(@DrawableRes drawableRes: Int, sizePx: Int, isVioletTheme: Boolean = false): Bitmap? {
        val bmp = bitmapCache.get(classicCacheKey(drawableRes, sizePx, isVioletTheme))
        return if (bmp != null && !bmp.isRecycled) bmp else null
    }

    fun clearCache() {
        bitmapCache.evictAll()
    }

    fun renderFaithfulIcon(
        context: Context,
        packageName: String,
        sizePx: Int = 192,
        isVioletTheme: Boolean = false
    ): Bitmap? = renderInstalledAppIcon(context, packageName, sizePx, isVioletTheme)

    fun renderInstalledAppIcon(
        context: Context,
        packageName: String,
        sizePx: Int = 192,
        isVioletTheme: Boolean = false
    ): Bitmap? {
        val safeSize = sizePx.coerceIn(64, 512)
        getCached(packageName, safeSize, isVioletTheme)?.let { return it }

        val drawable: Drawable = try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (_: Exception) {
            return null
        }

        val styled = renderStyledFromDrawable(drawable, safeSize, isVioletTheme) ?: return null
        bitmapCache.put(cacheKey(packageName, safeSize, isVioletTheme), styled)
        return styled
    }

    fun renderClassicFrostedIcon(
        context: Context,
        @DrawableRes drawableRes: Int,
        sizePx: Int = 192,
        isVioletTheme: Boolean = false
    ): Bitmap {
        val safeSize = sizePx.coerceIn(64, 512)
        getCachedClassic(drawableRes, safeSize, isVioletTheme)?.let { return it }

        val drawable = ContextCompat.getDrawable(context, drawableRes)
        if (drawable != null) {
            val extractSize = safeSize.coerceIn(96, 256)
            val temp = Bitmap.createBitmap(extractSize, extractSize, Bitmap.Config.ARGB_8888)
            val tempCanvas = Canvas(temp)
            drawable.setBounds(0, 0, extractSize, extractSize)
            drawable.draw(tempCanvas)

            val pixels = IntArray(extractSize * extractSize)
            temp.getPixels(pixels, 0, extractSize, 0, 0, extractSize, extractSize)
            temp.recycle()

            val extracted = FaithfulIconStyleMath.extractClassicLogoPixels(
                pixels = pixels,
                width = extractSize,
                height = extractSize,
                isVioletTheme = isVioletTheme
            )
            if (extracted.visiblePixelCount > 0) {
                val glyphBmp = Bitmap.createBitmap(extractSize, extractSize, Bitmap.Config.ARGB_8888).apply {
                    setHasAlpha(true)
                    setPixels(extracted.pixels, 0, extractSize, 0, 0, extractSize, extractSize)
                }
                val out = composeTranslucentGlassBadge(
                    logoBitmap = glyphBmp,
                    sizePx = safeSize,
                    isFullArtwork = false,
                    isVioletTheme = isVioletTheme,
                    logoPadFraction = 0.04f
                )
                glyphBmp.recycle()
                bitmapCache.put(classicCacheKey(drawableRes, safeSize, isVioletTheme), out)
                return out
            }
        }

        val out = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888).apply {
            setHasAlpha(true)
        }
        val canvas = Canvas(out)
        val s = safeSize.toFloat()
        val inset = FaithfulIconStyleMath.computeOuterInsetPx(safeSize)
        val rimWidth = FaithfulIconStyleMath.computeRimStrokeWidthPx(safeSize)
        val rect = RectF(inset, inset, s - inset, s - inset)
        val corner = FaithfulIconStyleMath.computeCornerRadiusPx(safeSize)
        drawClearGlassBase(canvas, rect, corner, isVioletTheme)
        drawThemedRim(canvas, rect, corner, rimWidth, isVioletTheme)
        bitmapCache.put(classicCacheKey(drawableRes, safeSize, isVioletTheme), out)
        return out
    }

    fun resolveIconBitmap(
        context: Context,
        entry: DoomIconEntry,
        installedPackage: String?,
        sizePx: Int = 192,
        useFaithfulStyle: Boolean,
        isVioletTheme: Boolean = false
    ): Bitmap {
        if (useFaithfulStyle && !installedPackage.isNullOrBlank()) {
            renderInstalledAppIcon(context, installedPackage, sizePx, isVioletTheme)?.let { return it }
        }
        return renderClassicFrostedIcon(context, entry.drawableRes, sizePx, isVioletTheme)
    }

    private fun renderStyledFromDrawable(
        drawable: Drawable,
        sizePx: Int,
        isVioletTheme: Boolean
    ): Bitmap? {
        val visibleCard = FaithfulIconStyleMath.computeVisibleCardSizePx(sizePx)
        val extractSize = (visibleCard * 0.74f).roundToInt().coerceIn(48, 384)
        val extracted = extractForegroundBitmap(drawable, extractSize) ?: return null

        val pixels = IntArray(extractSize * extractSize)
        extracted.getPixels(pixels, 0, extractSize, 0, 0, extractSize, extractSize)
        extracted.recycle()

        val styledResult = FaithfulIconStyleMath.styleLogoPixels(pixels, extractSize, extractSize)
        if (styledResult.visiblePixelCount == 0) return null

        val logoBitmap = Bitmap.createBitmap(extractSize, extractSize, Bitmap.Config.ARGB_8888).apply {
            setHasAlpha(true)
            setPixels(styledResult.pixels, 0, extractSize, 0, 0, extractSize, extractSize)
        }

        val output = composeTranslucentGlassBadge(
            logoBitmap = logoBitmap,
            sizePx = sizePx,
            isFullArtwork = styledResult.isFullArtwork,
            isVioletTheme = isVioletTheme
        )
        logoBitmap.recycle()
        return output
    }

    private fun extractForegroundBitmap(drawable: Drawable, targetSize: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
            val fg = drawable.foreground
            if (fg != null) {
                val fgBitmap = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
                val fgCanvas = Canvas(fgBitmap)
                val inset = -(targetSize * 0.18f).roundToInt()
                fg.setBounds(inset, inset, targetSize - inset, targetSize - inset)
                fg.draw(fgCanvas)
                if (hasVisiblePixels(fgBitmap)) {
                    return fgBitmap
                }
                fgBitmap.recycle()
            }
        }

        val fullBitmap = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(fullBitmap)
        drawable.setBounds(0, 0, targetSize, targetSize)
        drawable.draw(canvas)
        return if (hasVisiblePixels(fullBitmap)) {
            fullBitmap
        } else {
            fullBitmap.recycle()
            null
        }
    }

    private fun hasVisiblePixels(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        val stepX = (w / 12).coerceAtLeast(1)
        val stepY = (h / 12).coerceAtLeast(1)
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                if (((bmp.getPixel(x, y) ushr 24) and 0xFF) >= 32) return true
                x += stepX
            }
            y += stepY
        }
        return false
    }

    private fun drawClearGlassBase(canvas: Canvas, rect: RectF, corner: Float, isVioletTheme: Boolean) {
        val clipPath = Path().apply {
            addRoundRect(rect, corner, corner, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        val bgColors = if (isVioletTheme) {
            intArrayOf(
                FaithfulIconStyleMath.VIOLET_FRAME_TOP_ARGB,
                FaithfulIconStyleMath.VIOLET_FRAME_MID_ARGB,
                FaithfulIconStyleMath.VIOLET_FRAME_BOTTOM_ARGB
            )
        } else {
            intArrayOf(
                FaithfulIconStyleMath.FRAME_TOP_ARGB,
                FaithfulIconStyleMath.FRAME_MID_ARGB,
                FaithfulIconStyleMath.FRAME_BOTTOM_ARGB
            )
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, rect.top, 0f, rect.bottom,
                bgColors,
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, bgPaint)

        val sheenHeight = rect.height() * 0.11f
        val specularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, rect.top, 0f, rect.top + sheenHeight,
                intArrayOf(
                    FaithfulIconStyleMath.SPECULAR_TOP_ARGB,
                    FaithfulIconStyleMath.SPECULAR_BOTTOM_ARGB
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + sheenHeight, specularPaint)

        canvas.restore()
    }

    private fun composeTranslucentGlassBadge(
        logoBitmap: Bitmap,
        sizePx: Int,
        isFullArtwork: Boolean,
        isVioletTheme: Boolean,
        logoPadFraction: Float? = null
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setHasAlpha(true)
        }
        val canvas = Canvas(out)
        val s = sizePx.toFloat()
        val inset = FaithfulIconStyleMath.computeOuterInsetPx(sizePx)
        val rimWidth = FaithfulIconStyleMath.computeRimStrokeWidthPx(sizePx)
        val rect = RectF(inset, inset, s - inset, s - inset)
        val cardW = rect.width()
        val corner = FaithfulIconStyleMath.computeCornerRadiusPx(sizePx)

        drawClearGlassBase(canvas, rect, corner, isVioletTheme)

        val clipPath = Path().apply {
            addRoundRect(rect, corner, corner, Path.Direction.CW)
        }
        val padFrac = logoPadFraction ?: if (isFullArtwork) 0.09f else 0.165f
        val logoPad = cardW * padFrac
        val destRect = RectF(rect.left + logoPad, rect.top + logoPad, rect.right - logoPad, rect.bottom - logoPad)
        val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = 255
        }
        canvas.save()
        canvas.clipPath(clipPath)
        if (isFullArtwork) {
            val innerClip = Path().apply {
                addRoundRect(destRect, corner * 0.72f, corner * 0.72f, Path.Direction.CW)
            }
            canvas.clipPath(innerClip)
        }
        canvas.drawBitmap(logoBitmap, null, destRect, logoPaint)
        canvas.restore()

        drawThemedRim(canvas, rect, corner, rimWidth, isVioletTheme)

        return out
    }

    private fun drawThemedRim(
        canvas: Canvas,
        rect: RectF,
        corner: Float,
        rimWidth: Float,
        isVioletTheme: Boolean
    ) {
        val rimGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = rimWidth * 1.6f
            color = if (isVioletTheme) {
                Color.argb(62, 168, 85, 247)
            } else {
                Color.argb(56, 0, 200, 83)
            }
        }
        canvas.drawRoundRect(rect, corner, corner, rimGlowPaint)

        val rimColors = if (isVioletTheme) {
            intArrayOf(
                FaithfulIconStyleMath.VIOLET_VIVID_ARGB,
                FaithfulIconStyleMath.VIOLET_PRIMARY_ARGB,
                FaithfulIconStyleMath.VIOLET_DEEP_ARGB
            )
        } else {
            intArrayOf(
                FaithfulIconStyleMath.EMERALD_VIVID_ARGB,
                FaithfulIconStyleMath.EMERALD_PRIMARY_ARGB,
                FaithfulIconStyleMath.EMERALD_DEEP_ARGB
            )
        }
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = rimWidth
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                rimColors,
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, corner, corner, rimPaint)
    }
}
