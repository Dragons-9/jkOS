package com.jkos.app.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import com.jkos.app.theme.ThemeEngine
import com.jkos.app.theme.ThemePack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Lightweight animated AMOLED aurora backdrop behind the jkOS Liquid Glass UI.
 * Dynamically re-tints to match any active [ThemePack] (emerald aurora vs titanium obsidian).
 * Uses hardware RenderEffect blur on Android 12+ (API 31+) and pauses cleanly in onPause().
 */
class LiquidBackdropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var bgColor = Color.parseColor("#050806")
    private var orb1 = Triple(0, 230, 118)
    private var orb2 = Triple(16, 224, 104)
    private var orb3 = Triple(0, 200, 83)

    private val orbPaint1 = Paint(Paint.ANTI_ALIAS_FLAG)
    private val orbPaint2 = Paint(Paint.ANTI_ALIAS_FLAG)
    private val orbPaint3 = Paint(Paint.ANTI_ALIAS_FLAG)

    private var phase = 0f
    private var animator: ValueAnimator? = null

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setRenderEffect(
                RenderEffect.createBlurEffect(46f, 46f, Shader.TileMode.CLAMP)
            )
        }
    }

    fun applyTheme(theme: ThemePack) {
        bgColor = ThemeEngine.parseColorSafe(theme.bgColorHex, Color.parseColor("#050806"))
        orb1 = theme.orb1Rgb
        orb2 = theme.orb2Rgb
        orb3 = theme.orb3Rgb
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        resume()
    }

    override fun onDetachedFromWindow() {
        pause()
        super.onDetachedFromWindow()
    }

    fun resume() {
        if (animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
            duration = 16000L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun pause() {
        animator?.cancel()
        animator = null
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(bgColor)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val baseR = min(w, h) * 0.62f

        val x1 = w * (0.20f + 0.14f * cos(phase.toDouble()).toFloat())
        val y1 = h * (0.16f + 0.08f * sin(phase.toDouble()).toFloat())
        val r1 = baseR * (0.95f + 0.08f * sin(phase.toDouble() * 1.5).toFloat())
        orbPaint1.shader = RadialGradient(
            x1, y1, r1.coerceAtLeast(1f),
            intArrayOf(
                Color.argb(90, orb1.first, orb1.second, orb1.third),
                Color.argb(38, orb1.first, orb1.second, orb1.third),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x1, y1, r1, orbPaint1)

        val x2 = w * (0.84f + 0.12f * sin(phase.toDouble() * 0.9 + 1.2).toFloat())
        val y2 = h * (0.48f + 0.10f * cos(phase.toDouble() * 0.8).toFloat())
        val r2 = baseR * 0.88f
        orbPaint2.shader = RadialGradient(
            x2, y2, r2.coerceAtLeast(1f),
            intArrayOf(
                Color.argb(72, orb2.first, orb2.second, orb2.third),
                Color.argb(26, orb2.first, orb2.second, orb2.third),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.50f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x2, y2, r2, orbPaint2)

        val x3 = w * (0.48f + 0.16f * cos(phase.toDouble() * 0.7 + 2.4).toFloat())
        val y3 = h * (0.88f + 0.05f * sin(phase.toDouble() + 0.7).toFloat())
        val r3 = baseR * 0.82f
        orbPaint3.shader = RadialGradient(
            x3, y3, r3.coerceAtLeast(1f),
            intArrayOf(
                Color.argb(68, orb3.first, orb3.second, orb3.third),
                Color.argb(24, orb3.first, orb3.second, orb3.third),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x3, y3, r3, orbPaint3)
    }
}
