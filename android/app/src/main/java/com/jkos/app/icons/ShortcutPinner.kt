package com.jkos.app.icons

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.jkos.app.theme.IconTinter
import com.jkos.app.theme.ThemeEngine

/**
 * 1-tap shortcut pinning onto the stock Xiaomi HyperOS / Android launcher via ShortcutManagerCompat.
 * Renders themed bitmaps via [IconTinter] so pinned home-screen icons match the active theme
 * (e.g., electric violet / neon magenta when `phantom_violet` is active).
 */
object ShortcutPinner {

    sealed class PinResult {
        data class Requested(val appName: String) : PinResult()
        data class AppNotInstalled(val appName: String) : PinResult()
        object LauncherUnsupported : PinResult()
        data class Error(val message: String) : PinResult()
    }

    fun pinEntry(
        context: Context,
        entry: DoomIconEntry,
        explicitPackageName: String? = null
    ): PinResult {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return PinResult.LauncherUnsupported
        }

        val pm = context.packageManager
        val targetPackage = explicitPackageName?.takeIf { it.isNotBlank() }
            ?: IconRegistry.resolveInstalledPackage(context, entry)
            ?: return PinResult.AppNotInstalled(entry.displayName)

        val launchIntent = pm.getLaunchIntentForPackage(targetPackage)
            ?: return PinResult.AppNotInstalled(entry.displayName)

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (launchIntent.action == null) {
            launchIntent.action = Intent.ACTION_MAIN
        }

        return try {
            val activeTheme = ThemeEngine.getActiveTheme(context)
            val bitmap = IconTinter.getThemedIconBitmap(
                context = context,
                drawableRes = entry.drawableRes,
                theme = activeTheme,
                sizePx = 192
            )
            val shortcut = ShortcutInfoCompat.Builder(
                context,
                "jkos_icon_${entry.id}_${activeTheme.id}"
            )
                .setShortLabel(entry.displayName)
                .setLongLabel(entry.displayName)
                .setIcon(IconCompat.createWithBitmap(bitmap))
                .setIntent(launchIntent)
                .build()

            val requested = ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
            if (requested) {
                PinResult.Requested(entry.displayName)
            } else {
                PinResult.LauncherUnsupported
            }
        } catch (_: Exception) {
            PinResult.Error("Impossible d'épingler ce raccourci.")
        }
    }
}
