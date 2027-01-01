package com.jkos.app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure JVM-testable geometry, fill-angle, theme-aware color, and Binder-safe sizing math for
 * [BatteryRuneRenderer] — a minimalist glowing diamond-rune crest that physically fills from
 * `0%` → `100%` inside a translucent Liquid Glass pill (zero RP wording).
 */
object BatteryRuneMath {

    const val ACCENT_NORMAL_ARGB: Int = 0xFF00E676.toInt()
    const val ACCENT_CHARGING_ARGB: Int = 0xFF18F280.toInt()
    const val ACCENT_HIGHLIGHT_ARGB: Int = 0xFFA5FFD6.toInt()
    const val ACCENT_LOW_ARGB: Int = 0xFFFF8A50.toInt()

    const val VIOLET_NORMAL_ARGB: Int = 0xFFA855F7.toInt()
    const val VIOLET_CHARGING_ARGB: Int = 0xFFE040FB.toInt()
    const val VIOLET_HIGHLIGHT_ARGB: Int = 0xFFF3D1FF.toInt()

    const val MAX_WIDGET_PIXELS = 200_000

    fun clampPercent(percent: Int): Int = percent.coerceIn(0, 100)

    fun normalizedFill(percent: Int): Float = clampPercent(percent) / 100f

    fun sweepAngleDeg(percent: Int): Float = normalizedFill(percent) * 360f

    fun isLowBattery(percent: Int, isCharging: Boolean): Boolean =
        !isCharging && clampPercent(percent) <= 20

    /**
     * In compact `1×1` mode (`widthDp <= 115 && heightDp <= 115`), hides the percentage number
     * and shows ONLY the centered glowing rune sigil. Keeps `%` visible in `2×1`, `2×2`, etc.
     */
    fun shouldShowPercent(widthDp: Int, heightDp: Int): Boolean =
        !(widthDp <= 115 && heightDp <= 115)

    fun computeAccentColorArgb(
        percent: Int,
        isCharging: Boolean,
        isVioletTheme: Boolean = false
    ): Int = when {
        isCharging -> if (isVioletTheme) VIOLET_CHARGING_ARGB else ACCENT_CHARGING_ARGB
        isLowBattery(percent, isCharging) -> ACCENT_LOW_ARGB
        else -> if (isVioletTheme) VIOLET_NORMAL_ARGB else ACCENT_NORMAL_ARGB
    }

    fun computeRuneWidgetSize(
        widthDp: Int,
        heightDp: Int,
        density: Float = 3.0f,
        maxPixels: Int = MAX_WIDGET_PIXELS
    ): Pair<Int, Int> {
        val safeW = widthDp.coerceIn(48, 480).toFloat()
        val safeH = heightDp.coerceIn(48, 360).toFloat()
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
        return pxW.roundToInt().coerceAtLeast(140) to pxH.roundToInt().coerceAtLeast(72)
    }
}

/**
 * 2x supersampled high-res theme-aware renderer for the Glowing Rune Battery Widget
 * (`1×1` rune-only / `2×1` / `2×2` / resizable).
 * Emerald palette on `doom_emerald`, electric violet / neon magenta on `phantom_violet`.
 */
object BatteryRuneRenderer {

    private val percentTypeface: Typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
    private val statusTypeface: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    fun renderBatteryRuneBitmap(
        percent: Int,
        isCharging: Boolean,
        chargingLabel: String?,
        outWidth: Int,
        outHeight: Int,
        showPercent: Boolean = true,
        isVioletTheme: Boolean = false
    ): Bitmap {
        val safePercent = BatteryRuneMath.clampPercent(percent)
        val fill = BatteryRuneMath.normalizedFill(safePercent)
        val sweepDeg = BatteryRuneMath.sweepAngleDeg(safePercent)
        val accent = BatteryRuneMath.computeAccentColorArgb(safePercent, isCharging, isVioletTheme)
        val accentBright = when {
            BatteryRuneMath.isLowBattery(safePercent, isCharging) -> 0xFFFFD1B3.toInt()
            isVioletTheme -> BatteryRuneMath.VIOLET_HIGHLIGHT_ARGB
            else -> BatteryRuneMath.ACCENT_HIGHLIGHT_ARGB
        }

        val safeW = outWidth.coerceIn(120, 1000)
        val safeH = outHeight.coerceIn(72, 720)
        val supersample = 2.0f
        val rw = (safeW * supersample).roundToInt().coerceAtMost(1400)
        val rh = (safeH * supersample).roundToInt().coerceAtMost(1000)

        val hiRes = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(hiRes)
        val w = rw.toFloat()
        val h = rh.toFloat()

        // 1. Sleek translucent Liquid Glass pill/tile background
        val inset = 2.5f * supersample
        val pillRect = RectF(inset, inset, w - inset, h - inset)
        val corner = min(w, h) * 0.28f
        drawLiquidGlassPill(canvas, pillRect, corner, supersample, accent, isCharging, isVioletTheme)

        val isHorizontal = showPercent && (w >= h * 1.35f)
        val runeCx: Float
        val runeCy: Float
        val runeRadius: Float

        if (!showPercent) {
            runeRadius = min(w, h) * 0.34f
            runeCx = w * 0.50f
            runeCy = h * 0.50f
        } else if (isHorizontal) {
            runeRadius = min(h * 0.34f, w * 0.19f)
            runeCx = pillRect.left + runeRadius + h * 0.18f
            runeCy = h * 0.50f
        } else {
            runeRadius = min(w, h) * 0.27f
            runeCx = w * 0.50f
            runeCy = h * 0.38f
        }

        // 2. Draw glowing double-ring diamond-rune sigil
        drawGlowingRuneSigil(
            canvas = canvas,
            cx = runeCx,
            cy = runeCy,
            radius = runeRadius,
            fill = fill,
            sweepDeg = sweepDeg,
            accent = accent,
            accentBright = accentBright,
            isCharging = isCharging,
            supersample = supersample,
            isVioletTheme = isVioletTheme
        )

        // 3. Draw crisp minimalist % ONLY when showPercent == true (hidden cleanly in 1x1 mode)
        if (showPercent) {
            val pctText = "$safePercent%"
            val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                typeface = percentTypeface
                color = if (isVioletTheme) Color.argb(245, 248, 240, 255) else Color.argb(245, 245, 255, 249)
            }

            val showChargingSub = isCharging && !chargingLabel.isNullOrBlank()
            if (isHorizontal) {
                val textAreaLeft = runeCx + runeRadius + h * 0.13f
                val textAreaRight = pillRect.right - h * 0.14f
                val textCenterX = (textAreaLeft + textAreaRight) * 0.5f
                val maxTextW = (textAreaRight - textAreaLeft).coerceAtLeast(32f)

                pctPaint.textAlign = Paint.Align.CENTER
                pctPaint.textSize = (h * (if (showChargingSub) 0.34f else 0.42f)).coerceAtMost(maxTextW * 0.52f)
                val pctY = if (showChargingSub) {
                    h * 0.48f - (pctPaint.ascent() + pctPaint.descent()) * 0.5f - h * 0.05f
                } else {
                    h * 0.50f - (pctPaint.ascent() + pctPaint.descent()) * 0.5f
                }
                canvas.drawText(pctText, textCenterX, pctY, pctPaint)

                if (showChargingSub && chargingLabel != null) {
                    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                        typeface = statusTypeface
                        textAlign = Paint.Align.CENTER
                        textSize = (pctPaint.textSize * 0.36f).coerceAtLeast(10f * supersample)
                        color = accent
                        letterSpacing = 0.04f
                    }
                    val subY = pctY + subPaint.textSize * 1.45f
                    canvas.drawText(chargingLabel, textCenterX, subY, subPaint)
                }
            } else {
                pctPaint.textAlign = Paint.Align.CENTER
                pctPaint.textSize = min(w * 0.24f, h * 0.19f)
                val pctY = if (showChargingSub) h * 0.77f else h * 0.81f
                canvas.drawText(pctText, w * 0.5f, pctY, pctPaint)

                if (showChargingSub && chargingLabel != null) {
                    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                        typeface = statusTypeface
                        textAlign = Paint.Align.CENTER
                        textSize = (pctPaint.textSize * 0.38f).coerceAtLeast(10f * supersample)
                        color = accent
                        letterSpacing = 0.04f
                    }
                    canvas.drawText(chargingLabel, w * 0.5f, (pctY + subPaint.textSize * 1.38f).coerceAtMost(h - 10f * supersample), subPaint)
                }
            }
        }

        val out = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val outCanvas = Canvas(out)
        val filterPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        outCanvas.drawBitmap(hiRes, null, RectF(0f, 0f, safeW.toFloat(), safeH.toFloat()), filterPaint)
        hiRes.recycle()
        return out
    }

    private fun drawLiquidGlassPill(
        canvas: Canvas,
        rect: RectF,
        corner: Float,
        supersample: Float,
        accent: Int,
        isCharging: Boolean,
        isVioletTheme: Boolean
    ) {
        val bgColors = if (isVioletTheme) {
            intArrayOf(
                Color.argb(46, 18, 6, 28),
                Color.argb(52, 24, 9, 36),
                Color.argb(58, 30, 11, 43)
            )
        } else {
            intArrayOf(
                Color.argb(42, 8, 16, 12),
                Color.argb(48, 9, 19, 14),
                Color.argb(54, 11, 22, 16)
            )
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                bgColors,
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, corner, corner, bgPaint)

        val topWash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, rect.top, 0f, rect.top + rect.height() * 0.35f,
                intArrayOf(Color.argb(24, 255, 255, 255), Color.argb(0, 255, 255, 255)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, corner, corner, topWash)

        val rimMid = if (isVioletTheme) Color.argb(36, 232, 200, 255) else Color.argb(28, 220, 255, 238)
        val rimEnd = when {
            isCharging -> Color.argb(92, Color.red(accent), Color.green(accent), Color.blue(accent))
            isVioletTheme -> Color.argb(52, 168, 85, 247)
            else -> Color.argb(38, 0, 230, 118)
        }
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.0f * supersample
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(Color.argb(68, 255, 255, 255), rimMid, rimEnd),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, corner, corner, rimPaint)
    }

    private fun drawGlowingRuneSigil(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        fill: Float,
        sweepDeg: Float,
        accent: Int,
        accentBright: Int,
        isCharging: Boolean,
        supersample: Float,
        isVioletTheme: Boolean
    ) {
        val accR = Color.red(accent)
        val accG = Color.green(accent)
        val accB = Color.blue(accent)

        val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, radius * 1.38f,
                intArrayOf(
                    Color.argb(if (isCharging) 76 else (28 + (34 * fill).toInt()), accR, accG, accB),
                    Color.argb(if (isCharging) 28 else 12, accR, accG, accB),
                    Color.argb(0, accR, accG, accB)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, radius * 1.38f, auraPaint)

        val trackStroke = (radius * 0.11f).coerceAtLeast(2.2f * supersample)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = trackStroke
            color = Color.argb(38, 255, 255, 255)
        }
        canvas.drawCircle(cx, cy, radius, trackPaint)

        val innerRingR = radius * 0.78f
        val innerTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (trackStroke * 0.42f).coerceAtLeast(1.1f * supersample)
            color = if (isVioletTheme) Color.argb(34, 232, 200, 255) else Color.argb(30, 220, 255, 236)
        }
        canvas.drawCircle(cx, cy, innerRingR, innerTrackPaint)

        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (trackStroke * 0.35f).coerceAtLeast(1.0f * supersample)
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 8) {
            val angleDeg = i * 45f
            val rad = Math.toRadians((angleDeg - 90f).toDouble())
            val isLit = angleDeg <= sweepDeg
            tickPaint.color = if (isLit) {
                Color.argb(190, Color.red(accentBright), Color.green(accentBright), Color.blue(accentBright))
            } else {
                Color.argb(46, 255, 255, 255)
            }
            val r0 = innerRingR * 1.03f
            val r1 = radius * 0.91f
            canvas.drawLine(
                cx + (cos(rad) * r0).toFloat(),
                cy + (sin(rad) * r0).toFloat(),
                cx + (cos(rad) * r1).toFloat(),
                cy + (sin(rad) * r1).toFloat(),
                tickPaint
            )
        }

        val runePath = buildDiamondRunePath(cx, cy, innerRingR * 0.76f)
        val unchargedRunePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (radius * 0.068f).coerceAtLeast(1.5f * supersample)
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(48, 255, 255, 255)
        }
        canvas.drawPath(runePath, unchargedRunePaint)

        if (fill > 0.01f) {
            val runeBottom = cy + innerRingR * 0.80f
            val runeTop = cy - innerRingR * 0.80f
            val fillY = runeBottom - (runeBottom - runeTop) * fill

            canvas.save()
            canvas.clipRect(cx - radius, fillY, cx + radius, runeBottom + 4f)

            val runeGlowPaint = Paint(unchargedRunePaint).apply {
                strokeWidth = unchargedRunePaint.strokeWidth * 2.5f
                color = Color.argb(96, accR, accG, accB)
            }
            canvas.drawPath(runePath, runeGlowPaint)

            val runeLitPaint = Paint(unchargedRunePaint).apply {
                shader = LinearGradient(
                    cx, runeBottom, cx, runeTop,
                    intArrayOf(accent, accentBright),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(runePath, runeLitPaint)
            canvas.restore()
        }

        if (sweepDeg > 0.5f) {
            val arcRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)

            val arcGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = trackStroke * 2.3f
                strokeCap = Paint.Cap.ROUND
                color = Color.argb(82, accR, accG, accB)
            }
            canvas.drawArc(arcRect, -90f, sweepDeg, false, arcGlowPaint)

            val arcCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = trackStroke
                strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(
                    cx, cy - radius, cx, cy + radius,
                    intArrayOf(accentBright, accent),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawArc(arcRect, -90f, sweepDeg, false, arcCorePaint)

            val tipRad = (-90.0 + sweepDeg) * PI / 180.0
            val tipX = cx + (cos(tipRad) * radius).toFloat()
            val tipY = cy + (sin(tipRad) * radius).toFloat()
            val beadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isVioletTheme) Color.argb(245, 250, 236, 255) else Color.argb(245, 240, 255, 248)
            }
            canvas.drawCircle(tipX, tipY, trackStroke * 0.58f, beadPaint)
        }

        if (isCharging) {
            val boltR = innerRingR * 0.34f
            val boltPath = Path().apply {
                moveTo(cx + boltR * 0.14f, cy - boltR * 0.95f)
                lineTo(cx - boltR * 0.52f, cy + boltR * 0.08f)
                lineTo(cx + boltR * 0.04f, cy + boltR * 0.08f)
                lineTo(cx - boltR * 0.16f, cy + boltR * 0.95f)
                lineTo(cx + boltR * 0.54f, cy - boltR * 0.10f)
                lineTo(cx - boltR * 0.02f, cy - boltR * 0.10f)
                close()
            }
            val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = if (isVioletTheme) Color.argb(235, 250, 236, 255) else Color.argb(235, 232, 255, 244)
                setShadowLayer(boltR * 0.65f, 0f, 0f, accent)
            }
            canvas.drawPath(boltPath, boltPaint)
        }
    }

    private fun buildDiamondRunePath(cx: Float, cy: Float, r: Float): Path {
        return Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r * 0.64f, cy)
            lineTo(cx, cy + r)
            lineTo(cx - r * 0.64f, cy)
            close()

            moveTo(cx - r * 0.38f, cy - r * 0.36f)
            lineTo(cx, cy - r * 0.68f)
            lineTo(cx + r * 0.38f, cy - r * 0.36f)

            moveTo(cx - r * 0.38f, cy + r * 0.36f)
            lineTo(cx, cy + r * 0.68f)
            lineTo(cx + r * 0.38f, cy + r * 0.36f)

            moveTo(cx, cy - r * 0.68f)
            lineTo(cx, cy + r * 0.68f)
        }
    }
}
