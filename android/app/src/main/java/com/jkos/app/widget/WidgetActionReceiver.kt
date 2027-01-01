package com.jkos.app.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Internal non-exported BroadcastReceiver (`android:exported="false"`) handling all custom
 * widget click actions (SEC-02). External third-party apps cannot send intents here, while
 * PendingIntents created by Doom OS and delivered by the HyperOS launcher work seamlessly.
 */
class WidgetActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_REFRESH_WEATHER = "com.jkos.app.ACTION_REFRESH_WEATHER"
        const val ACTION_NEXT_PHOTO = "com.jkos.app.ACTION_NEXT_PHOTO"
        const val ACTION_REFRESH_BATTERY = "com.jkos.app.ACTION_REFRESH_BATTERY"
        const val ACTION_GEMINI_INCREMENT = "com.jkos.app.ACTION_GEMINI_INCREMENT"
        const val ACTION_GEMINI_RESET = "com.jkos.app.ACTION_GEMINI_RESET"
        const val ACTION_GEMINI_OPEN = "com.jkos.app.ACTION_GEMINI_OPEN"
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
                PhotoWidgetProvider.cycleNextAndRefresh(context)
            }
            ACTION_REFRESH_BATTERY -> {
                BatteryWidgetProvider.updateAll(context)
            }
            ACTION_GEMINI_INCREMENT -> {
                GeminiShortcutWidgetProvider.incrementAndRefresh(context)
            }
            ACTION_GEMINI_RESET -> {
                GeminiShortcutWidgetProvider.resetAndRefresh(context)
            }
            ACTION_GEMINI_OPEN -> {
                GeminiShortcutWidgetProvider.openGeminiOrAiStudio(context)
            }
        }
    }
}
