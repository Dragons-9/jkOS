package com.jkos.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.widget.RemoteViews
import com.jkos.app.R
import com.jkos.app.data.WidgetStateHelper
import com.jkos.app.theme.ThemeEngine

/**
 * Event-driven Theme-Aware Glowing Rune Battery Widget (`1×1` rune-only / `2×1` / `2×2` / resizable).
 * Renders via [BatteryRuneRenderer] (emerald on `doom_emerald`, violet/magenta on `phantom_violet`,
 * zero RP wording). Tap refresh routed via non-exported [WidgetActionReceiver] (SEC-02).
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

        private fun readBatteryState(context: Context): Pair<Int, Boolean> {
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
            return percent to isCharging
        }

        private fun render(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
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
            val (percent, isCharging) = readBatteryState(context)
            val chargingLabel = if (isCharging) {
                WidgetStateHelper.formatBatteryStatus(percent, isCharging = true)
            } else {
                null
            }

            val widthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 148)
                ?.takeIf { it > 0 } ?: 148
            val heightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 64)
                ?.takeIf { it > 0 } ?: 64
            val density = context.resources.displayMetrics.density

            val (pxW, pxH) = BatteryRuneMath.computeRuneWidgetSize(
                widthDp = widthDp,
                heightDp = heightDp,
                density = density
            )
            val showPercent = BatteryRuneMath.shouldShowPercent(widthDp, heightDp)
            val isViolet = ThemeEngine.isVioletTheme(ThemeEngine.getActiveTheme(context))
            val bitmap = BatteryRuneRenderer.renderBatteryRuneBitmap(
                percent = percent,
                isCharging = isCharging,
                chargingLabel = if (showPercent) chargingLabel else null,
                outWidth = pxW,
                outHeight = pxH,
                showPercent = showPercent,
                isVioletTheme = isViolet
            )

            val views = RemoteViews(context.packageName, R.layout.widget_battery)
            views.setImageViewBitmap(R.id.widget_battery_image, bitmap)

            val refreshIntent = Intent(context, WidgetActionReceiver::class.java).apply {
                action = WidgetActionReceiver.ACTION_REFRESH_BATTERY
            }
            val pending = PendingIntent.getBroadcast(
                context,
                300 + widgetId,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_battery_root, pending)
            manager.updateAppWidget(widgetId, views)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        render(context, appWidgetManager, appWidgetIds)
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
