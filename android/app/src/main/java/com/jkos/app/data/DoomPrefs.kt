package com.jkos.app.data

import android.content.Context
import android.content.SharedPreferences
import com.jkos.app.wallpaper.WallpaperCatalog
import com.jkos.app.wallpaper.WallpaperFramingMath
import com.jkos.app.widget.LiquidGlassClockSpec

/**
 * Centralized SharedPreferences storage for jkOS (multi-theme Liquid Glass companion).
 * Keeps active theme selection, live wallpaper framing & depth clock settings,
 * Open-Meteo weather cache, per-widget photo state, and icon style/binding preferences.
 */
object DoomPrefs {
    const val PREFS_NAME = "jkos_prefs"

    const val KEY_ACTIVE_THEME = "active_theme_id"
    const val KEY_ANIM_ENABLED = "wallpaper_anim_enabled"
    const val KEY_ANIM_INTENSITY = "wallpaper_anim_intensity"
    const val KEY_WALLPAPER_CHOICE = "wallpaper_choice"
    const val KEY_WALLPAPER_CUSTOM_PATH = "wallpaper_custom_path"
    const val KEY_WALLPAPER_CUSTOM_UPDATED_MS = "wallpaper_custom_updated_ms"
    const val KEY_WALLPAPER_ZOOM = "wallpaper_zoom"
    const val KEY_WALLPAPER_PAN_X = "wallpaper_pan_x"
    const val KEY_WALLPAPER_PARALLAX_ENABLED = "wallpaper_parallax_enabled"
    const val KEY_DEPTH_CLOCK_ENABLED = "wallpaper_depth_clock_enabled"
    const val KEY_DEPTH_CLOCK_Y = "wallpaper_depth_clock_y"
    const val KEY_DEPTH_CLOCK_PAGE = "wallpaper_depth_clock_page"
    const val KEY_DEPTH_CLOCK_PAGE_INDEX = "wallpaper_depth_clock_page_index"
    const val KEY_DETECTED_PAGE_COUNT = "wallpaper_detected_page_count"
    const val KEY_LAUNCHER_SUPPORTS_SCROLL = "wallpaper_launcher_supports_scroll"
    const val PAGE_INDEX_ALL = WallpaperFramingMath.DEPTH_CLOCK_PAGE_ALL_INDEX
    const val PAGE_LEFT = WallpaperFramingMath.DEPTH_CLOCK_PAGE_LEFT
    const val PAGE_CENTER = WallpaperFramingMath.DEPTH_CLOCK_PAGE_CENTER
    const val PAGE_RIGHT = WallpaperFramingMath.DEPTH_CLOCK_PAGE_RIGHT
    const val PAGE_ALL = WallpaperFramingMath.DEPTH_CLOCK_PAGE_ALL
    const val INTENSITY_ECO = "eco"
    const val INTENSITY_NORMAL = "normal"

    private const val KEY_WEATHER_CITY = "weather_city"
    private const val KEY_WEATHER_LAT = "weather_lat"
    private const val KEY_WEATHER_LON = "weather_lon"
    private const val KEY_WEATHER_TEMP = "weather_temp"
    private const val KEY_WEATHER_APPARENT = "weather_apparent"
    private const val KEY_WEATHER_MIN = "weather_min"
    private const val KEY_WEATHER_MAX = "weather_max"
    private const val KEY_WEATHER_HUMIDITY = "weather_humidity"
    private const val KEY_WEATHER_WIND = "weather_wind"
    private const val KEY_WEATHER_CODE = "weather_code"
    private const val KEY_WEATHER_UPDATED_MS = "weather_updated_ms"
    private const val KEY_WEATHER_LAST_ATTEMPT_MS = "weather_last_attempt_ms"
    private const val KEY_WEATHER_HAS_CACHE = "weather_has_cache"

    private const val KEY_PHOTO_CUSTOM_PATHS = "photo_custom_paths"
    private const val KEY_PHOTO_USE_BUILTIN = "photo_use_builtin"
    private const val KEY_PHOTO_INDEX = "photo_current_index"

    const val KEY_ICON_STYLE = "icon_style"
    const val ICON_STYLE_FAITHFUL = "faithful"
    const val ICON_STYLE_CLASSIC = "classic"

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // --- Active Theme ---

    fun getActiveThemeId(context: Context): String =
        prefs(context).getString(KEY_ACTIVE_THEME, "doom_emerald") ?: "doom_emerald"

    fun setActiveThemeId(context: Context, themeId: String) {
        prefs(context).edit().putString(KEY_ACTIVE_THEME, themeId).apply()
    }

    // --- Live Wallpaper ---

    fun isAnimationEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ANIM_ENABLED, true)

    fun setAnimationEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ANIM_ENABLED, enabled).apply()
    }

    fun getAnimationIntensity(context: Context): String =
        prefs(context).getString(KEY_ANIM_INTENSITY, INTENSITY_ECO) ?: INTENSITY_ECO

    fun setAnimationIntensity(context: Context, intensity: String) {
        val normalized = if (intensity == INTENSITY_NORMAL) INTENSITY_NORMAL else INTENSITY_ECO
        prefs(context).edit().putString(KEY_ANIM_INTENSITY, normalized).apply()
    }

    fun getWallpaperChoice(context: Context): String {
        val stored = prefs(context).getString(KEY_WALLPAPER_CHOICE, WallpaperCatalog.DEFAULT_WALLPAPER_ID)
        return if (stored != null && WallpaperCatalog.isValidChoice(stored)) {
            stored
        } else {
            WallpaperCatalog.DEFAULT_WALLPAPER_ID
        }
    }

    fun setWallpaperChoice(context: Context, choiceId: String) {
        val normalized = if (WallpaperCatalog.isValidChoice(choiceId)) {
            choiceId
        } else {
            WallpaperCatalog.DEFAULT_WALLPAPER_ID
        }
        prefs(context).edit().putString(KEY_WALLPAPER_CHOICE, normalized).apply()
    }

    fun getCustomWallpaperPath(context: Context): String? =
        prefs(context).getString(KEY_WALLPAPER_CUSTOM_PATH, null)?.takeIf { it.isNotBlank() }

    fun getCustomWallpaperUpdatedMs(context: Context): Long =
        prefs(context).getLong(KEY_WALLPAPER_CUSTOM_UPDATED_MS, 0L)

    fun setCustomWallpaperPath(context: Context, path: String, updatedAtMs: Long = System.currentTimeMillis()) {
        prefs(context).edit()
            .putString(KEY_WALLPAPER_CUSTOM_PATH, path)
            .putLong(KEY_WALLPAPER_CUSTOM_UPDATED_MS, updatedAtMs)
            .putString(KEY_WALLPAPER_CHOICE, WallpaperCatalog.ID_CUSTOM)
            .apply()
    }

    fun getWallpaperZoom(context: Context): Float =
        WallpaperFramingMath.clampZoom(
            prefs(context).getFloat(KEY_WALLPAPER_ZOOM, WallpaperFramingMath.DEFAULT_ZOOM)
        )

    fun setWallpaperZoom(context: Context, zoom: Float) {
        prefs(context).edit()
            .putFloat(KEY_WALLPAPER_ZOOM, WallpaperFramingMath.clampZoom(zoom))
            .apply()
    }

    fun getWallpaperPanX(context: Context): Float =
        WallpaperFramingMath.clampPanX(
            prefs(context).getFloat(KEY_WALLPAPER_PAN_X, WallpaperFramingMath.DEFAULT_PAN_X)
        )

    fun setWallpaperPanX(context: Context, panX: Float) {
        prefs(context).edit()
            .putFloat(KEY_WALLPAPER_PAN_X, WallpaperFramingMath.clampPanX(panX))
            .apply()
    }

    fun isWallpaperParallaxEnabled(context: Context): Boolean =
        prefs(context).getBoolean(
            KEY_WALLPAPER_PARALLAX_ENABLED,
            WallpaperFramingMath.DEFAULT_PARALLAX_ENABLED
        )

    fun setWallpaperParallaxEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_WALLPAPER_PARALLAX_ENABLED, enabled).apply()
    }

    fun isDepthClockEnabled(context: Context): Boolean =
        prefs(context).getBoolean(
            KEY_DEPTH_CLOCK_ENABLED,
            LiquidGlassClockSpec.DEFAULT_DEPTH_CLOCK_ENABLED
        )

    fun setDepthClockEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_DEPTH_CLOCK_ENABLED, enabled).apply()
    }

    fun getDepthClockY(context: Context): Float =
        LiquidGlassClockSpec.clampDepthClockY(
            prefs(context).getFloat(
                KEY_DEPTH_CLOCK_Y,
                LiquidGlassClockSpec.DEFAULT_DEPTH_CLOCK_Y
            )
        )

    fun setDepthClockY(context: Context, y: Float) {
        prefs(context).edit()
            .putFloat(KEY_DEPTH_CLOCK_Y, LiquidGlassClockSpec.clampDepthClockY(y))
            .apply()
    }

    fun getDepthClockPage(context: Context): String =
        WallpaperFramingMath.normalizeDepthClockPage(
            prefs(context).getString(KEY_DEPTH_CLOCK_PAGE, PAGE_CENTER)
        )

    fun setDepthClockPage(context: Context, pageMode: String) {
        prefs(context).edit()
            .putString(KEY_DEPTH_CLOCK_PAGE, WallpaperFramingMath.normalizeDepthClockPage(pageMode))
            .apply()
    }

    fun getDepthClockPageIndex(context: Context): Int =
        prefs(context).getInt(KEY_DEPTH_CLOCK_PAGE_INDEX, PAGE_INDEX_ALL)

    fun setDepthClockPageIndex(context: Context, pageIndex: Int) {
        val normalized = if (pageIndex < 0) PAGE_INDEX_ALL else pageIndex.coerceIn(0, WallpaperFramingMath.MAX_DETECTED_PAGES - 1)
        prefs(context).edit().putInt(KEY_DEPTH_CLOCK_PAGE_INDEX, normalized).apply()
    }

    fun getDetectedPageCount(context: Context): Int =
        prefs(context).getInt(KEY_DETECTED_PAGE_COUNT, 0)

    fun setDetectedPageCount(context: Context, pageCount: Int) {
        prefs(context).edit().putInt(KEY_DETECTED_PAGE_COUNT, pageCount.coerceIn(0, WallpaperFramingMath.MAX_DETECTED_PAGES)).apply()
    }

    fun isLauncherSupportsScroll(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LAUNCHER_SUPPORTS_SCROLL, false)

    fun setLauncherSupportsScroll(context: Context, supported: Boolean) {
        prefs(context).edit().putBoolean(KEY_LAUNCHER_SUPPORTS_SCROLL, supported).apply()
    }

    // --- Weather City & Cache (Open-Meteo) ---

    data class WeatherLocation(
        val cityName: String,
        val latitude: Double,
        val longitude: Double
    )

    fun getWeatherLocation(context: Context): WeatherLocation {
        val p = prefs(context)
        val city = p.getString(KEY_WEATHER_CITY, "Paris") ?: "Paris"
        val lat = java.lang.Double.longBitsToDouble(
            p.getLong(KEY_WEATHER_LAT, java.lang.Double.doubleToRawLongBits(48.8566))
        )
        val lon = java.lang.Double.longBitsToDouble(
            p.getLong(KEY_WEATHER_LON, java.lang.Double.doubleToRawLongBits(2.3522))
        )
        return WeatherLocation(city, lat, lon)
    }

    fun setWeatherLocation(context: Context, cityName: String, latitude: Double, longitude: Double) {
        prefs(context).edit()
            .putString(KEY_WEATHER_CITY, cityName)
            .putLong(KEY_WEATHER_LAT, java.lang.Double.doubleToRawLongBits(latitude))
            .putLong(KEY_WEATHER_LON, java.lang.Double.doubleToRawLongBits(longitude))
            .apply()
    }

    fun saveWeatherCache(context: Context, forecast: WeatherForecast, updatedAtMs: Long) {
        prefs(context).edit()
            .putBoolean(KEY_WEATHER_HAS_CACHE, true)
            .putFloat(KEY_WEATHER_TEMP, forecast.temperatureC.toFloat())
            .putFloat(KEY_WEATHER_APPARENT, forecast.apparentTemperatureC.toFloat())
            .putFloat(KEY_WEATHER_MIN, forecast.tempMinC.toFloat())
            .putFloat(KEY_WEATHER_MAX, forecast.tempMaxC.toFloat())
            .putInt(KEY_WEATHER_HUMIDITY, forecast.humidityPercent)
            .putFloat(KEY_WEATHER_WIND, forecast.windSpeedKmh.toFloat())
            .putInt(KEY_WEATHER_CODE, forecast.weatherCode)
            .putLong(KEY_WEATHER_UPDATED_MS, updatedAtMs)
            .apply()
    }

    fun getCachedWeather(context: Context): Pair<WeatherForecast, Long>? {
        val p = prefs(context)
        if (!p.getBoolean(KEY_WEATHER_HAS_CACHE, false)) return null
        val forecast = WeatherForecast(
            temperatureC = p.getFloat(KEY_WEATHER_TEMP, 0f).toDouble(),
            apparentTemperatureC = p.getFloat(KEY_WEATHER_APPARENT, 0f).toDouble(),
            tempMinC = p.getFloat(KEY_WEATHER_MIN, 0f).toDouble(),
            tempMaxC = p.getFloat(KEY_WEATHER_MAX, 0f).toDouble(),
            humidityPercent = p.getInt(KEY_WEATHER_HUMIDITY, 0),
            windSpeedKmh = p.getFloat(KEY_WEATHER_WIND, 0f).toDouble(),
            weatherCode = p.getInt(KEY_WEATHER_CODE, 0)
        )
        val updatedAt = p.getLong(KEY_WEATHER_UPDATED_MS, 0L)
        return forecast to updatedAt
    }

    fun getLastWeatherAttemptMs(context: Context): Long =
        prefs(context).getLong(KEY_WEATHER_LAST_ATTEMPT_MS, 0L)

    fun setLastWeatherAttemptMs(context: Context, timestampMs: Long) {
        prefs(context).edit().putLong(KEY_WEATHER_LAST_ATTEMPT_MS, timestampMs).apply()
    }

    // --- Photo Widget ---

    fun getCustomPhotoPaths(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_PHOTO_CUSTOM_PATHS, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split("\n").filter { it.isNotBlank() }
    }

    fun setCustomPhotoPaths(context: Context, paths: List<String>) {
        prefs(context).edit()
            .putString(KEY_PHOTO_CUSTOM_PATHS, paths.joinToString("\n"))
            .apply()
    }

    fun isUseBuiltInVisuals(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PHOTO_USE_BUILTIN, true)

    fun setUseBuiltInVisuals(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PHOTO_USE_BUILTIN, enabled).apply()
    }

    fun getCurrentPhotoIndex(context: Context): Int =
        prefs(context).getInt(KEY_PHOTO_INDEX, 0)

    fun setCurrentPhotoIndex(context: Context, index: Int) {
        prefs(context).edit().putInt(KEY_PHOTO_INDEX, index).apply()
    }

    fun photoWidgetStore(context: Context): PhotoWidgetKeyValueStore {
        val sp = prefs(context)
        return object : PhotoWidgetKeyValueStore {
            override fun contains(key: String): Boolean = sp.contains(key)
            override fun getInt(key: String, defaultValue: Int): Int = sp.getInt(key, defaultValue)
            override fun putInt(key: String, value: Int) {
                sp.edit().putInt(key, value).apply()
            }
            override fun getBoolean(key: String, defaultValue: Boolean): Boolean = sp.getBoolean(key, defaultValue)
            override fun putBoolean(key: String, value: Boolean) {
                sp.edit().putBoolean(key, value).apply()
            }
            override fun remove(key: String) {
                sp.edit().remove(key).apply()
            }
        }
    }

    fun getWidgetPhotoIndex(context: Context, appWidgetId: Int, poolSize: Int): Int =
        PhotoWidgetState.resolvePhotoIndex(
            store = photoWidgetStore(context),
            appWidgetId = appWidgetId,
            legacyGlobalIndex = getCurrentPhotoIndex(context),
            poolSize = poolSize
        )

    fun setWidgetPhotoIndex(context: Context, appWidgetId: Int, index: Int, poolSize: Int) {
        PhotoWidgetState.setPhotoIndex(
            store = photoWidgetStore(context),
            appWidgetId = appWidgetId,
            index = index,
            poolSize = poolSize
        )
    }

    fun isWidgetPhotoLocked(context: Context, appWidgetId: Int): Boolean =
        PhotoWidgetState.isPhotoLocked(photoWidgetStore(context), appWidgetId)

    fun setWidgetPhotoLocked(context: Context, appWidgetId: Int, locked: Boolean) {
        PhotoWidgetState.setPhotoLocked(photoWidgetStore(context), appWidgetId, locked)
    }

    fun cycleWidgetPhoto(context: Context, appWidgetId: Int, poolSize: Int): Boolean =
        PhotoWidgetState.cycleWidgetPhoto(
            store = photoWidgetStore(context),
            appWidgetId = appWidgetId,
            legacyGlobalIndex = getCurrentPhotoIndex(context),
            poolSize = poolSize
        )

    fun clearWidgetPhotoPrefs(context: Context, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val editor = prefs(context).edit()
        for (id in appWidgetIds) {
            editor.remove(PhotoWidgetState.photoIndexKey(id))
            editor.remove(PhotoWidgetState.photoLockedKey(id))
        }
        editor.apply()
    }

    // --- Custom Icon Package Bindings & Icon Style ---

    fun getIconStyle(context: Context): String {
        val stored = prefs(context).getString(KEY_ICON_STYLE, ICON_STYLE_FAITHFUL)
        return if (stored == ICON_STYLE_CLASSIC) ICON_STYLE_CLASSIC else ICON_STYLE_FAITHFUL
    }

    fun setIconStyle(context: Context, style: String) {
        val normalized = if (style == ICON_STYLE_CLASSIC) ICON_STYLE_CLASSIC else ICON_STYLE_FAITHFUL
        prefs(context).edit().putString(KEY_ICON_STYLE, normalized).apply()
    }

    fun isFaithfulIconStyle(context: Context): Boolean =
        getIconStyle(context) == ICON_STYLE_FAITHFUL

    fun getCustomIconPackage(context: Context, iconId: String): String? =
        prefs(context).getString("icon_pkg_override_$iconId", null)

    fun setCustomIconPackage(context: Context, iconId: String, packageName: String) {
        prefs(context).edit().putString("icon_pkg_override_$iconId", packageName).apply()
    }
}
