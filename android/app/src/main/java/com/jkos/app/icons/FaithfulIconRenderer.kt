package com.jkos.app.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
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
 * Pure JVM-testable pixel, opaque dark-glass plate, and theme-tinted logo styling math for
 * [FaithfulIconRenderer] (jkOS v2.1.0).
 *
 * Designed specifically for Xiaomi HyperOS (which forces an opaque solid white squircle backdrop
 * behind transparent pinned shortcut bitmaps):
 * - **Full-bleed opaque dark emerald-obsidian glass plate** (`#0B2116` → `#06130C` → `#040B07`,
 *   `alpha = 255`, `0%` transparent outer margin) — ZERO light-grey wash and ZERO white border!
 * - On `phantom_violet`: deep plum-obsidian glass (`#170924` → `#11061B` → `#0B0412`, `alpha = 255`).
 * - **Theme-colored official logo** (NOT washed-out grey/white!):
 *   - `doom_emerald`: luminous emerald-mint `#D8FFE8`/`#B8FFD4` highlights, vivid emerald
 *     `#10E068`/`#00C853` midtones, crisp `#071A10` dark carved internal detail.
 *   - `phantom_violet`: luminous lavender-white `#F8ECFF`, vivid electric violet `#C084FC`/`#E040FB`,
 *     crisp `#12051E` dark carved detail.
 * - Sleek compact inner logo scale (`~54%` of icon width) with generous dark glass breathing room,
 *   crisp bright emerald/violet rim, and subtle top diagonal glass sheen (`#32FFFFFF` → `#00FFFFFF`).
 */
object FaithfulIconStyleMath {

    /** Fully opaque dark glass plate so HyperOS's white shortcut backdrop never washes icons to grey. */
    const val FRAME_PLATE_ALPHA: Int = 255

    /** Full-bleed edge-to-edge plate (`0%` transparent outer margin) — zero white border on HyperOS. */
    const val ICON_INSET_FRACTION: Float = 0.0f

    /** Sleek compact logo scale inside the full-bleed dark glass plate (~54% of icon width). */
    const val LOGO_SCALE_FRACTION: Float = 0.54f

    /** Opaque deep emerald-obsidian glass gradient (`#0B2116` → `#06130C` → `#040B07`, alpha = 255). */
    const val FRAME_TOP_ARGB: Int = 0xFF0B2116.toInt()
    const val FRAME_MID_ARGB: Int = 0xFF06130C.toInt()
    const val FRAME_BOTTOM_ARGB: Int = 0xFF040B07.toInt()

    /** Opaque deep plum-obsidian glass gradient for `phantom_violet` (`#170924` → `#11061B` → `#0B0412`). */
    const val VIOLET_FRAME_TOP_ARGB: Int = 0xFF170924.toInt()
    const val VIOLET_FRAME_MID_ARGB: Int = 0xFF11061B.toInt()
    const val VIOLET_FRAME_BOTTOM_ARGB: Int = 0xFF0B0412.toInt()

    /** Subtle diagonal top glass specular sheen (`#32FFFFFF` → `#00FFFFFF`). */
    const val SPECULAR_TOP_ARGB: Int = 0x32FFFFFF
    const val SPECULAR_BOTTOM_ARGB: Int = 0x00FFFFFF

    const val EMERALD_VIVID_ARGB: Int = 0xFF10E068.toInt()
    const val EMERALD_PRIMARY_ARGB: Int = 0xFF00C853.toInt()
    const val EMERALD_DEEP_ARGB: Int = 0xFF087838.toInt()

    const val VIOLET_VIVID_ARGB: Int = 0xFFE040FB.toInt()
    const val VIOLET_PRIMARY_ARGB: Int = 0xFFA855F7.toInt()
    const val VIOLET_DEEP_ARGB: Int = 0xFF6B21A8.toInt()

    // Doom Emerald logo palette: luminous emerald-mint highlights -> vivid emerald midtones -> deep obsidian etch
    const val DOOM_LOGO_HIGHLIGHT_ARGB: Int = 0xFFD8FFE8.toInt()
    const val DOOM_LOGO_MINT_ARGB: Int = 0xFFB8FFD4.toInt()
    const val DOOM_LOGO_VIVID_ARGB: Int = 0xFF10E068.toInt()
    const val DOOM_LOGO_MID_ARGB: Int = 0xFF00C853.toInt()
    const val DOOM_LOGO_ETCH_ARGB: Int = 0xFF071A10.toInt()

    // Phantom Violet logo palette: luminous lavender-white -> vivid electric violet/magenta -> deep plum etch
    const val VIOLET_LOGO_HIGHLIGHT_ARGB: Int = 0xFFF8ECFF.toInt()
    const val VIOLET_LOGO_LAVENDER_ARGB: Int = 0xFFE6C8FF.toInt()
    const val VIOLET_LOGO_VIVID_ARGB: Int = 0xFFE040FB.toInt()
    const val VIOLET_LOGO_MID_ARGB: Int = 0xFFC084FC.toInt()
    const val VIOLET_LOGO_ETCH_ARGB: Int = 0xFF12051E.toInt()

    data class StyledLogoResult(
        val pixels: IntArray,
        val isFullArtwork: Boolean,
        val visiblePixelCount: Int
    )

    fun computeOuterInsetPx(sizePx: Int): Float = sizePx.coerceAtLeast(1) * ICON_INSET_FRACTION

    fun computeVisibleCardSizePx(sizePx: Int): Float =
        (sizePx.coerceAtLeast(1) - 2f * computeOuterInsetPx(sizePx)).coerceAtLeast(1f)

    fun computeRimInsetPx(sizePx: Int): Float = sizePx.coerceAtLeast(1) * 0.042f

    fun computeCornerRadiusPx(sizePx: Int): Float = computeVisibleCardSizePx(sizePx) * 0.23f

    fun computeRimStrokeWidthPx(sizePx: Int): Float =
        (computeVisibleCardSizePx(sizePx) * 0.022f).coerceAtLeast(2.0f)

    fun computeLogoInsetPx(sizePx: Int, isFullArtwork: Boolean): Float {
        val frac = if (isFullArtwork) 0.19f else (1f - LOGO_SCALE_FRACTION) * 0.5f // 0.23f -> 54% logo box
        return sizePx.coerceAtLeast(1) * frac
    }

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

    /**
     * Restyles an extracted official app logo into crisp theme-matched metallic colors:
     * - `doom_emerald`: luminous emerald-mint (`#B8FFD4`/`#D8FFE8`) highlights, vivid emerald
     *   (`#10E068`/`#00C853`) midtones, deep `#071A10` carved detail.
     * - `phantom_violet`: luminous lavender-white (`#F8ECFF`), vivid electric violet/magenta
     *   (`#C084FC`/`#E040FB`), deep `#12051E` carved detail.
     */
    fun styleLogoPixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        isVioletTheme: Boolean = false
    ): StyledLogoResult {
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

        val highlightTop = if (isVioletTheme) VIOLET_LOGO_HIGHLIGHT_ARGB else DOOM_LOGO_HIGHLIGHT_ARGB
        val mintTop = if (isVioletTheme) VIOLET_LOGO_LAVENDER_ARGB else DOOM_LOGO_MINT_ARGB
        val vividColor = if (isVioletTheme) VIOLET_LOGO_VIVID_ARGB else DOOM_LOGO_VIVID_ARGB
        val midColor = if (isVioletTheme) VIOLET_LOGO_MID_ARGB else DOOM_LOGO_MID_ARGB
        val etchColor = if (isVioletTheme) VIOLET_LOGO_ETCH_ARGB else DOOM_LOGO_ETCH_ARGB

        val lumSpread = (maxLum - minLum).coerceAtLeast(0f)
        val isMonochromeOrDarkGlyph = !isFullArtwork && (lumSpread < 0.14f || maxLum < 0.28f)
        val out = IntArray(total)
        val invH = 1f / (height - 1).coerceAtLeast(1).toFloat()

        for (y in 0 until height) {
            val yNorm = y * invH
            val monoRowColor = lerpArgb(mintTop, vividColor, yNorm)
            val topHighlightRow = lerpArgb(highlightTop, mintTop, yNorm * 0.55f)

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

                val rgb = when {
                    isMonochromeOrDarkGlyph -> monoRowColor
                    isFullArtwork -> {
                        val contrasted = smoothstep(0.08f, 0.92f, normLum).pow(0.85f)
                        if (contrasted <= 0.55f) {
                            lerpArgb(etchColor, midColor, contrasted / 0.55f)
                        } else {
                            lerpArgb(midColor, topHighlightRow, (contrasted - 0.55f) / 0.45f)
                        }
                    }
                    lum < 0.14f && maxLum > 0.35f -> {
                        val carve = (lum / 0.14f).coerceIn(0f, 1f)
                        lerpArgb(etchColor, midColor, carve * 0.18f)
                    }
                    else -> {
                        val brightT = normLum.pow(0.75f)
                        if (brightT <= 0.45f) {
                            lerpArgb(midColor, vividColor, brightT / 0.45f)
                        } else {
                            lerpArgb(vividColor, topHighlightRow, (brightT - 0.45f) / 0.55f)
                        }
                    }
                }

                out[i] = (a shl 24) or (rgb and 0x00FFFFFF)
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
                    gOut = (g * 1.08f).roundToInt().coerceIn(0, 255)
                    bOut = b
                } else {
                    // Gently tint silver classic glyphs toward luminous emerald-mint so they pop on dark glass
                    rOut = (r * 0.92f + 12f).roundToInt().coerceIn(0, 255)
                    gOut = (g * 1.08f + 18f).roundToInt().coerceIn(0, 255)
                    bOut = (b * 0.96f + 14f).roundToInt().coerceIn(0, 255)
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
 * Real-time theme-aware dark-glass icon renderer for jkOS v2.1.0.
 *
 * Uses a full-bleed opaque deep emerald-obsidian glass plate (`#0B2116` → `#06130C` → `#040B07`,
 * `alpha = 255`, or `#170924` → `#0B0412` on `phantom_violet`) so HyperOS's forced white shortcut
 * backdrop NEVER turns pinned icons grey or adds a white border.
 */
object FaithfulIconRenderer {

    private const val MAX_CACHE_BYTES = 10 * 1024 * 1024 // 10 MiB

    private val bitmapCache = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            value.allocationByteCount.coerceAtLeast(1)
    }

    private fun themeTag(isVioletTheme: Boolean): String = if (isVioletTheme) "violet" else "emerald"

    fun cacheKey(packageName: String, sizePx: Int, isVioletTheme: Boolean = false): String =
        "faithful_v3:${themeTag(isVioletTheme)}:$packageName@$sizePx"

    fun classicCacheKey(@DrawableRes drawableRes: Int, sizePx: Int, isVioletTheme: Boolean = false): String =
        "classic_v3:${themeTag(isVioletTheme)}:$drawableRes@$sizePx"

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
                val out = composeDarkGlassBadge(
                    logoBitmap = glyphBmp,
                    sizePx = safeSize,
                    isFullArtwork = false,
                    isVioletTheme = isVioletTheme,
                    overrideLogoPadFraction = 0.14f
                )
                glyphBmp.recycle()
                bitmapCache.put(classicCacheKey(drawableRes, safeSize, isVioletTheme), out)
                return out
            }
        }

        val out = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        drawFullBleedDarkGlassBase(canvas, safeSize, isVioletTheme)
        drawThemedRim(canvas, safeSize, isVioletTheme)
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
        val extractSize = (sizePx * 0.68f).roundToInt().coerceIn(48, 384)
        val extracted = extractForegroundBitmap(drawable, extractSize) ?: return null

        val pixels = IntArray(extractSize * extractSize)
        extracted.getPixels(pixels, 0, extractSize, 0, 0, extractSize, extractSize)
        extracted.recycle()

        val styledResult = FaithfulIconStyleMath.styleLogoPixels(
            pixels = pixels,
            width = extractSize,
            height = extractSize,
            isVioletTheme = isVioletTheme
        )
        if (styledResult.visiblePixelCount == 0) return null

        val logoBitmap = Bitmap.createBitmap(extractSize, extractSize, Bitmap.Config.ARGB_8888).apply {
            setHasAlpha(true)
            setPixels(styledResult.pixels, 0, extractSize, 0, 0, extractSize, extractSize)
        }

        val output = composeDarkGlassBadge(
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

    private fun drawFullBleedDarkGlassBase(canvas: Canvas, sizePx: Int, isVioletTheme: Boolean) {
        val s = sizePx.toFloat()

        // 1. Full-bleed opaque dark emerald-obsidian (or plum-obsidian) glass gradient (alpha = 255)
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
                0f, 0f, s * 0.25f, s,
                bgColors,
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, s, s, bgPaint)

        // 2. Subtle inner radial ambient glow behind the centered logo
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                s * 0.50f, s * 0.42f, s * 0.56f,
                intArrayOf(
                    if (isVioletTheme) Color.argb(42, 168, 85, 247) else Color.argb(38, 16, 224, 104),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, s, s, glowPaint)

        // 3. Subtle diagonal top glass specular sheen (#32FFFFFF → #00FFFFFF)
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, s * 0.65f, s * 0.52f,
                intArrayOf(
                    FaithfulIconStyleMath.SPECULAR_TOP_ARGB,
                    FaithfulIconStyleMath.SPECULAR_BOTTOM_ARGB
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, s, s * 0.55f, sheenPaint)
    }

    private fun composeDarkGlassBadge(
        logoBitmap: Bitmap,
        sizePx: Int,
        isFullArtwork: Boolean,
        isVioletTheme: Boolean,
        overrideLogoPadFraction: Float? = null
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val s = sizePx.toFloat()

        // 1. Full-bleed opaque dark emerald-obsidian (or plum) glass base — zero transparent edges
        drawFullBleedDarkGlassBase(canvas, sizePx, isVioletTheme)

        // 2. Sleek compact theme-colored official logo (~54% scale) centered with dark glass breathing room
        val logoPad = if (overrideLogoPadFraction != null) {
            s * overrideLogoPadFraction
        } else {
            FaithfulIconStyleMath.computeLogoInsetPx(sizePx, isFullArtwork)
        }
        val destRect = RectF(logoPad, logoPad, s - logoPad, s - logoPad)
        val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = 255
        }
        canvas.save()
        if (isFullArtwork) {
            val corner = FaithfulIconStyleMath.computeCornerRadiusPx(sizePx) * 0.65f
            val innerClip = Path().apply {
                addRoundRect(destRect, corner, corner, Path.Direction.CW)
            }
            canvas.clipPath(innerClip)
        }
        canvas.drawBitmap(logoBitmap, null, destRect, logoPaint)
        canvas.restore()

        // 3. Crisp bright emerald (or electric violet/magenta) glass rim
        drawThemedRim(canvas, sizePx, isVioletTheme)

        return out
    }

    private fun drawThemedRim(
        canvas: Canvas,
        sizePx: Int,
        isVioletTheme: Boolean
    ) {
        val s = sizePx.toFloat()
        val inset = FaithfulIconStyleMath.computeRimInsetPx(sizePx)
        val rimWidth = FaithfulIconStyleMath.computeRimStrokeWidthPx(sizePx)
        val rect = RectF(inset, inset, s - inset, s - inset)
        val corner = FaithfulIconStyleMath.computeCornerRadiusPx(sizePx)

        val rimGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = rimWidth * 2.0f
            color = if (isVioletTheme) {
                Color.argb(72, 168, 85, 247)
            } else {
                Color.argb(68, 0, 200, 83)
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
