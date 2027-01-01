package com.jkos.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.jkos.app.R
import com.jkos.app.data.DoomPrefs
import com.jkos.app.data.OpenMeteoClient
import com.jkos.app.data.WidgetStateHelper
import com.jkos.app.theme.ThemeEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * 4x2 Real Weather Widget powered by the 100% free Open-Meteo HTTPS API (zero API key).
 * - Displays cached SharedPreferences data instantaneously.
 * - Tap-to-refresh routed via non-exported [WidgetActionReceiver] with 60s cooldown (SEC-02).
 * - Battery-safe auto-refresh on home wake via [refreshIfStaleOnWake] (30m Normal / 60m Éco,
 *   5m minimum attempt gap, zero background service or wake locks).
 */
class WeatherWidgetProvider : AppWidgetProvider() {

    companion object {
        private val executor = Executors.newSingleThreadExecutor()

        /**
         * Immediate forced refresh invoked from MainActivity right after the user selects a new city.
         */
        fun requestImmediateRefresh(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, WeatherWidgetProvider::class.java))
            if (ids.isEmpty()) return
            renderCached(appContext, manager, ids)
            fetchAndUpdateAsync(appContext, ids, pendingResult = null, force = true)
        }

        /**
         * Invoked from non-exported [WidgetActionReceiver] when the user taps the weather widget.
         * Enforces a 60s cooldown so Open-Meteo is never spammed.
         */
        internal fun handleManualRefresh(
            context: Context,
            pendingResult: BroadcastReceiver.PendingResult
        ) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, WeatherWidgetProvider::class.java))
            if (ids.isEmpty()) {
                pendingResult.finish()
                return
            }
            renderCached(appContext, manager, ids)
            val now = System.currentTimeMillis()
            val lastAttempt = DoomPrefs.getLastWeatherAttemptMs(appContext)
            if (!WidgetStateHelper.canManualRefreshWeather(now, lastAttempt)) {
                pendingResult.finish()
                return
            }
            fetchAndUpdateAsync(appContext, ids, pendingResult = pendingResult, force = true)
        }

        /**
         * Ultra-battery-friendly auto-refresh hooked into `DoomLiveWallpaperService.onVisibilityChanged(true)`.
         * Does nothing if no weather widget is placed, or if cache is still fresh
         * (< 30 min in Normal mode, < 60 min in Éco mode) or last attempt was < 5 min ago.
         */
        fun refreshIfStaleOnWake(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, WeatherWidgetProvider::class.java))
            if (ids.isEmpty()) return

            val now = System.currentTimeMillis()
            val lastSuccessMs = DoomPrefs.getCachedWeather(appContext)?.second ?: 0L
            val lastAttemptMs = DoomPrefs.getLastWeatherAttemptMs(appContext)
            val isNormal = DoomPrefs.getAnimationIntensity(appContext) == DoomPrefs.INTENSITY_NORMAL

            if (!WidgetStateHelper.shouldAutoRefreshWeather(now, lastSuccessMs, lastAttemptMs, isNormal)) {
                return
            }
            fetchAndUpdateAsync(appContext, ids, pendingResult = null, force = true)
        }

        fun refreshCachedDisplay(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, WeatherWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                renderCached(appContext, manager, ids)
            }
        }

        fun renderCached(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
            val location = DoomPrefs.getWeatherLocation(context)
            val cached = DoomPrefs.getCachedWeather(context)
            val theme = ThemeEngine.getActiveTheme(context)
            val accentVivid = ThemeEngine.parseColorSafe(theme.accentVividHex, 0xFF10E068.toInt())
            val accentPrimary = ThemeEngine.parseColorSafe(theme.accentPrimaryHex, 0xFF00C853.toInt())
            val timeFormat = SimpleDateFormat("HH:mm", Locale.FRANCE)

            for (id in widgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_weather)
                views.setInt(R.id.widget_weather_root, "setBackgroundResource", theme.widgetFrameRes)
                views.setTextColor(R.id.widget_weather_city, accentPrimary)
                views.setTextColor(R.id.widget_weather_desc, accentVivid)
                views.setTextColor(R.id.widget_weather_glyph, accentVivid)
                views.setTextViewText(R.id.widget_weather_city, location.cityName.uppercase(Locale.FRANCE))

                if (cached != null) {
                    val (forecast, updatedAt) = cached
                    views.setTextViewText(
                        R.id.widget_weather_temp,
                        OpenMeteoClient.formatTemperature(forecast.temperatureC)
                    )
                    views.setTextViewText(
                        R.id.widget_weather_desc,
                        OpenMeteoClient.wmoCodeToFrenchDescription(forecast.weatherCode)
                    )
                    views.setTextViewText(
                        R.id.widget_weather_details,
                        OpenMeteoClient.formatDetailsLine(forecast)
                    )
                    views.setTextViewText(
                        R.id.widget_weather_glyph,
                        OpenMeteoClient.wmoCodeToGlyph(forecast.weatherCode)
                    )
                    val stamp = if (updatedAt > 0L) "↻ ${timeFormat.format(Date(updatedAt))}" else "↻ MàJ"
                    views.setTextViewText(R.id.widget_weather_updated, stamp)
                } else {
                    views.setTextViewText(R.id.widget_weather_temp, "--°")
                    views.setTextViewText(
                        R.id.widget_weather_desc,
                        context.getString(R.string.widget_weather_loading)
                    )
                    views.setTextViewText(R.id.widget_weather_details, "Open-Meteo gratuit")
                    views.setTextViewText(R.id.widget_weather_glyph, "◈")
                    views.setTextViewText(R.id.widget_weather_updated, "↻ MàJ")
                }

                // Route tap exclusively through non-exported WidgetActionReceiver (SEC-02)
                val refreshIntent = Intent(context, WidgetActionReceiver::class.java).apply {
                    action = WidgetActionReceiver.ACTION_REFRESH_WEATHER
                }
                val pending = PendingIntent.getBroadcast(
                    context,
                    100 + id,
                    refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_weather_root, pending)
                manager.updateAppWidget(id, views)
            }
        }

        private fun fetchAndUpdateAsync(
            appContext: Context,
            widgetIds: IntArray,
            pendingResult: BroadcastReceiver.PendingResult?,
            force: Boolean
        ) {
            val now = System.currentTimeMillis()
            if (!force) {
                val lastAttempt = DoomPrefs.getLastWeatherAttemptMs(appContext)
                if (!WidgetStateHelper.canManualRefreshWeather(now, lastAttempt)) {
                    pendingResult?.finish()
                    return
                }
            }
            DoomPrefs.setLastWeatherAttemptMs(appContext, now)

            executor.execute {
                try {
                    val loc = DoomPrefs.getWeatherLocation(appContext)
                    val forecast = OpenMeteoClient.fetchForecast(loc.latitude, loc.longitude)
                    DoomPrefs.saveWeatherCache(appContext, forecast, System.currentTimeMillis())
                    val manager = AppWidgetManager.getInstance(appContext)
                    renderCached(appContext, manager, widgetIds)
                } catch (_: Exception) {
                    // Keep cached values intact when offline or transient network error
                } finally {
                    pendingResult?.finish()
                }
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        renderCached(context, appWidgetManager, appWidgetIds)
        fetchAndUpdateAsync(
            appContext = context.applicationContext,
            widgetIds = appWidgetIds,
            pendingResult = goAsync(),
            force = false
        )
    }
}
