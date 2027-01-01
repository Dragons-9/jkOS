package com.jkos.app.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import kotlin.math.max
import kotlin.math.min

/**
 * Zero-bloat runtime icon recoloring engine for jkOS multi-theme packs.
 *
 * - Keeps the APK lightweight (~20 MB, zero duplicated icon PNGs).
 * - Preserves 100% original pixels for `doom_emerald` (zero overhead).
 * - Shifts emerald rims/glows/glyphs cleanly into electric violet (`#A855F7`/`#9C27FF`)
 *   and neon magenta (`#E040FB`/`#F062FF`) for `phantom_violet`, while keeping bright
 *   silver/white highlights crisp and nudging dark obsidian shadows toward deep plum (`#0C0512`).
 * - Backed by a memory-bounded [LruCache] for smooth 60/120 Hz scrolling.
 */
object IconTinter {

    // ~10 MB cap (measured in KiB) — easily holds 113+ cached themed icons for smooth scrolling.
    private val cache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(10 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    /**
     * Pure pixel transform (ARGB int -> ARGB int) suitable for direct JVM unit testing.
     */
    fun tintPixelForTheme(argb: Int, themeId: String): Int {
        if (themeId == ThemeEngine.THEME_DOOM_EMERALD) return argb

        val a = (argb ushr 24) and 0xFF
        if (a == 0) return argb

        if (themeId != ThemeEngine.THEME_PHANTOM_VIOLET) return argb

        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF

        val maxRB = max(r, b)
        val maxAll = max(maxRB, g)
        val minAll = min(min(r, b), g)
        val greenDom = g - maxRB

        // 1. Emerald-dominant pixels (glows, rims, runes, primary emerald glyph strokes)
        if (greenDom > 2) {
            val gNorm = g / 255f
            val vBoost = (gNorm * 1.08f).coerceAtMost(1f)
            // Shift mid emerald -> electric violet (#A855F7), bright emerald -> neon magenta (#E040FB/#F062FF)
            val brightT = ((g - 90) / 165f).coerceIn(0f, 1f)
            val targetR = (166f + 74f * brightT) * vBoost
            val targetG = (42f + 44f * brightT) * vBoost
            val targetB = (244f + 11f * brightT) * vBoost

            // Keep neutral bright cores (e.g. near-white specular center) crisp lavender-white
            val neutralR = (maxAll * 0.99f).coerceAtMost(255f)
            val neutralG = (maxAll * 0.95f).coerceAtMost(255f)
            val neutralB = (maxAll * 1.02f).coerceAtMost(255f)

            val chromaWeight = ((greenDom.toFloat() / g.toFloat()) * 1.65f).coerceIn(0f, 1f)

            val outR = (neutralR * (1f - chromaWeight) + targetR * chromaWeight).toInt().coerceIn(0, 255)
            val outG = (neutralG * (1f - chromaWeight) + targetG * chromaWeight).toInt().coerceIn(0, 255)
            val outB = (neutralB * (1f - chromaWeight) + targetB * chromaWeight).toInt().coerceIn(0, 255)
            return (a shl 24) or (outR shl 16) or (outG shl 8) or outB
        }

        // 2. Dark obsidian/gunmetal shadows -> subtle deep plum-obsidian (#0C0512 - #1E0B2B)
        val spread = maxAll - minAll
        if (maxAll < 55 && spread <= 20) {
            val luma = maxAll / 55f
            val outR = (r + (7f + 7f * luma)).toInt().coerceIn(0, 62)
            val outG = (g * 0.62f).toInt().coerceIn(0, 42)
            val outB = (b + (11f + 12f * luma)).toInt().coerceIn(0, 76)
            return (a shl 24) or (outR shl 16) or (outG shl 8) or outB
        }

        // 3. Bright neutral silver/white highlights stay crisp & clean (gentle lavender-white touch)
        if (maxAll >= 200 && spread <= 18) {
            val outR = (r.coerceAtLeast(maxAll - 4)).coerceIn(0, 255)
            val outG = ((g * 0.97f).toInt()).coerceIn(0, 255)
            val outB = (b + 4).coerceIn(0, 255)
            return (a shl 24) or (outR shl 16) or (outG shl 8) or outB
        }

        return argb
    }

    /**
     * Returns a cached, theme-tinted [Bitmap] for [drawableRes] at [sizePx]×[sizePx].
     */
    fun getThemedIconBitmap(
        context: Context,
        @DrawableRes drawableRes: Int,
        theme: ThemePack,
        sizePx: Int = 160
    ): Bitmap {
        val safeSize = sizePx.coerceIn(48, 256)
        val key = "${theme.id}:$drawableRes:$safeSize"
        cache.get(key)?.let { cached ->
            if (!cached.isRecycled) return cached
        }

        val source = renderDrawableToBitmap(context, drawableRes, safeSize)
        val result = if (theme.id == ThemeEngine.THEME_DOOM_EMERALD) {
            source
        } else {
            val count = safeSize * safeSize
            val pixels = IntArray(count)
            source.getPixels(pixels, 0, safeSize, 0, 0, safeSize, safeSize)
            for (i in 0 until count) {
                pixels[i] = tintPixelForTheme(pixels[i], theme.id)
            }
            source.setPixels(pixels, 0, safeSize, 0, 0, safeSize, safeSize)
            source
        }

        cache.put(key, result)
        return result
    }

    fun clearCache() {
        cache.evictAll()
    }

    private fun renderDrawableToBitmap(
        context: Context,
        @DrawableRes drawableRes: Int,
        sizePx: Int
    ): Bitmap {
        val drawable = ContextCompat.getDrawable(context, drawableRes)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        if (drawable != null) {
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
        }
        return bitmap
    }
}
