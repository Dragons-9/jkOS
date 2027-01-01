package com.jkos.app.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Internal non-exported BroadcastReceiver (`android:exported="false"`) handling all custom
 * widget click actions (SEC-02). External third-party apps cannot send intents here, while
 * PendingIntents created by jkOS and delivered by the launcher work seamlessly.
 */
class WidgetActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_REFRESH_WEATHER = "com.jkos.app.ACTION_REFRESH_WEATHER"
        const val ACTION_NEXT_PHOTO = "com.jkos.app.ACTION_NEXT_PHOTO"
        const val ACTION_REFRESH_BATTERY = "com.jkos.app.ACTION_REFRESH_BATTERY"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REFRESH_WEATHER -> {
                WeatherWidgetProvider.handleManualRefresh(
                    context = context,
                    pendingResult = goAsync()
                )
            }
            ACTION_NEXT_PHOTO -> {
                val widgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    PhotoWidgetProvider.cycleWidgetPhotoAndRefresh(context, widgetId)
                } else {
                    PhotoWidgetProvider.cycleNextAndRefresh(context)
                }
            }
            ACTION_REFRESH_BATTERY -> {
                BatteryWidgetProvider.updateAll(context)
            }
        }
    }
}
