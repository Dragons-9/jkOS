package com.jkos.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.jkos.app.R
import com.jkos.app.data.DoomPrefs
import com.jkos.app.data.OpenMeteoClient
import com.jkos.app.data.WidgetStateHelper
import com.jkos.app.theme.ThemeEngine
import java.util.concurrent.Executors

/**
 * Resizable & adaptive Theme-Aware Liquid Glass Weather pill powered by free Open-Meteo HTTPS API.
 * - Compact (`width < 220dp` or `height < 72dp`): sleek single-row pill (`12°  Paris · Nuageux`).
 * - Wide/Tall (`>= 220dp && >= 72dp`): airy two-column pill (`40sp` temp left, `Nuageux` + `Paris · Vent 9 km/h` right).
 * - Wake auto-refresh preserved + tap-to-refresh via non-exported [WidgetActionReceiver] (SEC-02).
 */
class WeatherWidgetProvider : AppWidgetProvider() {

    companion object {
        private val executor = Executors.newSingleThreadExecutor()

        fun refreshCachedDisplay(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, WeatherWidgetProvider::class.java))
            if (ids.isEmpty()) return
            renderCached(appContext, manager, ids)
        }

        fun requestImmediateRefresh(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, WeatherWidgetProvider::class.java))
            if (ids.isEmpty()) return
            renderCached(appContext, manager, ids)
            fetchAndUpdateAsync(appContext, ids, pendingResult = null, force = true)
        }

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

        fun renderCached(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
            for (id in widgetIds) {
                renderSingle(context, manager, id, manager.getAppWidgetOptions(id))
            }
        }

        internal fun renderSingle(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            options: Bundle?
        ) {
            val location = DoomPrefs.getWeatherLocation(context)
            val cached = DoomPrefs.getCachedWeather(context)
            val activeTheme = ThemeEngine.getActiveTheme(context)

            val widthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180)
                ?.takeIf { it > 0 } ?: 180
            val heightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 56)
                ?.takeIf { it > 0 } ?: 56
            val compact = WidgetStateHelper.isCompactWeatherSize(widthDp, heightDp)

            val views = RemoteViews(
                context.packageName,
                if (compact) R.layout.widget_weather_compact else R.layout.widget_weather
            )
            views.setInt(R.id.widget_weather_root, "setBackgroundResource", activeTheme.widgetFrameRes)

            if (cached != null) {
                val (forecast, _) = cached
                val tempStr = OpenMeteoClient.formatTemperature(forecast.temperatureC)
                val condition = OpenMeteoClient.wmoCodeToFrenchDescription(forecast.weatherCode)

                views.setTextViewText(R.id.widget_weather_temp, tempStr)
                if (compact) {
                    views.setTextViewText(
                        R.id.widget_weather_summary,
                        WidgetStateHelper.formatWeatherSummary(location.cityName, condition)
                    )
                } else {
                    views.setTextViewText(R.id.widget_weather_condition, condition)
                    views.setTextViewText(
                        R.id.widget_weather_subtitle,
                        WidgetStateHelper.formatWeatherWideSubtitle(location.cityName, forecast.windSpeedKmh)
                    )
                }
            } else {
                val loading = context.getString(R.string.widget_weather_loading)
                views.setTextViewText(R.id.widget_weather_temp, "--°")
                if (compact) {
                    views.setTextViewText(
                        R.id.widget_weather_summary,
                        WidgetStateHelper.formatWeatherSummary(location.cityName, loading)
                    )
                } else {
                    views.setTextViewText(R.id.widget_weather_condition, loading)
                    views.setTextViewText(R.id.widget_weather_subtitle, location.cityName)
                }
            }

            val refreshIntent = Intent(context, WidgetActionReceiver::class.java).apply {
                action = WidgetActionReceiver.ACTION_REFRESH_WEATHER
            }
            val pending = PendingIntent.getBroadcast(
                context,
                100 + widgetId,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_weather_root, pending)
            manager.updateAppWidget(widgetId, views)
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

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        renderSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
}
