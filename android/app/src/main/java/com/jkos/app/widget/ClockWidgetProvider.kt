package com.jkos.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.widget.RemoteViews
import com.jkos.app.MainActivity
import com.jkos.app.R
import com.jkos.app.theme.ThemeEngine

/**
 * 4x2 Bold Angular Clock + French Date + theme-aware AMOLED frame.
 * Uses native Android TextClock (0% background drain) and explicit ComponentName (SEC-09).
 */
open class ClockWidgetProvider : AppWidgetProvider() {

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val wideIds = manager.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
            if (wideIds.isNotEmpty()) {
                render(context, manager, wideIds, R.layout.widget_clock_4x2)
            }
            val compactIds = manager.getAppWidgetIds(ComponentName(context, ClockCompactWidgetProvider::class.java))
            if (compactIds.isNotEmpty()) {
                render(context, manager, compactIds, R.layout.widget_clock_2x2)
            }
        }

        internal fun render(
            context: Context,
            manager: AppWidgetManager,
            widgetIds: IntArray,
            layoutRes: Int
        ) {
            val theme = ThemeEngine.getActiveTheme(context)
            for (widgetId in widgetIds) {
                val views = RemoteViews(context.packageName, layoutRes)
                views.setInt(R.id.widget_clock_root, "setBackgroundResource", theme.widgetFrameRes)

                val alarmIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
                val resolvedComponent = alarmIntent.resolveActivity(context.packageManager)
                val targetIntent = if (resolvedComponent != null) {
                    alarmIntent.setComponent(resolvedComponent)
                } else {
                    Intent(context, MainActivity::class.java)
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    widgetId,
                    targetIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_clock_root, pendingIntent)
                manager.updateAppWidget(widgetId, views)
            }
        }
    }

    protected open val layoutRes: Int = R.layout.widget_clock_4x2

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        render(context, appWidgetManager, appWidgetIds, layoutRes)
    }
}

class ClockCompactWidgetProvider : ClockWidgetProvider() {
    override val layoutRes: Int = R.layout.widget_clock_2x2
}
