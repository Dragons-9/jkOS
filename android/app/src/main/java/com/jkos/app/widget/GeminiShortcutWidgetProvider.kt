package com.jkos.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.jkos.app.R
import com.jkos.app.data.DoomPrefs
import com.jkos.app.data.WidgetStateHelper
import com.jkos.app.theme.ThemeEngine

/**
 * Bonus 2x1 Stylized Gemini Shortcut + Local Manual Reset Counter widget.
 * All custom click actions routed exclusively through non-exported [WidgetActionReceiver] (SEC-02).
 */
class GeminiShortcutWidgetProvider : AppWidgetProvider() {

    companion object {
        private const val AI_STUDIO_URL = "https://aistudio.google.com/"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, GeminiShortcutWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                render(context, manager, ids)
            }
        }

        internal fun incrementAndRefresh(context: Context) {
            val next = WidgetStateHelper.incrementGeminiCounter(DoomPrefs.getGeminiUsedCount(context))
            DoomPrefs.setGeminiUsedCount(context, next)
            updateAll(context)
        }

        internal fun resetAndRefresh(context: Context) {
            DoomPrefs.setGeminiUsedCount(context, WidgetStateHelper.resetGeminiCounter())
            updateAll(context)
        }

        internal fun openGeminiOrAiStudio(context: Context) {
            val pm = context.packageManager
            val appIntent = pm.getLaunchIntentForPackage("com.google.android.apps.bard")
            val targetIntent = if (appIntent != null) {
                appIntent.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(AI_STUDIO_URL)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            try {
                context.startActivity(targetIntent)
            } catch (_: Exception) {
                // No handler available
            }
        }

        private fun render(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
            val used = DoomPrefs.getGeminiUsedCount(context)
            val limit = DoomPrefs.getGeminiDailyLimit(context)
            val counterLine = WidgetStateHelper.formatGeminiCounterLine(used, limit)

            val theme = ThemeEngine.getActiveTheme(context)
            val accentVivid = ThemeEngine.parseColorSafe(theme.accentVividHex, 0xFF10E068.toInt())

            for (id in widgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_gemini)
                views.setInt(R.id.widget_gemini_root, "setBackgroundResource", theme.widgetFrameRes)
                views.setTextViewText(R.id.widget_gemini_counter, counterLine)
                views.setTextColor(R.id.widget_gemini_inc, accentVivid)

                val openIntent = Intent(context, WidgetActionReceiver::class.java).apply {
                    action = WidgetActionReceiver.ACTION_GEMINI_OPEN
                }
                val openPending = PendingIntent.getBroadcast(
                    context,
                    400 + id,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_gemini_launch, openPending)

                val incIntent = Intent(context, WidgetActionReceiver::class.java).apply {
                    action = WidgetActionReceiver.ACTION_GEMINI_INCREMENT
                }
                val incPending = PendingIntent.getBroadcast(
                    context,
                    500 + id,
                    incIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_gemini_inc, incPending)

                val resetIntent = Intent(context, WidgetActionReceiver::class.java).apply {
                    action = WidgetActionReceiver.ACTION_GEMINI_RESET
                }
                val resetPending = PendingIntent.getBroadcast(
                    context,
                    600 + id,
                    resetIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_gemini_reset, resetPending)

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
}
