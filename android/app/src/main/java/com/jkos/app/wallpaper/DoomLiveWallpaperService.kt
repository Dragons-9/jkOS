package com.jkos.app.wallpaper

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import com.jkos.app.data.DoomPrefs
import com.jkos.app.theme.LiveEffectStyle
import com.jkos.app.theme.ThemeEngine
import com.jkos.app.theme.ThemePack
import com.jkos.app.widget.WeatherWidgetProvider
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Battery-optimized multi-theme AMOLED Live Wallpaper for jkOS.
 *
 * - Supports `doom_emerald` (4K Dr. Doom + emerald embers & pulsing Latverian rune arcs)
 *   and `phantom_violet` (Flammes Violettes + electric violet/magenta halos & particles).
 * - Pauses completely on `onVisibilityChanged(false)` or when animation toggle is OFF (0% CPU).
 * - Hooks ultra-battery-friendly `WeatherWidgetProvider.refreshIfStaleOnWake()` on wake/home return.
 */
class DoomLiveWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = DoomEngine()

    private data class Particle(
        var x: Float,
        var y: Float,
        var radius: Float,
        var speedY: Float,
        var driftPhase: Float,
        var driftAmp: Float,
        var alpha: Int,
        var vivid: Boolean
    )

    inner class DoomEngine : Engine(), SharedPreferences.OnSharedPreferenceChangeListener {

        private val handler = Handler(Looper.getMainLooper())
        private val random = Random(42)

        private var visible = false
        private var surfaceWidth = 0
        private var surfaceHeight = 0
        private var parallaxOffset = 0.5f

        private var activeTheme: ThemePack = ThemeEngine.defaultTheme
        private var animEnabled = true
        private var normalIntensity = false

        private var cachedWallpaper: Bitmap? = null
        private var overscanWidth = 0

        private val particles = mutableListOf<Particle>()
        private var phaseRad = 0.0

        private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val particleCorePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val particleGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val arcRect = RectF()
        private val hexPath = Path()

        private val drawRunnable = object : Runnable {
            override fun run() {
                drawFrame()
                scheduleNextFrame()
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            setOffsetNotificationsEnabled(true)
            refreshPrefs()
            DoomPrefs.prefs(applicationContext).registerOnSharedPreferenceChangeListener(this)
        }

        override fun onDestroy() {
            stopLoop()
            DoomPrefs.prefs(applicationContext).unregisterOnSharedPreferenceChangeListener(this)
            recycleWallpaper()
            super.onDestroy()
        }

        override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
            if (key == DoomPrefs.KEY_ANIM_ENABLED ||
                key == DoomPrefs.KEY_ANIM_INTENSITY ||
                key == DoomPrefs.KEY_ACTIVE_THEME
            ) {
                val previousThemeId = activeTheme.id
                refreshPrefs()
                if (surfaceWidth > 0 && surfaceHeight > 0) {
                    if (previousThemeId != activeTheme.id) {
                        reloadWallpaperBitmap()
                    }
                    rebuildParticles()
                    drawFrame()
                    if (visible && animEnabled) {
                        scheduleNextFrame()
                    } else {
                        stopLoop()
                    }
                }
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder?, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width
            surfaceHeight = height
            overscanWidth = (width * 1.12f).toInt().coerceAtLeast(width)

            reloadWallpaperBitmap()
            rebuildParticles()
            drawFrame()
            if (visible && animEnabled) {
                scheduleNextFrame()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder?) {
            visible = false
            stopLoop()
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                val prevId = activeTheme.id
                refreshPrefs()
                if (prevId != activeTheme.id && surfaceWidth > 0 && surfaceHeight > 0) {
                    reloadWallpaperBitmap()
                }
                drawFrame()
                if (animEnabled) {
                    scheduleNextFrame()
                }
                WeatherWidgetProvider.refreshIfStaleOnWake(applicationContext)
            } else {
                stopLoop()
            }
        }

        override fun onOffsetsChanged(
            xOffset: Float,
            yOffset: Float,
            xOffsetStep: Float,
            yOffsetStep: Float,
            xPixelOffset: Int,
            yPixelOffset: Int
        ) {
            parallaxOffset = xOffset.coerceIn(0f, 1f)
            if (visible) {
                drawFrame()
            }
        }

        private fun refreshPrefs() {
            activeTheme = ThemeEngine.getActiveTheme(applicationContext)
            animEnabled = DoomPrefs.isAnimationEnabled(applicationContext)
            normalIntensity = DoomPrefs.getAnimationIntensity(applicationContext) == DoomPrefs.INTENSITY_NORMAL
        }

        private fun reloadWallpaperBitmap() {
            recycleWallpaper()
            if (overscanWidth <= 0 || surfaceHeight <= 0) return
            cachedWallpaper = WallpaperBitmapHelper.loadCenterCroppedDrawable(
                context = applicationContext,
                drawableRes = activeTheme.wallpaperDrawableRes,
                targetWidth = overscanWidth,
                targetHeight = surfaceHeight,
                horizontalFocusBias = activeTheme.wallpaperFocusBias
            )
        }

        private fun rebuildParticles() {
            particles.clear()
            if (surfaceWidth <= 0 || surfaceHeight <= 0) return
            val count = if (normalIntensity) 28 else 14
            repeat(count) {
                particles += spawnParticle(randomY = true)
            }
        }

        private fun spawnParticle(randomY: Boolean): Particle {
            val w = surfaceWidth.toFloat().coerceAtLeast(1f)
            val h = surfaceHeight.toFloat().coerceAtLeast(1f)
            return Particle(
                x = random.nextFloat() * w,
                y = if (randomY) random.nextFloat() * h else h + random.nextFloat() * 80f,
                radius = 1.8f + random.nextFloat() * (if (normalIntensity) 3.8f else 2.4f),
                speedY = (if (normalIntensity) 1.25f else 0.72f) + random.nextFloat() * 1.3f,
                driftPhase = random.nextFloat() * (2f * PI.toFloat()),
                driftAmp = 0.3f + random.nextFloat() * 0.85f,
                alpha = 85 + random.nextInt(135),
                vivid = random.nextBoolean()
            )
        }

        private fun scheduleNextFrame() {
            stopLoop()
            if (!visible || !animEnabled) return
            val frameDelayMs = if (normalIntensity) 28L else 50L
            handler.postDelayed(drawRunnable, frameDelayMs)
        }

        private fun stopLoop() {
            handler.removeCallbacks(drawRunnable)
        }

        private fun recycleWallpaper() {
            cachedWallpaper?.let {
                if (!it.isRecycled) it.recycle()
            }
            cachedWallpaper = null
        }

        private fun drawFrame() {
            val holder = surfaceHolder ?: return
            if (surfaceWidth <= 0 || surfaceHeight <= 0) return

            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas == null) return

                canvas.drawColor(ThemeEngine.parseColorSafe(activeTheme.bgColorHex, Color.BLACK))

                cachedWallpaper?.let { bmp ->
                    val maxShift = (bmp.width - surfaceWidth).coerceAtLeast(0)
                    val parallaxFactor = if (animEnabled) parallaxOffset else 0.5f
                    val left = -(maxShift * parallaxFactor)
                    canvas.drawBitmap(bmp, left, 0f, bitmapPaint)
                }

                vignettePaint.color = Color.argb(44, 4, 6, 5)
                canvas.drawRect(0f, 0f, surfaceWidth.toFloat(), surfaceHeight * 0.22f, vignettePaint)

                if (animEnabled) {
                    phaseRad += if (normalIntensity) 0.042 else 0.024
                    if (phaseRad > 2.0 * PI) phaseRad -= 2.0 * PI

                    when (activeTheme.liveEffectStyle) {
                        LiveEffectStyle.LATVERIAN_RUNES_EMBERS -> {
                            drawLatverianRuneArcs(canvas)
                            updateAndDrawParticles(canvas, activeTheme.orb1Rgb, activeTheme.orb3Rgb)
                        }
                        LiveEffectStyle.PHANTOM_VIOLET_FLAMES -> {
                            drawPhantomVioletArcs(canvas)
                            updateAndDrawParticles(canvas, activeTheme.orb2Rgb, activeTheme.orb1Rgb)
                        }
                    }
                }
            } finally {
                if (canvas != null) {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (_: IllegalArgumentException) {
                        // Surface already released
                    }
                }
            }
        }

        private fun drawLatverianRuneArcs(canvas: Canvas) {
            val cx = surfaceWidth * 0.5f
            val cy = surfaceHeight * 0.44f
            val radius = min(surfaceWidth, surfaceHeight) * 0.37f
            val pulse = (0.5 + 0.5 * sin(phaseRad)).toFloat()
            val baseAlpha = if (normalIntensity) 78 else 46
            val alpha = (baseAlpha + pulse * 48f).toInt().coerceIn(20, 150)

            strokePaint.color = Color.argb(alpha, 0, 200, 83)
            strokePaint.strokeWidth = if (normalIntensity) 3.2f else 2.2f

            val sweepOffset = (phaseRad * 180.0 / PI).toFloat()
            arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius)
            canvas.drawArc(arcRect, sweepOffset, 42f, false, strokePaint)
            canvas.drawArc(arcRect, sweepOffset + 120f, 42f, false, strokePaint)
            canvas.drawArc(arcRect, sweepOffset + 240f, 42f, false, strokePaint)

            if (normalIntensity) {
                val innerR = radius * 0.84f
                strokePaint.color = Color.argb((alpha * 0.7f).toInt(), 16, 224, 104)
                strokePaint.strokeWidth = 2.0f
                arcRect.set(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
                canvas.drawArc(arcRect, -sweepOffset * 0.7f, 65f, false, strokePaint)
                canvas.drawArc(arcRect, -sweepOffset * 0.7f + 180f, 65f, false, strokePaint)
            }
        }

        private fun drawPhantomVioletArcs(canvas: Canvas) {
            val cx = surfaceWidth * 0.5f
            val cy = surfaceHeight * 0.43f
            val baseRadius = min(surfaceWidth, surfaceHeight) * 0.36f
            val pulse = (0.5 + 0.5 * sin(phaseRad)).toFloat()
            val alpha = ((if (normalIntensity) 82 else 48) + pulse * 52f).toInt().coerceIn(22, 150)
            val sweepOffset = (phaseRad * 180.0 / PI).toFloat()

            // Electric violet flame halo (#A855F7)
            val r = baseRadius * (0.95f + 0.06f * pulse)
            arcRect.set(cx - r, cy - r, cx + r, cy + r)
            strokePaint.color = Color.argb(alpha, 168, 85, 247)
            strokePaint.strokeWidth = if (normalIntensity) 3.0f else 2.0f
            canvas.drawArc(arcRect, sweepOffset, 56f, false, strokePaint)
            canvas.drawArc(arcRect, sweepOffset + 180f, 56f, false, strokePaint)

            // Neon magenta inner flare (#F062FF)
            if (normalIntensity) {
                val innerR = baseRadius * 0.82f
                arcRect.set(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
                strokePaint.color = Color.argb((alpha * 0.78f).toInt(), 240, 98, 255)
                strokePaint.strokeWidth = 2.0f
                canvas.drawArc(arcRect, -sweepOffset * 0.85f, 70f, false, strokePaint)
                canvas.drawArc(arcRect, -sweepOffset * 0.85f + 180f, 70f, false, strokePaint)
            }
        }

        private fun buildHexPath(cx: Float, cy: Float, radius: Float) {
            hexPath.reset()
            for (i in 0 until 6) {
                val angle = Math.toRadians((60 * i - 90).toDouble())
                val px = cx + (radius * cos(angle)).toFloat()
                val py = cy + (radius * sin(angle)).toFloat()
                if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
            }
            hexPath.close()
        }

        private fun updateAndDrawParticles(
            canvas: Canvas,
            vividRgb: Triple<Int, Int, Int>,
            baseRgb: Triple<Int, Int, Int>
        ) {
            val h = surfaceHeight.toFloat()
            val w = surfaceWidth.toFloat()
            for (i in particles.indices) {
                val p = particles[i]
                p.y -= p.speedY
                p.driftPhase += 0.04f
                p.x += cos(p.driftPhase.toDouble()).toFloat() * p.driftAmp

                if (p.y < -20f || p.x < -20f || p.x > w + 20f) {
                    particles[i] = spawnParticle(randomY = false)
                    continue
                }

                val heightRatio = (p.y / h).coerceIn(0f, 1f)
                val fadeAlpha = (p.alpha * sin(heightRatio * PI).toFloat()).toInt().coerceIn(0, 220)
                val rgb = if (p.vivid) vividRgb else baseRgb

                particleGlowPaint.color = Color.argb((fadeAlpha * 0.30f).toInt(), rgb.first, rgb.second, rgb.third)
                canvas.drawCircle(p.x, p.y, p.radius * 2.5f, particleGlowPaint)

                particleCorePaint.color = Color.argb(fadeAlpha, rgb.first, rgb.second, rgb.third)
                canvas.drawCircle(p.x, p.y, p.radius, particleCorePaint)
            }
        }
    }
}
