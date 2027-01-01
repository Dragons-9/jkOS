package com.jkos.app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure JVM-testable formatting, depth-clock positioning, outer-silhouette rim masking,
 * and Binder-safe supersampled sizing math for [LiquidGlassClockRenderer].
 */
object LiquidGlassClockSpec {

    const val DEFAULT_DEPTH_CLOCK_ENABLED = true
    const val DEFAULT_DEPTH_CLOCK_Y = 0.21f
    const val MIN_DEPTH_CLOCK_Y = 0.13f
    const val MAX_DEPTH_CLOCK_Y = 0.28f

    const val MAX_WIDGET_PIXELS = 210_000

    /**
     * Enforces offscreen `saveLayer` + `PorterDuff.Mode.DST_OUT` interior punch-out so
     * variable-font overlapping contours (e.g. inside digit '6', '8', '9', '0') never produce internal rim lines.
     */
    const val USE_OUTER_SILHOUETTE_RIM_MASK = true

    /** Depth Clock hero renders the French date cleanly above HH:mm inside the cached bitmap. */
    const val DEPTH_HERO_SHOWS_DATE_ABOVE = true

    /** Delicate secondary date size ratio relative to HH:mm textSize (~20% smaller than v2.1.0). */
    const val DEPTH_HERO_DATE_SIZE_RATIO = 0.168f

    const val RIM_BOTTOM_EMERALD_ARGB: Int = 0xAA20E880.toInt()
    const val RIM_BOTTOM_VIOLET_ARGB: Int = 0xB4E040FB.toInt()

    private val FRENCH_DAYS = arrayOf("", "Dim", "Lun", "Mar", "Mer", "Jeu", "Ven", "Sam")
    private val FRENCH_MONTHS = arrayOf(
        "Jan", "Fév", "Mar", "Avr", "Mai", "Juin",
        "Juil", "Août", "Sep", "Oct", "Nov", "Déc"
    )

    fun clampDepthClockY(y: Float): Float {
        if (y.isNaN()) return DEFAULT_DEPTH_CLOCK_Y
        return y.coerceIn(MIN_DEPTH_CLOCK_Y, MAX_DEPTH_CLOCK_Y)
    }

    fun depthClockYToPercent(y: Float): Int =
        (clampDepthClockY(y) * 100f).roundToInt()

    fun depthClockPercentToY(percent: Int): Float =
        clampDepthClockY(percent / 100f)

    fun formatTimeHHmm(hour24: Int, minute: Int): String {
        val h = hour24.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun formatShortFrenchDate(dayOfWeek: Int, dayOfMonth: Int, monthZeroBased: Int): String {
        val dayLabel = FRENCH_DAYS.getOrElse(dayOfWeek) { "Lun" }
        val monthLabel = FRENCH_MONTHS.getOrElse(monthZeroBased) { "Jan" }
        val safeDom = dayOfMonth.coerceIn(1, 31)
        return "$dayLabel $safeDom $monthLabel"
    }

    fun computeOuterRimVisibleWidthPx(textSizePx: Float, supersample: Float): Float =
        (1.5f * supersample * (textSizePx / 160f).coerceIn(0.8f, 2.2f)).coerceAtLeast(1.4f)

    fun computeMaskedStrokeWidthPx(textSizePx: Float, supersample: Float): Float =
        computeOuterRimVisibleWidthPx(textSizePx, supersample) * 2.0f

    fun rimAccentBottomArgb(isVioletTheme: Boolean): Int =
        if (isVioletTheme) RIM_BOTTOM_VIOLET_ARGB else RIM_BOTTOM_EMERALD_ARGB

    fun computeBinderSafeWidgetSize(
        widthDp: Int,
        heightDp: Int,
        density: Float = 3.0f,
        maxPixels: Int = MAX_WIDGET_PIXELS
    ): Pair<Int, Int> {
        val safeW = widthDp.coerceIn(80, 640).toFloat()
        val safeH = heightDp.coerceIn(48, 480).toFloat()
        val safeDensity = density.coerceIn(1.5f, 3.5f)
        val safeCap = maxPixels.coerceAtLeast(16_384).toFloat()

        var pxW = safeW * safeDensity
        var pxH = safeH * safeDensity
        val pixels = pxW * pxH
        if (pixels > safeCap) {
            val factor = sqrt(safeCap / pixels)
            pxW *= factor
            pxH *= factor
        }
        return pxW.roundToInt().coerceAtLeast(120) to pxH.roundToInt().coerceAtLeast(64)
    }
}

/**
 * High-resolution 2x supersampled multi-theme Liquid Glass clock renderer shared by:
 * 1. [ClockWidgetProvider] (4x2 & 2x2 resizable widgets — emerald rim on `doom_emerald`, violet/magenta on `phantom_violet`)
 * 2. [com.jkos.app.wallpaper.DoomLiveWallpaperService] (real Lock-Screen Depth Clock behind Doom's hood,
 *    with crisp French date `EEE d MMM` rendered cleanly ABOVE the giant `HH:mm` numerals).
 */
object LiquidGlassClockRenderer {

    private val displayTypeface: Typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    private val dateTypeface: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    fun currentTimeAndDate(): Pair<String, String> {
        val cal = Calendar.getInstance()
        val time = LiquidGlassClockSpec.formatTimeHHmm(
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
        val date = LiquidGlassClockSpec.formatShortFrenchDate(
            dayOfWeek = cal.get(Calendar.DAY_OF_WEEK),
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
            monthZeroBased = cal.get(Calendar.MONTH)
        )
        return time to date
    }

    fun renderSculptedClockBitmap(
        timeText: String,
        dateText: String?,
        outWidth: Int,
        outHeight: Int,
        isDepthHero: Boolean = false,
        isVioletTheme: Boolean = false
    ): Bitmap {
        val safeW = outWidth.coerceIn(120, 1400)
        val safeH = outHeight.coerceIn(64, 720)
        val supersample = if (isDepthHero) 1.5f else 2.0f
        val rw = (safeW * supersample).roundToInt().coerceAtMost(1800)
        val rh = (safeH * supersample).roundToInt().coerceAtMost(1020)

        val hiRes = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(hiRes)
        val hasDate = !dateText.isNullOrBlank()
        val dateAbove = isDepthHero && hasDate

        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = displayTypeface
            textAlign = Paint.Align.CENTER
            textScaleX = if (isDepthHero) 0.84f else 0.88f
            letterSpacing = if (isDepthHero) 0.03f else 0.02f
        }

        val maxTimeW = rw * (if (isDepthHero) 0.88f else 0.86f)
        val maxTimeH = rh * when {
            dateAbove -> 0.68f
            hasDate -> 0.62f
            else -> 0.82f
        }
        var textSize = maxTimeH * 1.18f
        val bounds = Rect()
        timePaint.textSize = textSize
        timePaint.getTextBounds(timeText, 0, timeText.length, bounds)

        val measuredW = max(bounds.width().toFloat(), timePaint.measureText(timeText))
        val measuredH = bounds.height().toFloat().coerceAtLeast(1f)
        val scaleFit = min(maxTimeW / measuredW.coerceAtLeast(1f), maxTimeH / measuredH)
        textSize = (textSize * scaleFit).coerceAtLeast(18f)
        timePaint.textSize = textSize
        timePaint.getTextBounds(timeText, 0, timeText.length, bounds)

        val cx = rw * 0.5f
        val blockCenterY = when {
            dateAbove -> rh * 0.60f
            hasDate -> rh * 0.41f
            else -> rh * 0.52f
        }
        val baselineY = blockCenterY - (bounds.top + bounds.bottom) * 0.5f
        val glyphTop = baselineY + bounds.top
        val glyphBottom = baselineY + bounds.bottom

        // 1. Soft atmospheric depth shadow for HH:mm
        val shadowPaint = Paint(timePaint).apply {
            style = Paint.Style.FILL
            color = if (isVioletTheme) {
                Color.argb(if (isDepthHero) 86 else 108, 12, 4, 18)
            } else {
                Color.argb(if (isDepthHero) 86 else 108, 2, 10, 6)
            }
            setShadowLayer(
                textSize * 0.11f,
                0f,
                textSize * 0.035f,
                if (isVioletTheme) {
                    Color.argb(if (isDepthHero) 128 else 148, 10, 2, 16)
                } else {
                    Color.argb(if (isDepthHero) 128 else 148, 0, 8, 4)
                }
            )
        }
        canvas.drawText(timeText, cx, baselineY, shadowPaint)

        // 2. Outer-silhouette-only optical refraction rim (saveLayer + DST_OUT interior punch-out
        //    so variable-font overlapping contours inside '6', '8', '9', '0' are 100% eliminated!)
        val maskedStrokeW = LiquidGlassClockSpec.computeMaskedStrokeWidthPx(textSize, supersample)
        val rimColors = if (isVioletTheme) {
            intArrayOf(
                Color.argb(235, 255, 255, 255),
                Color.argb(145, 226, 194, 255),
                LiquidGlassClockSpec.RIM_BOTTOM_VIOLET_ARGB
            )
        } else {
            intArrayOf(
                Color.argb(235, 255, 255, 255),
                Color.argb(128, 186, 240, 214),
                LiquidGlassClockSpec.RIM_BOTTOM_EMERALD_ARGB
            )
        }
        val rimPaint = Paint(timePaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = maskedStrokeW
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                cx - measuredW * 0.5f, glyphTop,
                cx + measuredW * 0.5f, glyphBottom,
                rimColors,
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val punchPaint = Paint(timePaint).apply {
            style = Paint.Style.FILL
            color = Color.BLACK
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }

        val rimLayer = canvas.saveLayer(0f, 0f, rw.toFloat(), rh.toFloat(), null)
        canvas.drawText(timeText, cx, baselineY, rimPaint)
        canvas.drawText(timeText, cx, baselineY, punchPaint)
        canvas.restoreToCount(rimLayer)

        // 3. Multi-stop translucent frosted Liquid Glass body fill cleanly inside the outer rim
        val fillColors = if (isVioletTheme) {
            intArrayOf(
                Color.argb(if (isDepthHero) 216 else 232, 248, 240, 255),
                Color.argb(if (isDepthHero) 142 else 166, 224, 196, 250),
                Color.argb(if (isDepthHero) 108 else 132, 190, 146, 236),
                Color.argb(if (isDepthHero) 172 else 192, 224, 186, 252)
            )
        } else {
            intArrayOf(
                Color.argb(if (isDepthHero) 216 else 232, 238, 252, 245),
                Color.argb(if (isDepthHero) 142 else 166, 198, 236, 218),
                Color.argb(if (isDepthHero) 108 else 132, 152, 216, 186),
                Color.argb(if (isDepthHero) 172 else 192, 196, 242, 218)
            )
        }
        val fillPaint = Paint(timePaint).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f, glyphTop,
                0f, glyphBottom,
                fillColors,
                floatArrayOf(0f, 0.38f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawText(timeText, cx, baselineY, fillPaint)

        // 4. Diagonal liquid specular sheen across upper glass face
        val sheenPaint = Paint(timePaint).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                cx - measuredW * 0.45f, glyphTop,
                cx + measuredW * 0.35f, glyphBottom,
                intArrayOf(
                    Color.argb(if (isDepthHero) 98 else 115, 255, 255, 255),
                    Color.argb(0, 255, 255, 255),
                    if (isVioletTheme) {
                        Color.argb(if (isDepthHero) 40 else 48, 224, 64, 251)
                    } else {
                        Color.argb(if (isDepthHero) 36 else 44, 16, 224, 104)
                    }
                ),
                floatArrayOf(0f, 0.46f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawText(timeText, cx, baselineY, sheenPaint)

        // 5. Crisp Liquid Glass Date (ABOVE HH:mm for Depth Clock hero, underneath for home-screen widgets)
        if (hasDate && dateText != null) {
            if (dateAbove) {
                val dateSize = (textSize * LiquidGlassClockSpec.DEPTH_HERO_DATE_SIZE_RATIO)
                    .coerceIn(18f * supersample * 0.5f, rh * 0.115f)
                val dateBaselineY = (glyphTop - dateSize * 0.42f).coerceAtLeast(dateSize * 1.15f)
                val dateBasePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                    typeface = dateTypeface
                    textAlign = Paint.Align.CENTER
                    this.textSize = dateSize
                    letterSpacing = 0.09f
                }

                // Soft depth shadow
                val dateShadowPaint = Paint(dateBasePaint).apply {
                    style = Paint.Style.FILL
                    color = Color.argb(120, 2, 10, 6)
                    setShadowLayer(dateSize * 0.28f, 0f, dateSize * 0.08f, Color.argb(165, 0, 8, 4))
                }
                canvas.drawText(dateText, cx, dateBaselineY, dateShadowPaint)

                // Subtle outer frosted rim (DST_OUT punch-out for crispness)
                val dateRimPaint = Paint(dateBasePaint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (1.6f * supersample).coerceAtLeast(1.6f)
                    strokeJoin = Paint.Join.ROUND
                    color = Color.argb(170, 214, 255, 232)
                }
                val datePunchPaint = Paint(dateBasePaint).apply {
                    style = Paint.Style.FILL
                    color = Color.BLACK
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
                }
                val dateLayer = canvas.saveLayer(0f, 0f, rw.toFloat(), rh.toFloat(), null)
                canvas.drawText(dateText, cx, dateBaselineY, dateRimPaint)
                canvas.drawText(dateText, cx, dateBaselineY, datePunchPaint)
                canvas.restoreToCount(dateLayer)

                // Translucent frosted icy-emerald glass fill
                val dateFillPaint = Paint(dateBasePaint).apply {
                    style = Paint.Style.FILL
                    shader = LinearGradient(
                        0f, dateBaselineY - dateSize,
                        0f, dateBaselineY + dateSize * 0.2f,
                        intArrayOf(
                            Color.argb(232, 240, 255, 247),
                            Color.argb(185, 190, 242, 214)
                        ),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawText(dateText, cx, dateBaselineY, dateFillPaint)
            } else {
                val dateSize = (textSize * 0.215f).coerceIn(18f * supersample * 0.5f, rh * 0.17f)
                val datePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                    typeface = dateTypeface
                    textAlign = Paint.Align.CENTER
                    this.textSize = dateSize
                    letterSpacing = 0.08f
                    color = if (isVioletTheme) {
                        Color.argb(224, 240, 226, 255)
                    } else {
                        Color.argb(218, 224, 244, 234)
                    }
                    setShadowLayer(
                        dateSize * 0.24f,
                        0f,
                        dateSize * 0.08f,
                        if (isVioletTheme) Color.argb(135, 10, 2, 16) else Color.argb(135, 0, 8, 4)
                    )
                }
                val dateY = (glyphBottom + dateSize * 1.45f).coerceAtMost(rh - dateSize * 0.35f)
                canvas.drawText(dateText, cx, dateY, datePaint)
            }
        }

        if (rw == safeW && rh == safeH) return hiRes

        val downsampled = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val outCanvas = Canvas(downsampled)
        val filterPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        outCanvas.drawBitmap(
            hiRes,
            null,
            RectF(0f, 0f, safeW.toFloat(), safeH.toFloat()),
            filterPaint
        )
        hiRes.recycle()
        return downsampled
    }
}
