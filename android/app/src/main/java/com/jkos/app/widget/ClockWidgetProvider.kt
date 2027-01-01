package com.jkos.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.AlarmClock
import android.widget.RemoteViews
import com.jkos.app.MainActivity
import com.jkos.app.R
import com.jkos.app.theme.ThemeEngine

/**
 * Resizable 4x2 and 2x2 Theme-Aware Sculpted Liquid Glass Clock Widget.
 * Renders 2x supersampled anti-aliased frosted glass numerals via [LiquidGlassClockRenderer]
 * (emerald rim on `doom_emerald`, electric violet/magenta rim on `phantom_violet`).
 */
open class ClockWidgetProvider : AppWidgetProvider() {

    companion object {
        @Volatile
        private var lastRenderedMinuteKey: Long = -1L

        fun updateAll(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)

            val wideIds = manager.getAppWidgetIds(ComponentName(appContext, ClockWidgetProvider::class.java))
            if (wideIds.isNotEmpty()) {
                for (id in wideIds) {
                    renderSingle(appContext, manager, id, R.layout.widget_clock_4x2, isCompact = false, manager.getAppWidgetOptions(id))
                }
            }
            val compactIds = manager.getAppWidgetIds(ComponentName(appContext, ClockCompactWidgetProvider::class.java))
            if (compactIds.isNotEmpty()) {
                for (id in compactIds) {
                    renderSingle(appContext, manager, id, R.layout.widget_clock_2x2, isCompact = true, manager.getAppWidgetOptions(id))
                }
            }
            lastRenderedMinuteKey = System.currentTimeMillis() / 60_000L
        }

        fun refreshIfMinuteChanged(context: Context) {
            val currentMinuteKey = System.currentTimeMillis() / 60_000L
            if (currentMinuteKey == lastRenderedMinuteKey) return
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val hasWide = manager.getAppWidgetIds(ComponentName(appContext, ClockWidgetProvider::class.java)).isNotEmpty()
            val hasCompact = manager.getAppWidgetIds(ComponentName(appContext, ClockCompactWidgetProvider::class.java)).isNotEmpty()
            if (hasWide || hasCompact) {
                updateAll(appContext)
            } else {
                lastRenderedMinuteKey = currentMinuteKey
            }
        }

        internal fun renderSingle(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            layoutRes: Int,
            isCompact: Boolean,
            options: Bundle?
        ) {
            val defaultW = if (isCompact) 140 else 280
            val defaultH = 130
            val widthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, defaultW)
                ?.takeIf { it > 0 } ?: defaultW
            val heightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, defaultH)
                ?.takeIf { it > 0 } ?: defaultH
            val density = context.resources.displayMetrics.density

            val (pxW, pxH) = LiquidGlassClockSpec.computeBinderSafeWidgetSize(
                widthDp = widthDp,
                heightDp = heightDp,
                density = density
            )
            val (timeText, dateText) = LiquidGlassClockRenderer.currentTimeAndDate()
            val isViolet = ThemeEngine.isVioletTheme(ThemeEngine.getActiveTheme(context))
            val bitmap = LiquidGlassClockRenderer.renderSculptedClockBitmap(
                timeText = timeText,
                dateText = dateText,
                outWidth = pxW,
                outHeight = pxH,
                isDepthHero = false,
                isVioletTheme = isViolet
            )

            val views = RemoteViews(context.packageName, layoutRes)
            views.setImageViewBitmap(R.id.widget_clock_image, bitmap)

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

    protected open val layoutRes: Int = R.layout.widget_clock_4x2
    protected open val isCompactVariant: Boolean = false

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            renderSingle(
                context = context,
                manager = appWidgetManager,
                widgetId = widgetId,
                layoutRes = layoutRes,
                isCompact = isCompactVariant,
                options = appWidgetManager.getAppWidgetOptions(widgetId)
            )
        }
        lastRenderedMinuteKey = System.currentTimeMillis() / 60_000L
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        renderSingle(context, appWidgetManager, appWidgetId, layoutRes, isCompactVariant, newOptions)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> updateAll(context)
        }
    }
}

class ClockCompactWidgetProvider : ClockWidgetProvider() {
    override val layoutRes: Int = R.layout.widget_clock_2x2
    override val isCompactVariant: Boolean = true
}
