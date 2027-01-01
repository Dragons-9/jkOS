package com.jkos.app.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Centralized SharedPreferences storage for jkOS (multi-theme Liquid Glass launcher companion).
 * Keeps active theme selection, live wallpaper settings, Open-Meteo weather cache,
 * photo widget state, and Gemini local manual counter lightweight and zero-dependency.
 */
object DoomPrefs {
    const val PREFS_NAME = "jkos_prefs"

    const val KEY_ACTIVE_THEME = "active_theme_id"
    const val KEY_ANIM_ENABLED = "wallpaper_anim_enabled"
    const val KEY_ANIM_INTENSITY = "wallpaper_anim_intensity"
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

    private const val KEY_GEMINI_USED = "gemini_used_count"
    private const val KEY_GEMINI_LIMIT = "gemini_daily_limit"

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

    // --- Gemini Local Manual Quota Counter ---

    fun getGeminiUsedCount(context: Context): Int =
        prefs(context).getInt(KEY_GEMINI_USED, 0)

    fun getGeminiDailyLimit(context: Context): Int =
        prefs(context).getInt(KEY_GEMINI_LIMIT, 50)

    fun setGeminiUsedCount(context: Context, count: Int) {
        prefs(context).edit().putInt(KEY_GEMINI_USED, count.coerceAtLeast(0)).apply()
    }

    // --- Custom Icon Package Bindings ---

    fun getCustomIconPackage(context: Context, iconId: String): String? =
        prefs(context).getString("icon_pkg_override_$iconId", null)

    fun setCustomIconPackage(context: Context, iconId: String, packageName: String) {
        prefs(context).edit().putString("icon_pkg_override_$iconId", packageName).apply()
    }
}
