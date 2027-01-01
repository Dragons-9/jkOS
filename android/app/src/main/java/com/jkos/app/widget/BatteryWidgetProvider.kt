package com.jkos.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.widget.RemoteViews
import com.jkos.app.R
import com.jkos.app.data.WidgetStateHelper
import com.jkos.app.theme.ThemeEngine

/**
 * Event-driven lightweight Armor-Reactor Battery widget.
 * Reads sticky ACTION_BATTERY_CHANGED intent directly (no polling service, near-zero battery cost).
 * Manual tap refresh routed exclusively through non-exported [WidgetActionReceiver] (SEC-02).
 */
class BatteryWidgetProvider : AppWidgetProvider() {

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, BatteryWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                render(context, manager, ids)
            }
        }

        private fun render(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
            val batteryStatus = context.applicationContext.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            )
            val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val percent = if (level >= 0 && scale > 0) ((level * 100) / scale).coerceIn(0, 100) else 0

            val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

            val statusLabel = WidgetStateHelper.formatBatteryStatus(percent, isCharging)

            val theme = ThemeEngine.getActiveTheme(context)
            val accentVivid = ThemeEngine.parseColorSafe(theme.accentVividHex, 0xFF10E068.toInt())

            for (id in widgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_battery)
                views.setInt(R.id.widget_battery_root, "setBackgroundResource", theme.widgetFrameRes)
                views.setTextViewText(R.id.widget_battery_percent, "$percent%")
                views.setProgressBar(R.id.widget_battery_progress, 100, percent, false)
                views.setTextViewText(R.id.widget_battery_status, statusLabel)
                views.setTextColor(R.id.widget_battery_status, accentVivid)

                val refreshIntent = Intent(context, WidgetActionReceiver::class.java).apply {
                    action = WidgetActionReceiver.ACTION_REFRESH_BATTERY
                }
                val pending = PendingIntent.getBroadcast(
                    context,
                    300 + id,
                    refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_battery_root, pending)
                manager.updateAppWidget(id, views)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        render(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED,
            Intent.ACTION_BATTERY_LOW,
            Intent.ACTION_BATTERY_OKAY -> updateAll(context)
        }
    }
}
