package com.jkos.app.wallpaper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import com.jkos.app.R
import com.jkos.app.data.DoomPrefs
import com.jkos.app.theme.ThemeEngine
import com.jkos.app.theme.ThemePack
import com.jkos.app.widget.ClockWidgetProvider
import com.jkos.app.widget.LiquidGlassClockRenderer
import com.jkos.app.widget.LiquidGlassClockSpec
import com.jkos.app.widget.WeatherWidgetProvider
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Battery-optimized Multi-Theme GPU AMOLED Live Wallpaper for jkOS v2.0.0.
 *
 * - **`doom_emerald` theme** (100% identical to Doom OS v2.0.0-beta.2):
 *   - Default wallpaper `doom_user_custom.jpg` (`zoom = 1.00f`, `panX = 0.50f`, `parallax = false`).
 *   - Real Lock-Screen Depth Clock behind Doom's hooded head (`doom_user_custom_fg.png`), cached 1x/min.
 *   - Smooth vertical [LinearGradient] top contrast scrim (ZERO hard line).
 *   - Zero-allocation `16×24` `drawBitmapMesh` flowing cape + subtle rigid breathing on head & hand+helmet,
 *     with strictly locked shattered shield / ground debris / `"DOOM"` title.
 *   - Image-space locked Iron Man eye-slit glow + micro-sparks, Doom hood visor glint, shoulder backlight,
 *     drifting mist, dark ash & emerald sparks, ZERO rotating center circle.
 * - **`phantom_violet` theme**:
 *   - Renders `phantom_wallpaper_main.xml` (or user-selected custom photo) cleanly with electric violet
 *     (`#A855F7`) & neon magenta (`#E040FB`) ambient mist halos and embers (no Doom cape mesh / no Doom cutout).
 * - GPU `lockHardwareCanvas()` with safe software fallback and `dt`-scaled `40 / 66 / 100 ms` cadence.
 */
class DoomLiveWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = DoomEngine()

    private class Particle(
        var x: Float = 0f,
        var y: Float = 0f,
        var halfW: Float = 2f,
        var halfH: Float = 2f,
        var speedYPxPerSec: Float = 30f,
        var windXPxPerSec: Float = 0f,
        var driftPhase: Float = 0f,
        var driftAmpPxPerSec: Float = 12f,
        var rotationDeg: Float = 0f,
        var spinDegPerSec: Float = 0f,
        var alpha: Int = 140,
        var isAsh: Boolean = true,
        var vivid: Boolean = false
    )

    private class EyeSpark(
        var active: Boolean = false,
        var ageSec: Float = 0f,
        var lifetimeSec: Float = 0.45f,
        var originLeftEye: Boolean = true,
        var offsetX: Float = 0f,
        var offsetY: Float = 0f,
        var vx: Float = 0f,
        var vy: Float = 0f,
        var radiusPx: Float = 2.0f
    )

    private data class WallpaperRenderKey(
        val themeId: String,
        val choiceId: String,
        val customPath: String?,
        val customUpdatedMs: Long,
        val zoom: Float,
        val panX: Float,
        val parallaxEnabled: Boolean,
        val depthClockEnabled: Boolean,
        val surfaceWidth: Int,
        val surfaceHeight: Int
    )

    inner class DoomEngine : Engine(), SharedPreferences.OnSharedPreferenceChangeListener, SensorEventListener {

        private val handler = Handler(Looper.getMainLooper())
        private val random = Random(42)

        private var visible = false
        private var surfaceWidth = 0
        private var surfaceHeight = 0
        private var parallaxOffset = 0.5f
        private var currentPageOffset = 0.5f
        private var initialObservedOffset = Float.NaN

        private var activeTheme: ThemePack = ThemeEngine.defaultTheme
        private var animEnabled = true
        private var normalIntensity = false
        private var powerSaveMode = false

        private var wallpaperChoice = WallpaperCatalog.DEFAULT_WALLPAPER_ID
        private var customWallpaperPath: String? = null
        private var customWallpaperUpdatedMs: Long = 0L
        private var wallpaperZoom = WallpaperFramingMath.DEFAULT_ZOOM
        private var wallpaperPanX = WallpaperFramingMath.DEFAULT_PAN_X
        private var parallaxEnabled = WallpaperFramingMath.DEFAULT_PARALLAX_ENABLED
        private var depthClockEnabled = LiquidGlassClockSpec.DEFAULT_DEPTH_CLOCK_ENABLED
        private var depthClockY = LiquidGlassClockSpec.DEFAULT_DEPTH_CLOCK_Y
        private var depthClockPageIndex = DoomPrefs.PAGE_INDEX_ALL
        private var detectedPageCount = 0
        private var hasLiveScroll = false

        // Lightweight tilt parallax (registered ONLY while visible && parallaxEnabled && !powerSaveMode)
        private var sensorManager: SensorManager? = null
        private var tiltSensor: Sensor? = null
        private var tiltSensorRegistered = false
        private var tiltX = 0f
        private var tiltY = 0f

        private var cachedWallpaper: Bitmap? = null
        private var cachedForegroundCutout: Bitmap? = null
        private var loadedRenderKey: WallpaperRenderKey? = null
        private var capeMeshTemplate: CapeMeshMath.MeshTemplate? = null
        private val meshVerts = FloatArray(CapeMeshMath.VERTEX_FLOAT_COUNT)

        // Cached giant Liquid Glass Depth Clock (re-rendered ONLY once per minute -> 0% extra battery)
        private var cachedDepthClockBitmap: Bitmap? = null
        private var cachedDepthClockMinuteKey: Long = -1L
        private var cachedDepthClockW: Int = -1
        private var cachedDepthClockH: Int = -1

        private var hardwareCanvasSupported = true
        private var lastFrameUptimeMs = 0L

        private val particles = mutableListOf<Particle>()
        private val eyeSparks = arrayOf(EyeSpark(), EyeSpark())
        private var phaseRad = 0.0
        private var breathPhaseRad = 0.0
        private var eyeFlickerCooldownSec = 2.6f
        private var eyeFlickerRemainingSec = 0f
        private var eyeFlickerDurationSec = 0.24f

        private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val depthClockPaint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val depthMaskErasePaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }
        private val topScrimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var topScrimBuiltHeight = -1
        private var topScrimBuiltThemeId: String? = null

        private val ashPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val emberCorePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val emberGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val eyeCorePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val eyeSparkPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Pre-built unit RadialGradient paints (Doom Emerald — zero per-frame allocations)
        private val groundMistLightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, 1f,
                intArrayOf(
                    Color.argb(255, 174, 214, 190),
                    Color.argb(135, 128, 178, 148),
                    Color.argb(0, 128, 178, 148)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        private val groundMistDeepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, 1f,
                intArrayOf(
                    Color.argb(255, 76, 148, 108),
                    Color.argb(115, 34, 92, 64),
                    Color.argb(0, 34, 92, 64)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        private val skyDriftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, 1f,
                intArrayOf(
                    Color.argb(255, 22, 142, 82),
                    Color.argb(105, 10, 92, 52),
                    Color.argb(0, 10, 92, 52)
                ),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        private val shoulderBacklightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, 1f,
                intArrayOf(
                    Color.argb(255, 24, 218, 114),
                    Color.argb(120, 8, 140, 72),
                    Color.argb(0, 4, 48, 26)
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        private val eyeGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, 1f,
                intArrayOf(
                    Color.argb(255, 218, 255, 238),
                    Color.argb(175, 16, 224, 104),
                    Color.argb(0, 0, 168, 72)
                ),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        private val visorGlintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, 1f,
                intArrayOf(
                    Color.argb(255, 214, 252, 232),
                    Color.argb(130, 16, 208, 102),
                    Color.argb(0, 0, 128, 60)
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        // Pre-built unit RadialGradient paints (Phantom Violet ambient halos — zero per-frame allocations)
        private val violetHaloPrimaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, 1f,
                intArrayOf(
                    Color.argb(255, 168, 85, 247),
                    Color.argb(125, 124, 58, 237),
                    Color.argb(0, 76, 29, 149)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        private val violetHaloMagentaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, 1f,
                intArrayOf(
                    Color.argb(255, 224, 64, 251),
                    Color.argb(115, 168, 85, 247),
                    Color.argb(0, 88, 28, 135)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        private var powerSaveReceiverRegistered = false
        private val powerSaveReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) {
                    val wasPowerSave = powerSaveMode
                    refreshPowerSaveMode()
                    updateTiltSensorRegistration()
                    if (wasPowerSave != powerSaveMode && surfaceWidth > 0 && surfaceHeight > 0) {
                        rebuildParticles()
                        if (visible && animEnabled) {
                            scheduleNextFrame()
                        }
                    }
                }
            }
        }

        private val drawRunnable = object : Runnable {
            override fun run() {
                drawFrame(advanceAnimation = true)
                scheduleNextFrame()
            }
        }

        private fun needsOffsetNotifications(): Boolean =
            parallaxEnabled || depthClockEnabled

        private fun updateTiltSensorRegistration() {
            val shouldListen = visible && parallaxEnabled && !powerSaveMode
            if (shouldListen) {
                if (tiltSensorRegistered) return
                val mgr = sensorManager ?: (applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager)
                    ?.also { sensorManager = it }
                    ?: return
                val sensor = tiltSensor ?: (mgr.getDefaultSensor(Sensor.TYPE_GRAVITY)
                    ?: mgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER))
                    ?.also { tiltSensor = it }
                    ?: return
                try {
                    tiltSensorRegistered = mgr.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
                } catch (_: Exception) {
                    tiltSensorRegistered = false
                }
            } else {
                unregisterTiltSensor()
            }
        }

        private fun unregisterTiltSensor() {
            if (!tiltSensorRegistered) return
            try {
                sensorManager?.unregisterListener(this)
            } catch (_: Exception) {
                // Ignore
            }
            tiltSensorRegistered = false
            tiltX = 0f
            tiltY = 0f
        }

        override fun onSensorChanged(event: SensorEvent?) {
            if (!visible || !parallaxEnabled || powerSaveMode || event == null || event.values.size < 2) return
            val rawX = (-event.values[0] / 4.2f).coerceIn(-1f, 1f)
            val rawY = ((event.values[1] - 6.0f) / 4.5f).coerceIn(-1f, 1f)
            val prevX = tiltX
            val prevY = tiltY
            tiltX += (rawX - tiltX) * 0.14f
            tiltY += (rawY - tiltY) * 0.14f
            if (!animEnabled && (abs(tiltX - prevX) >= 0.008f || abs(tiltY - prevY) >= 0.008f)) {
                drawFrame(advanceAnimation = false)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
            // No-op
        }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            refreshPrefs()
            refreshPowerSaveMode()
            detectedPageCount = DoomPrefs.getDetectedPageCount(applicationContext)
            hasLiveScroll = DoomPrefs.isLauncherSupportsScroll(applicationContext)
            setOffsetNotificationsEnabled(needsOffsetNotifications())
            DoomPrefs.prefs(applicationContext).registerOnSharedPreferenceChangeListener(this)
            registerPowerSaveReceiver()
        }

        override fun onDestroy() {
            stopLoop()
            unregisterTiltSensor()
            unregisterPowerSaveReceiver()
            DoomPrefs.prefs(applicationContext).unregisterOnSharedPreferenceChangeListener(this)
            recycleWallpaper()
            recycleDepthClockBitmap()
            super.onDestroy()
        }

        override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
            val isAnimKey = key == DoomPrefs.KEY_ANIM_ENABLED || key == DoomPrefs.KEY_ANIM_INTENSITY
            val isThemeKey = key == DoomPrefs.KEY_ACTIVE_THEME
            val isWallpaperKey = key == DoomPrefs.KEY_WALLPAPER_CHOICE ||
                key == DoomPrefs.KEY_WALLPAPER_CUSTOM_PATH ||
                key == DoomPrefs.KEY_WALLPAPER_CUSTOM_UPDATED_MS ||
                key == DoomPrefs.KEY_WALLPAPER_ZOOM ||
                key == DoomPrefs.KEY_WALLPAPER_PAN_X ||
                key == DoomPrefs.KEY_WALLPAPER_PARALLAX_ENABLED ||
                key == DoomPrefs.KEY_DEPTH_CLOCK_ENABLED ||
                key == DoomPrefs.KEY_DEPTH_CLOCK_Y ||
                key == DoomPrefs.KEY_DEPTH_CLOCK_PAGE_INDEX

            if (!isAnimKey && !isWallpaperKey && !isThemeKey) return

            val prevNeedOffsets = needsOffsetNotifications()
            refreshPrefs()
            val nextNeedOffsets = needsOffsetNotifications()
            if (prevNeedOffsets != nextNeedOffsets) {
                setOffsetNotificationsEnabled(nextNeedOffsets)
            }
            updateTiltSensorRegistration()

            if (surfaceWidth <= 0 || surfaceHeight <= 0) return

            if (isThemeKey) {
                rebuildTopScrimShader(surfaceHeight)
            }
            if (isWallpaperKey || isThemeKey) {
                ensureWallpaperLoaded()
            }
            if (isAnimKey || isThemeKey) {
                rebuildParticles()
            }

            lastFrameUptimeMs = SystemClock.uptimeMillis()
            drawFrame(advanceAnimation = false)
            if (visible && animEnabled) {
                scheduleNextFrame()
            } else {
                stopLoop()
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder?, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            val dimensionsChanged = surfaceWidth != width || surfaceHeight != height
            surfaceWidth = width
            surfaceHeight = height

            rebuildTopScrimShader(height)
            ensureWallpaperLoaded()
            if (dimensionsChanged || particles.isEmpty()) {
                rebuildParticles()
            }
            lastFrameUptimeMs = SystemClock.uptimeMillis()
            drawFrame(advanceAnimation = false)
            if (visible && animEnabled) {
                scheduleNextFrame()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder?) {
            visible = false
            stopLoop()
            unregisterTiltSensor()
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                val prevPowerSave = powerSaveMode
                val prevThemeId = activeTheme.id
                refreshPrefs()
                refreshPowerSaveMode()
                setOffsetNotificationsEnabled(needsOffsetNotifications())
                updateTiltSensorRegistration()
                if (prevThemeId != activeTheme.id) {
                    rebuildTopScrimShader(surfaceHeight)
                }
                ensureWallpaperLoaded()
                if (prevPowerSave != powerSaveMode || prevThemeId != activeTheme.id || particles.isEmpty()) {
                    rebuildParticles()
                }
                lastFrameUptimeMs = SystemClock.uptimeMillis()
                drawFrame(advanceAnimation = false)
                if (animEnabled) {
                    scheduleNextFrame()
                } else {
                    stopLoop()
                }
                WeatherWidgetProvider.refreshIfStaleOnWake(applicationContext)
                ClockWidgetProvider.refreshIfMinuteChanged(applicationContext)
            } else {
                stopLoop()
                unregisterTiltSensor()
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
            val clamped = xOffset.coerceIn(0f, 1f)
            val stepPages = WallpaperFramingMath.detectPageCountFromStep(xOffsetStep)

            if (initialObservedOffset.isNaN()) {
                initialObservedOffset = clamped
            } else if (abs(clamped - initialObservedOffset) >= 0.04f) {
                if (!hasLiveScroll) {
                    hasLiveScroll = true
                    DoomPrefs.setLauncherSupportsScroll(applicationContext, true)
                }
            }
            if (stepPages >= 2 && !hasLiveScroll) {
                hasLiveScroll = true
                DoomPrefs.setLauncherSupportsScroll(applicationContext, true)
            }

            val nextDetectedPages = when {
                stepPages >= 2 -> stepPages
                hasLiveScroll -> maxOf(detectedPageCount, 3)
                else -> detectedPageCount
            }
            if (nextDetectedPages != detectedPageCount && nextDetectedPages >= 2) {
                detectedPageCount = nextDetectedPages
                DoomPrefs.setDetectedPageCount(applicationContext, detectedPageCount)
            }

            val pageChanged = abs(clamped - currentPageOffset) >= 0.002f
            currentPageOffset = clamped
            if (parallaxEnabled) {
                parallaxOffset = clamped
            }
            val shouldRedrawForClock = depthClockEnabled && depthClockPageIndex >= 0
            if (!parallaxEnabled && !shouldRedrawForClock) return
            if (!pageChanged) return
            if (visible) {
                drawFrame(advanceAnimation = false)
            }
        }

        private fun rebuildTopScrimShader(height: Int) {
            if (height <= 0) return
            if (height == topScrimBuiltHeight && activeTheme.id == topScrimBuiltThemeId) return
            topScrimBuiltHeight = height
            topScrimBuiltThemeId = activeTheme.id

            val isViolet = ThemeEngine.isVioletTheme(activeTheme)
            val r = if (isViolet) 12 else 4
            val g = if (isViolet) 5 else 8
            val b = if (isViolet) 18 else 6
            topScrimPaint.shader = LinearGradient(
                0f, 0f,
                0f, height * 0.26f,
                intArrayOf(
                    Color.argb(72, r, g, b),
                    Color.argb(30, r, g, b),
                    Color.argb(0, r, g, b)
                ),
                floatArrayOf(0f, 0.52f, 1.0f),
                Shader.TileMode.CLAMP
            )
        }

        private fun registerPowerSaveReceiver() {
            if (powerSaveReceiverRegistered) return
            try {
                val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                ContextCompat.registerReceiver(
                    applicationContext,
                    powerSaveReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                powerSaveReceiverRegistered = true
            } catch (_: Exception) {
                powerSaveReceiverRegistered = false
            }
        }

        private fun unregisterPowerSaveReceiver() {
            if (!powerSaveReceiverRegistered) return
            try {
                applicationContext.unregisterReceiver(powerSaveReceiver)
            } catch (_: IllegalArgumentException) {
                // Already unregistered
            }
            powerSaveReceiverRegistered = false
        }

        private fun refreshPowerSaveMode() {
            val pm = applicationContext.getSystemService(PowerManager::class.java)
            powerSaveMode = pm?.isPowerSaveMode == true
        }

        private fun refreshPrefs() {
            activeTheme = ThemeEngine.getActiveTheme(applicationContext)
            animEnabled = DoomPrefs.isAnimationEnabled(applicationContext)
            normalIntensity = DoomPrefs.getAnimationIntensity(applicationContext) == DoomPrefs.INTENSITY_NORMAL
            wallpaperChoice = DoomPrefs.getWallpaperChoice(applicationContext)
            customWallpaperPath = DoomPrefs.getCustomWallpaperPath(applicationContext)
            customWallpaperUpdatedMs = DoomPrefs.getCustomWallpaperUpdatedMs(applicationContext)
            wallpaperZoom = DoomPrefs.getWallpaperZoom(applicationContext)
            wallpaperPanX = DoomPrefs.getWallpaperPanX(applicationContext)
            parallaxEnabled = DoomPrefs.isWallpaperParallaxEnabled(applicationContext)
            depthClockEnabled = DoomPrefs.isDepthClockEnabled(applicationContext)
            depthClockY = DoomPrefs.getDepthClockY(applicationContext)
            depthClockPageIndex = DoomPrefs.getDepthClockPageIndex(applicationContext)
        }

        private fun ensureWallpaperLoaded() {
            if (surfaceWidth <= 0 || surfaceHeight <= 0) return
            val isViolet = ThemeEngine.isVioletTheme(activeTheme)
            val desiredKey = WallpaperRenderKey(
                themeId = activeTheme.id,
                choiceId = wallpaperChoice,
                customPath = customWallpaperPath,
                customUpdatedMs = customWallpaperUpdatedMs,
                zoom = wallpaperZoom,
                panX = wallpaperPanX,
                parallaxEnabled = parallaxEnabled,
                depthClockEnabled = if (isViolet) false else depthClockEnabled,
                surfaceWidth = surfaceWidth,
                surfaceHeight = surfaceHeight
            )
            if (desiredKey == loadedRenderKey && cachedWallpaper?.isRecycled == false) {
                return
            }

            val targetWidth = WallpaperFramingMath.renderTargetWidth(surfaceWidth, parallaxEnabled)
            val targetHeight = WallpaperFramingMath.renderTargetHeight(surfaceHeight, parallaxEnabled)
            val nextBitmap = if (isViolet) {
                WallpaperBitmapHelper.loadFramedWallpaper(
                    context = applicationContext,
                    choiceId = wallpaperChoice,
                    customPath = customWallpaperPath,
                    targetWidth = targetWidth,
                    targetHeight = targetHeight,
                    zoom = wallpaperZoom,
                    panX = wallpaperPanX,
                    overrideBuiltInDrawableRes = R.drawable.phantom_wallpaper_main
                )
            } else {
                WallpaperBitmapHelper.loadFramedWallpaper(
                    context = applicationContext,
                    choiceId = wallpaperChoice,
                    customPath = customWallpaperPath,
                    targetWidth = targetWidth,
                    targetHeight = targetHeight,
                    zoom = wallpaperZoom,
                    panX = wallpaperPanX
                )
            }

            val enableDoomCutout = !isViolet && wallpaperChoice == WallpaperCatalog.ID_USER_CUSTOM && depthClockEnabled
            val nextFgCutout = if (enableDoomCutout) {
                WallpaperBitmapHelper.loadFramedDrawable(
                    context = applicationContext,
                    drawableRes = R.drawable.doom_user_custom_fg,
                    targetWidth = targetWidth,
                    targetHeight = targetHeight,
                    zoom = wallpaperZoom,
                    panX = wallpaperPanX
                )
            } else {
                null
            }

            recycleWallpaper()
            cachedWallpaper = nextBitmap
            cachedForegroundCutout = nextFgCutout
            loadedRenderKey = desiredKey
            capeMeshTemplate = if (!isViolet && wallpaperChoice == WallpaperCatalog.ID_USER_CUSTOM) {
                CapeMeshMath.buildTemplate(
                    bitmapWidth = nextBitmap.width,
                    bitmapHeight = nextBitmap.height,
                    zoom = wallpaperZoom,
                    panX = wallpaperPanX
                )
            } else {
                null
            }
            if (!enableDoomCutout) {
                recycleDepthClockBitmap()
            }
        }

        private fun ensureDepthClockBitmap(transform: WallpaperFramingMath.CropTransform): Bitmap? {
            val minuteKey = System.currentTimeMillis() / 60_000L
            val targetW = (transform.scaledWidth * 0.88f).roundToInt().coerceIn(320, 1280)
            val targetH = (transform.scaledHeight * 0.28f).roundToInt().coerceIn(170, 640)

            val existing = cachedDepthClockBitmap
            if (existing != null && !existing.isRecycled &&
                minuteKey == cachedDepthClockMinuteKey &&
                targetW == cachedDepthClockW &&
                targetH == cachedDepthClockH
            ) {
                return existing
            }

            val minuteChanged = minuteKey != cachedDepthClockMinuteKey
            val (timeText, dateText) = LiquidGlassClockRenderer.currentTimeAndDate()
            val fresh = LiquidGlassClockRenderer.renderSculptedClockBitmap(
                timeText = timeText,
                dateText = dateText,
                outWidth = targetW,
                outHeight = targetH,
                isDepthHero = true,
                isVioletTheme = false
            )
            recycleDepthClockBitmap()
            cachedDepthClockBitmap = fresh
            cachedDepthClockMinuteKey = minuteKey
            cachedDepthClockW = targetW
            cachedDepthClockH = targetH

            if (minuteChanged) {
                ClockWidgetProvider.refreshIfMinuteChanged(applicationContext)
            }
            return fresh
        }

        private fun recycleDepthClockBitmap() {
            cachedDepthClockBitmap?.let {
                if (!it.isRecycled) it.recycle()
            }
            cachedDepthClockBitmap = null
            cachedDepthClockMinuteKey = -1L
            cachedDepthClockW = -1
            cachedDepthClockH = -1
        }

        private fun rebuildParticles() {
            particles.clear()
            if (surfaceWidth <= 0 || surfaceHeight <= 0) return
            val isViolet = ThemeEngine.isVioletTheme(activeTheme)
            val ashCount: Int
            val emberCount: Int
            when {
                powerSaveMode -> {
                    ashCount = if (isViolet) 0 else 6
                    emberCount = if (isViolet) 10 else 5
                }
                normalIntensity -> {
                    ashCount = if (isViolet) 0 else 22
                    emberCount = if (isViolet) 24 else 14
                }
                else -> {
                    ashCount = if (isViolet) 0 else 13
                    emberCount = if (isViolet) 15 else 8
                }
            }
            repeat(ashCount) {
                val p = Particle(isAsh = true)
                resetParticle(p, randomY = true)
                particles += p
            }
            repeat(emberCount) {
                val p = Particle(isAsh = false)
                resetParticle(p, randomY = true)
                particles += p
            }
        }

        private fun resetParticle(p: Particle, randomY: Boolean) {
            val w = surfaceWidth.toFloat().coerceAtLeast(1f)
            val h = surfaceHeight.toFloat().coerceAtLeast(1f)
            val scale = (w / 1080f).coerceIn(0.65f, 1.5f)
            val highDetail = normalIntensity && !powerSaveMode

            if (p.isAsh) {
                p.x = random.nextFloat() * w
                p.y = if (randomY) {
                    h * (0.40f + random.nextFloat() * 0.50f)
                } else {
                    h * (0.85f + random.nextFloat() * 0.14f)
                }
                p.halfW = (1.6f + random.nextFloat() * (if (highDetail) 2.9f else 2.2f)) * scale
                p.halfH = (1.0f + random.nextFloat() * 1.8f) * scale
                p.speedYPxPerSec = ((if (highDetail) 26f else 18f) + random.nextFloat() * 28f) * scale
                p.windXPxPerSec = (8f + random.nextFloat() * 18f) * scale
                p.driftPhase = random.nextFloat() * (2f * PI.toFloat())
                p.driftAmpPxPerSec = (6f + random.nextFloat() * 12f) * scale
                p.rotationDeg = random.nextFloat() * 360f
                p.spinDegPerSec = (if (random.nextBoolean()) 1f else -1f) * (24f + random.nextFloat() * 68f)
                p.alpha = 115 + random.nextInt(95)
                p.vivid = random.nextBoolean()
            } else {
                p.x = random.nextFloat() * w
                p.y = if (randomY) {
                    h * (0.24f + random.nextFloat() * 0.68f)
                } else {
                    h * (0.86f + random.nextFloat() * 0.12f)
                }
                val radius = (1.5f + random.nextFloat() * (if (highDetail) 2.5f else 1.9f)) * scale
                p.halfW = radius
                p.halfH = radius
                p.speedYPxPerSec = ((if (highDetail) 38f else 24f) + random.nextFloat() * 30f) * scale
                p.windXPxPerSec = (4f + random.nextFloat() * 10f) * scale
                p.driftPhase = random.nextFloat() * (2f * PI.toFloat())
                p.driftAmpPxPerSec = (9f + random.nextFloat() * 18f) * scale
                p.rotationDeg = 0f
                p.spinDegPerSec = 0f
                p.alpha = 90 + random.nextInt(118)
                p.vivid = random.nextBoolean()
            }
        }

        private fun scheduleNextFrame() {
            stopLoop()
            if (!visible || !animEnabled) return
            val frameDelayMs = WallpaperFramingMath.computeFrameDelayMs(
                normalIntensity = normalIntensity,
                powerSaveMode = powerSaveMode
            )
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
            cachedForegroundCutout?.let {
                if (!it.isRecycled) it.recycle()
            }
            cachedForegroundCutout = null
            loadedRenderKey = null
            capeMeshTemplate = null
        }

        private fun lockBestCanvas(holder: SurfaceHolder): Canvas? {
            if (hardwareCanvasSupported) {
                try {
                    return holder.lockHardwareCanvas()
                } catch (_: UnsupportedOperationException) {
                    hardwareCanvasSupported = false
                } catch (_: IllegalStateException) {
                    // Fall back safely to software canvas below
                } catch (_: IllegalArgumentException) {
                    return null
                }
            }
            return try {
                holder.lockCanvas()
            } catch (_: IllegalStateException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }

        private fun updateEyeFlickerAndSparks(dtSec: Float, imgScale: Float) {
            if (dtSec <= 0f) return

            if (eyeFlickerRemainingSec > 0f) {
                eyeFlickerRemainingSec = (eyeFlickerRemainingSec - dtSec).coerceAtLeast(0f)
            } else {
                eyeFlickerCooldownSec -= dtSec
                if (eyeFlickerCooldownSec <= 0f) {
                    eyeFlickerDurationSec = 0.18f + random.nextFloat() * 0.20f
                    eyeFlickerRemainingSec = eyeFlickerDurationSec
                    eyeFlickerCooldownSec = if (powerSaveMode) {
                        4.8f + random.nextFloat() * 3.5f
                    } else {
                        2.6f + random.nextFloat() * 3.4f
                    }
                    if (!powerSaveMode && random.nextFloat() < 0.65f) {
                        spawnEyeMicroSpark(imgScale)
                    }
                }
            }

            for (i in eyeSparks.indices) {
                val sp = eyeSparks[i]
                if (!sp.active) continue
                sp.ageSec += dtSec
                if (sp.ageSec >= sp.lifetimeSec) {
                    sp.active = false
                } else {
                    sp.offsetX += sp.vx * dtSec
                    sp.offsetY += sp.vy * dtSec
                    sp.vy += 28f * imgScale * dtSec
                }
            }
        }

        private fun spawnEyeMicroSpark(imgScale: Float) {
            for (i in eyeSparks.indices) {
                val sp = eyeSparks[i]
                if (!sp.active) {
                    sp.active = true
                    sp.ageSec = 0f
                    sp.lifetimeSec = 0.34f + random.nextFloat() * 0.24f
                    sp.originLeftEye = random.nextFloat() < 0.72f
                    sp.offsetX = 0f
                    sp.offsetY = 0f
                    sp.vx = (6f + random.nextFloat() * 20f) * (if (random.nextBoolean()) 1f else -0.6f) * imgScale
                    sp.vy = (-14f - random.nextFloat() * 18f) * imgScale
                    sp.radiusPx = (1.1f + random.nextFloat() * 0.9f) * imgScale
                    return
                }
            }
        }

        private fun drawFrame(advanceAnimation: Boolean) {
            val holder = surfaceHolder ?: return
            if (surfaceWidth <= 0 || surfaceHeight <= 0) return
            if (!holder.surface.isValid) return

            val nowMs = SystemClock.uptimeMillis()
            val dtSec = if (advanceAnimation && lastFrameUptimeMs > 0L) {
                WallpaperFramingMath.clampDeltaSeconds(nowMs - lastFrameUptimeMs)
            } else {
                0f
            }
            lastFrameUptimeMs = nowMs

            if (animEnabled && dtSec > 0f) {
                val radPerSec = when {
                    powerSaveMode -> 0.55
                    normalIntensity -> 1.35
                    else -> 0.85
                }
                phaseRad += radPerSec * dtSec
                if (phaseRad >= 2.0 * PI) phaseRad -= 2.0 * PI

                val breathRadPerSec = when {
                    powerSaveMode -> 0.80
                    normalIntensity -> 1.20
                    else -> 1.05
                }
                breathPhaseRad += breathRadPerSec * dtSec
                if (breathPhaseRad >= 2.0 * PI) breathPhaseRad -= 2.0 * PI
            }

            val isViolet = ThemeEngine.isVioletTheme(activeTheme)
            val bgColor = ThemeEngine.parseColorSafe(activeTheme.bgColorHex, Color.parseColor("#060A08"))

            var canvas: Canvas? = null
            try {
                canvas = lockBestCanvas(holder)
                if (canvas == null) return

                canvas.drawColor(bgColor)

                val bmp = cachedWallpaper
                val template = if (isViolet) null else capeMeshTemplate
                val isUserDoom = !isViolet && wallpaperChoice == WallpaperCatalog.ID_USER_CUSTOM && template != null
                val activeTransform = if (isUserDoom) template?.cropTransform else null
                val drawLeft = if (bmp != null && !bmp.isRecycled) {
                    val combinedX = WallpaperFramingMath.combineScrollAndTiltOffset(
                        scrollOffset = parallaxOffset,
                        hasLiveScroll = hasLiveScroll,
                        tiltNormalized = tiltX
                    )
                    WallpaperFramingMath.parallaxDrawLeft(
                        bitmapWidth = bmp.width,
                        viewportWidth = surfaceWidth,
                        parallaxEnabled = parallaxEnabled,
                        parallaxOffset = combinedX
                    )
                } else {
                    0f
                }
                val drawTop = if (bmp != null && !bmp.isRecycled) {
                    val verticalNorm = (0.5f + tiltY * 0.5f).coerceIn(0f, 1f)
                    WallpaperFramingMath.parallaxDrawTop(
                        bitmapHeight = bmp.height,
                        viewportHeight = surfaceHeight,
                        parallaxEnabled = parallaxEnabled,
                        verticalOffset = verticalNorm
                    )
                } else {
                    0f
                }

                var headBreathDy = 0f
                var handBreathDx = 0f
                var handBreathDy = 0f
                if (animEnabled && isUserDoom && template != null) {
                    val scaledW = template.cropTransform.scaledWidth
                    headBreathDy = CapeMeshMath.computeHeadBreathDy(
                        breathPhaseRad = breathPhaseRad,
                        scaledImageWidth = scaledW,
                        normalIntensity = normalIntensity,
                        powerSaveMode = powerSaveMode
                    )
                    handBreathDx = CapeMeshMath.computeHandHelmetBreathDx(
                        breathPhaseRad = breathPhaseRad,
                        scaledImageWidth = scaledW,
                        normalIntensity = normalIntensity,
                        powerSaveMode = powerSaveMode
                    )
                    handBreathDy = CapeMeshMath.computeHandHelmetBreathDy(
                        breathPhaseRad = breathPhaseRad,
                        scaledImageWidth = scaledW,
                        normalIntensity = normalIntensity,
                        powerSaveMode = powerSaveMode
                    )
                    updateEyeFlickerAndSparks(dtSec, template.cropTransform.scale)
                }

                // 1. Background wallpaper (cape wind + rigid breathing mesh ONLY for doom_emerald doom_user_custom)
                if (bmp != null && !bmp.isRecycled) {
                    if (animEnabled && isUserDoom && template != null) {
                        val ampPx = CapeMeshMath.amplitudePxForWidth(
                            bitmapWidth = bmp.width,
                            normalIntensity = normalIntensity,
                            powerSaveMode = powerSaveMode
                        )
                        CapeMeshMath.fillDisplacedMeshVerts(
                            template = template,
                            drawLeft = drawLeft,
                            phaseRad = phaseRad,
                            amplitudePx = ampPx,
                            outVerts = meshVerts,
                            headBreathDx = 0f,
                            headBreathDy = headBreathDy,
                            handBreathDx = handBreathDx,
                            handBreathDy = handBreathDy,
                            drawTop = drawTop
                        )
                        canvas.drawBitmapMesh(
                            bmp,
                            template.cols,
                            template.rows,
                            meshVerts,
                            0,
                            null,
                            0,
                            bitmapPaint
                        )
                    } else {
                        canvas.drawBitmap(bmp, drawLeft, drawTop, bitmapPaint)
                    }
                }

                // 2. Seamless vertical LinearGradient top contrast scrim (ZERO hard horizontal edge)
                if (topScrimBuiltHeight != surfaceHeight || topScrimBuiltThemeId != activeTheme.id) {
                    rebuildTopScrimShader(surfaceHeight)
                }
                canvas.drawRect(0f, 0f, surfaceWidth.toFloat(), surfaceHeight * 0.26f, topScrimPaint)

                if (isViolet) {
                    // Phantom Violet ambient electric violet & neon magenta halos + embers (NO Doom mesh/cutout)
                    ClockWidgetProvider.refreshIfMinuteChanged(applicationContext)
                    if (animEnabled) {
                        drawPhantomVioletHalos(canvas)
                        updateAndDrawParticles(canvas, dtSec, isViolet = true)
                    }
                } else {
                    // 3. Background atmospheric glow behind Doom's shoulders & sky drift
                    if (animEnabled) {
                        if (activeTransform != null) {
                            drawShoulderEmeraldBacklight(canvas, activeTransform, drawLeft, drawTop)
                        }
                        drawAtmosphericSkyDrift(canvas, activeTransform, drawLeft, drawTop)
                    }

                    // 4. REAL LOCK-SCREEN DEPTH CLOCK (giant sculpted Liquid Glass clock BEHIND Doom's hood!)
                    if (isUserDoom && depthClockEnabled && activeTransform != null) {
                        drawDepthClockBehindHood(canvas, activeTransform, drawLeft, drawTop, headBreathDy)
                    } else {
                        ClockWidgetProvider.refreshIfMinuteChanged(applicationContext)
                    }

                    // 5. Foreground atmospheric & image-locked effects above hood & depth clock
                    if (animEnabled) {
                        if (activeTransform != null) {
                            drawDoomHoodVisorGlint(canvas, activeTransform, drawLeft, drawTop, headBreathDy)
                            drawIronManHelmetEyeGlow(canvas, activeTransform, drawLeft, drawTop, handBreathDx, handBreathDy)
                        }
                        drawBattlefieldMist(canvas, activeTransform, drawLeft, drawTop)
                        updateAndDrawParticles(canvas, dtSec, isViolet = false)
                    }
                }
            } finally {
                if (canvas != null) {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (_: IllegalArgumentException) {
                        // Surface already released
                    } catch (_: IllegalStateException) {
                        // Surface state changed concurrently
                    }
                }
            }
        }

        private fun drawPhantomVioletHalos(canvas: Canvas) {
            val w = surfaceWidth.toFloat()
            val h = surfaceHeight.toFloat()
            val primaryAlpha = when {
                powerSaveMode -> 16
                normalIntensity -> 34
                else -> 24
            }
            val magentaAlpha = when {
                powerSaveMode -> 14
                normalIntensity -> 30
                else -> 20
            }
            val s1 = sin(phaseRad).toFloat()
            val c1 = cos(phaseRad).toFloat()
            val s2 = sin(phaseRad + 1.8).toFloat()

            drawMistEllipse(
                canvas = canvas,
                cx = w * (0.28f + 0.16f * s1),
                cy = h * (0.24f + 0.03f * c1),
                rx = w * 0.58f,
                ry = h * 0.16f,
                alpha = primaryAlpha,
                paint = violetHaloPrimaryPaint
            )
            drawMistEllipse(
                canvas = canvas,
                cx = w * (0.76f - 0.14f * c1),
                cy = h * (0.48f + 0.04f * s2),
                rx = w * 0.52f,
                ry = h * 0.15f,
                alpha = magentaAlpha,
                paint = violetHaloMagentaPaint
            )
            drawMistEllipse(
                canvas = canvas,
                cx = w * (0.50f + 0.12f * s2),
                cy = h * (0.78f - 0.02f * s1),
                rx = w * 0.66f,
                ry = h * 0.12f,
                alpha = primaryAlpha,
                paint = violetHaloPrimaryPaint
            )
        }

        private fun drawDepthClockBehindHood(
            canvas: Canvas,
            transform: WallpaperFramingMath.CropTransform,
            drawLeft: Float,
            drawTop: Float,
            headBreathDy: Float
        ) {
            val pageAlpha = WallpaperFramingMath.computeDynamicDepthClockPageAlpha(
                xOffset = currentPageOffset,
                selectedPageIndex = depthClockPageIndex,
                pageCount = detectedPageCount,
                hasLiveScroll = hasLiveScroll
            )
            if (pageAlpha <= 0.01f) {
                ClockWidgetProvider.refreshIfMinuteChanged(applicationContext)
                return
            }

            val clockBmp = ensureDepthClockBitmap(transform) ?: return
            if (clockBmp.isRecycled) return

            val anchorX = WallpaperFramingMath.mapImageXToScreen(0.50f, transform, drawLeft)
            val anchorY = WallpaperFramingMath.mapImageYToScreen(depthClockY, transform, drawTop)
            val left = anchorX - clockBmp.width * 0.5f
            val top = anchorY - clockBmp.height * 0.54f

            // Mask ONLY the clock pixels inside an offscreen layer bounded to the clock rect using
            // DST_OUT with doom_user_custom_fg.png — NEVER paste fg pixels onto the wallpaper and
            // NEVER clip across Doom's torso, guaranteeing 0% possible horizontal color/brightness seam!
            val saveCount = canvas.saveLayer(
                left,
                top,
                left + clockBmp.width.toFloat(),
                top + clockBmp.height.toFloat(),
                null
            )
            depthClockPaint.alpha = (255f * pageAlpha).roundToInt().coerceIn(0, 255)
            canvas.drawBitmap(clockBmp, left, top, depthClockPaint)

            val fg = cachedForegroundCutout
            if (fg != null && !fg.isRecycled) {
                canvas.drawBitmap(fg, drawLeft, drawTop + headBreathDy, depthMaskErasePaint)
            }
            canvas.restoreToCount(saveCount)
        }

        private fun drawShoulderEmeraldBacklight(
            canvas: Canvas,
            transform: WallpaperFramingMath.CropTransform,
            drawLeft: Float,
            drawTop: Float
        ) {
            val baseAlpha = when {
                powerSaveMode -> 13
                normalIntensity -> 28
                else -> 20
            }
            val breathPulse = 0.76f + 0.24f * (0.5f - 0.5f * cos(breathPhaseRad).toFloat())
            val cx = WallpaperFramingMath.mapImageXToScreen(
                CapeMeshMath.DOOM_SHOULDER_BACKLIGHT_U,
                transform,
                drawLeft
            )
            val cy = WallpaperFramingMath.mapImageYToScreen(
                CapeMeshMath.DOOM_SHOULDER_BACKLIGHT_V,
                transform,
                drawTop
            )
            val rx = WallpaperFramingMath.mapImageWidthToScreen(0.28f, transform)
            val ry = WallpaperFramingMath.mapImageHeightToScreen(0.155f, transform)

            drawMistEllipse(
                canvas = canvas,
                cx = cx,
                cy = cy,
                rx = rx,
                ry = ry,
                alpha = (baseAlpha * breathPulse).toInt(),
                paint = shoulderBacklightPaint
            )
        }

        private fun drawDoomHoodVisorGlint(
            canvas: Canvas,
            transform: WallpaperFramingMath.CropTransform,
            drawLeft: Float,
            drawTop: Float,
            headBreathDy: Float
        ) {
            val maxAlpha = when {
                powerSaveMode -> 22
                normalIntensity -> 42
                else -> 30
            }
            val shimmer = 0.52f + 0.48f * sin(breathPhaseRad + 0.45).toFloat()
            val alpha = (maxAlpha * shimmer).toInt()
            if (alpha <= 4) return

            val rightX = WallpaperFramingMath.mapImageXToScreen(
                CapeMeshMath.DOOM_VISOR_GLINT_RIGHT_U,
                transform,
                drawLeft
            )
            val rightY = WallpaperFramingMath.mapImageYToScreen(
                CapeMeshMath.DOOM_VISOR_GLINT_RIGHT_V,
                transform,
                drawTop
            ) + headBreathDy
            val glintRx = WallpaperFramingMath.mapImageWidthToScreen(0.011f, transform)
            val glintRy = WallpaperFramingMath.mapImageHeightToScreen(0.0085f, transform)

            drawMistEllipse(canvas, rightX, rightY, glintRx, glintRy, alpha, visorGlintPaint)

            val leftX = WallpaperFramingMath.mapImageXToScreen(
                CapeMeshMath.DOOM_VISOR_GLINT_LEFT_U,
                transform,
                drawLeft
            )
            val leftY = WallpaperFramingMath.mapImageYToScreen(
                CapeMeshMath.DOOM_VISOR_GLINT_LEFT_V,
                transform,
                drawTop
            ) + headBreathDy
            drawMistEllipse(canvas, leftX, leftY, glintRx * 0.78f, glintRy * 0.65f, (alpha * 0.52f).toInt(), visorGlintPaint)
        }

        private fun drawIronManHelmetEyeGlow(
            canvas: Canvas,
            transform: WallpaperFramingMath.CropTransform,
            drawLeft: Float,
            drawTop: Float,
            handBreathDx: Float,
            handBreathDy: Float
        ) {
            val baseIntensity = when {
                powerSaveMode -> 0.68f
                normalIntensity -> 1.00f
                else -> 0.84f
            }

            var power = 0.56f + 0.28f * sin(breathPhaseRad + 0.8).toFloat() +
                0.10f * sin(phaseRad * 2.0 + 0.3).toFloat()

            if (eyeFlickerRemainingSec > 0f && eyeFlickerDurationSec > 0f) {
                val t = 1f - (eyeFlickerRemainingSec / eyeFlickerDurationSec)
                val pulse = sin(t * PI * 3.0).toFloat()
                power = (power * (0.48f + 0.68f * abs(pulse))).coerceIn(0.12f, 1.15f)
            }

            val finalPower = (power * baseIntensity).coerceIn(0.10f, 1.15f)

            val leftCx = WallpaperFramingMath.mapImageXToScreen(
                CapeMeshMath.IRON_MAN_LEFT_EYE_U,
                transform,
                drawLeft
            ) + handBreathDx
            val leftCy = WallpaperFramingMath.mapImageYToScreen(
                CapeMeshMath.IRON_MAN_LEFT_EYE_V,
                transform,
                drawTop
            ) + handBreathDy
            val leftHalfW = WallpaperFramingMath.mapImageWidthToScreen(
                CapeMeshMath.IRON_MAN_LEFT_EYE_HALF_W_U,
                transform
            )

            drawEyeSlitGlow(canvas, leftCx, leftCy, leftHalfW, CapeMeshMath.IRON_MAN_LEFT_EYE_ANGLE_DEG, finalPower)

            val rightCx = WallpaperFramingMath.mapImageXToScreen(
                CapeMeshMath.IRON_MAN_RIGHT_EYE_U,
                transform,
                drawLeft
            ) + handBreathDx
            val rightCy = WallpaperFramingMath.mapImageYToScreen(
                CapeMeshMath.IRON_MAN_RIGHT_EYE_V,
                transform,
                drawTop
            ) + handBreathDy
            val rightHalfW = WallpaperFramingMath.mapImageWidthToScreen(
                CapeMeshMath.IRON_MAN_RIGHT_EYE_HALF_W_U,
                transform
            )

            drawEyeSlitGlow(canvas, rightCx, rightCy, rightHalfW, CapeMeshMath.IRON_MAN_RIGHT_EYE_ANGLE_DEG, finalPower * 0.92f)

            for (i in eyeSparks.indices) {
                val sp = eyeSparks[i]
                if (!sp.active) continue
                val lifeFrac = (1f - sp.ageSec / sp.lifetimeSec).coerceIn(0f, 1f)
                val alpha = (210f * lifeFrac * lifeFrac).toInt().coerceIn(0, 220)
                if (alpha <= 6) continue

                val sx = (if (sp.originLeftEye) leftCx else rightCx) + sp.offsetX
                val sy = (if (sp.originLeftEye) leftCy else rightCy) + sp.offsetY

                eyeSparkPaint.color = Color.argb((alpha * 0.42f).toInt(), 16, 224, 104)
                canvas.drawCircle(sx, sy, sp.radiusPx * 2.4f, eyeSparkPaint)

                eyeSparkPaint.color = Color.argb(alpha, 232, 255, 244)
                canvas.drawCircle(sx, sy, sp.radiusPx, eyeSparkPaint)
            }
        }

        private fun drawEyeSlitGlow(
            canvas: Canvas,
            cx: Float,
            cy: Float,
            halfWidth: Float,
            angleDeg: Float,
            power: Float
        ) {
            if (halfWidth <= 0.5f) return

            val glowAlpha = (145f * power).toInt().coerceIn(0, 190)
            eyeGlowPaint.alpha = glowAlpha
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(angleDeg)
            canvas.scale(halfWidth * 2.35f, halfWidth * 0.95f)
            canvas.drawCircle(0f, 0f, 1f, eyeGlowPaint)
            canvas.restore()

            val coreAlpha = (215f * power).toInt().coerceIn(0, 235)
            eyeCorePaint.color = Color.argb(coreAlpha, 228, 255, 242)
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(angleDeg)
            val halfThickness = (halfWidth * 0.21f).coerceAtLeast(1.1f)
            canvas.drawOval(-halfWidth, -halfThickness, halfWidth, halfThickness, eyeCorePaint)
            canvas.restore()
        }

        private fun drawAtmosphericSkyDrift(
            canvas: Canvas,
            transform: WallpaperFramingMath.CropTransform?,
            drawLeft: Float,
            drawTop: Float
        ) {
            val baseAlpha = when {
                powerSaveMode -> 11
                normalIntensity -> 22
                else -> 15
            }

            val drift1 = sin(phaseRad).toFloat()
            val drift2 = cos(phaseRad + 1.1).toFloat()

            val cx1: Float
            val cy1: Float
            val rx1: Float
            val ry1: Float
            val cx2: Float
            val cy2: Float
            val rx2: Float
            val ry2: Float

            if (transform != null) {
                cx1 = WallpaperFramingMath.mapImageXToScreen(0.28f + 0.16f * drift1, transform, drawLeft)
                cy1 = WallpaperFramingMath.mapImageYToScreen(0.12f + 0.02f * drift2, transform, drawTop)
                rx1 = WallpaperFramingMath.mapImageWidthToScreen(0.62f, transform)
                ry1 = WallpaperFramingMath.mapImageHeightToScreen(0.13f, transform)

                cx2 = WallpaperFramingMath.mapImageXToScreen(0.74f - 0.15f * drift2, transform, drawLeft)
                cy2 = WallpaperFramingMath.mapImageYToScreen(0.19f - 0.02f * drift1, transform, drawTop)
                rx2 = WallpaperFramingMath.mapImageWidthToScreen(0.56f, transform)
                ry2 = WallpaperFramingMath.mapImageHeightToScreen(0.11f, transform)
            } else {
                val w = surfaceWidth.toFloat()
                val h = surfaceHeight.toFloat()
                cx1 = w * (0.28f + 0.16f * drift1)
                cy1 = h * (0.12f + 0.02f * drift2)
                rx1 = w * 0.62f
                ry1 = h * 0.13f

                cx2 = w * (0.74f - 0.15f * drift2)
                cy2 = h * (0.19f - 0.02f * drift1)
                rx2 = w * 0.56f
                ry2 = h * 0.11f
            }

            drawMistEllipse(canvas, cx1, cy1, rx1, ry1, baseAlpha, skyDriftPaint)
            drawMistEllipse(canvas, cx2, cy2, rx2, ry2, (baseAlpha * 0.85f).toInt(), skyDriftPaint)
        }

        private fun drawBattlefieldMist(
            canvas: Canvas,
            transform: WallpaperFramingMath.CropTransform?,
            drawLeft: Float,
            drawTop: Float
        ) {
            val lightAlpha = when {
                powerSaveMode -> 15
                normalIntensity -> 32
                else -> 22
            }
            val deepAlpha = when {
                powerSaveMode -> 12
                normalIntensity -> 26
                else -> 18
            }

            val s1 = sin(phaseRad).toFloat()
            val c1 = cos(phaseRad).toFloat()
            val s2 = sin(phaseRad + 2.094).toFloat()
            val c2 = cos(phaseRad + 1.047).toFloat()

            if (transform != null) {
                drawMistEllipse(
                    canvas,
                    WallpaperFramingMath.mapImageXToScreen(0.22f + 0.18f * s1, transform, drawLeft),
                    WallpaperFramingMath.mapImageYToScreen(0.73f + 0.014f * c1, transform, drawTop),
                    WallpaperFramingMath.mapImageWidthToScreen(0.60f, transform),
                    WallpaperFramingMath.mapImageHeightToScreen(0.095f, transform),
                    lightAlpha,
                    groundMistLightPaint
                )
                drawMistEllipse(
                    canvas,
                    WallpaperFramingMath.mapImageXToScreen(0.78f - 0.17f * c1, transform, drawLeft),
                    WallpaperFramingMath.mapImageYToScreen(0.77f + 0.014f * s2, transform, drawTop),
                    WallpaperFramingMath.mapImageWidthToScreen(0.58f, transform),
                    WallpaperFramingMath.mapImageHeightToScreen(0.090f, transform),
                    (lightAlpha * 0.92f).toInt(),
                    groundMistLightPaint
                )
                drawMistEllipse(
                    canvas,
                    WallpaperFramingMath.mapImageXToScreen(0.52f + 0.15f * s2, transform, drawLeft),
                    WallpaperFramingMath.mapImageYToScreen(0.83f - 0.010f * s1, transform, drawTop),
                    WallpaperFramingMath.mapImageWidthToScreen(0.72f, transform),
                    WallpaperFramingMath.mapImageHeightToScreen(0.082f, transform),
                    deepAlpha,
                    groundMistDeepPaint
                )
                drawMistEllipse(
                    canvas,
                    WallpaperFramingMath.mapImageXToScreen(0.66f + 0.16f * c2, transform, drawLeft),
                    WallpaperFramingMath.mapImageYToScreen(0.70f + 0.012f * s1, transform, drawTop),
                    WallpaperFramingMath.mapImageWidthToScreen(0.46f, transform),
                    WallpaperFramingMath.mapImageHeightToScreen(0.068f, transform),
                    (lightAlpha * 0.72f).toInt(),
                    groundMistLightPaint
                )
            } else {
                val w = surfaceWidth.toFloat()
                val h = surfaceHeight.toFloat()
                drawMistEllipse(canvas, w * (0.24f + 0.18f * s1), h * (0.74f + 0.015f * c1), w * 0.58f, h * 0.10f, lightAlpha, groundMistLightPaint)
                drawMistEllipse(canvas, w * (0.78f - 0.16f * c1), h * (0.79f + 0.015f * s2), w * 0.56f, h * 0.095f, (lightAlpha * 0.92f).toInt(), groundMistLightPaint)
                drawMistEllipse(canvas, w * (0.50f + 0.14f * s2), h * (0.83f - 0.012f * s1), w * 0.68f, h * 0.085f, deepAlpha, groundMistDeepPaint)
            }
        }

        private fun drawMistEllipse(
            canvas: Canvas,
            cx: Float,
            cy: Float,
            rx: Float,
            ry: Float,
            alpha: Int,
            paint: Paint
        ) {
            if (alpha <= 0 || rx <= 0f || ry <= 0f) return
            paint.alpha = alpha.coerceIn(0, 255)
            canvas.save()
            canvas.translate(cx, cy)
            canvas.scale(rx, ry)
            canvas.drawCircle(0f, 0f, 1f, paint)
            canvas.restore()
        }

        private fun updateAndDrawParticles(canvas: Canvas, dtSec: Float, isViolet: Boolean) {
            val h = surfaceHeight.toFloat()
            val w = surfaceWidth.toFloat()

            for (i in particles.indices) {
                val p = particles[i]
                if (dtSec > 0f) {
                    p.y -= p.speedYPxPerSec * dtSec
                    p.driftPhase += 1.45f * dtSec
                    p.x += (p.windXPxPerSec + cos(p.driftPhase.toDouble()).toFloat() * p.driftAmpPxPerSec) * dtSec
                    if (p.isAsh) {
                        p.rotationDeg += p.spinDegPerSec * dtSec
                        if (p.rotationDeg >= 360f) p.rotationDeg -= 360f
                        if (p.rotationDeg < 0f) p.rotationDeg += 360f
                    }

                    val minY = if (p.isAsh) h * 0.34f else -20f
                    if (p.y < minY || p.x < -30f || p.x > w + 30f) {
                        resetParticle(p, randomY = false)
                        continue
                    }
                }

                if (p.isAsh && !isViolet) {
                    val norm = ((p.y - h * 0.34f) / (h * 0.58f)).coerceIn(0f, 1f)
                    val fadeAlpha = (p.alpha * sin(norm * PI).toFloat()).toInt().coerceIn(0, 210)
                    if (fadeAlpha <= 4) continue

                    ashPaint.color = if (p.vivid) {
                        Color.argb(fadeAlpha, 14, 24, 18)
                    } else {
                        Color.argb(fadeAlpha, 28, 42, 32)
                    }
                    canvas.save()
                    canvas.translate(p.x, p.y)
                    canvas.rotate(p.rotationDeg)
                    canvas.drawRect(-p.halfW, -p.halfH, p.halfW, p.halfH, ashPaint)
                    canvas.restore()
                } else {
                    val heightRatio = (p.y / h).coerceIn(0f, 1f)
                    val fadeAlpha = (p.alpha * sin(heightRatio * PI).toFloat()).toInt().coerceIn(0, 225)
                    if (fadeAlpha <= 4) continue

                    val r: Int
                    val g: Int
                    val b: Int
                    val coreR: Int
                    val coreG: Int
                    val coreB: Int
                    if (isViolet) {
                        r = if (p.vivid) 224 else 168
                        g = if (p.vivid) 64 else 85
                        b = if (p.vivid) 251 else 247
                        coreR = if (p.vivid) 250 else r
                        coreG = if (p.vivid) 220 else g
                        coreB = if (p.vivid) 255 else b
                    } else {
                        r = if (p.vivid) 36 else 0
                        g = if (p.vivid) 236 else 200
                        b = if (p.vivid) 124 else 83
                        coreR = if (p.vivid) 208 else r
                        coreG = if (p.vivid) 255 else g
                        coreB = if (p.vivid) 228 else b
                    }

                    emberGlowPaint.color = Color.argb((fadeAlpha * 0.34f).toInt(), r, g, b)
                    canvas.drawCircle(p.x, p.y, p.halfW * 2.6f, emberGlowPaint)

                    emberCorePaint.color = Color.argb(fadeAlpha, coreR, coreG, coreB)
                    canvas.drawCircle(p.x, p.y, p.halfW, emberCorePaint)
                }
            }
        }
    }
}
