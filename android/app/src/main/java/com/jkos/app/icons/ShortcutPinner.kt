package com.jkos.app.icons

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.jkos.app.data.DoomPrefs
import com.jkos.app.theme.ThemeEngine

/**
 * 1-tap & sequential batch shortcut pinning onto stock HyperOS / Android launchers via ShortcutManagerCompat.
 * Renders theme-aware clear-glass bitmaps via [FaithfulIconRenderer] (Fidèles Auto vs Classiques Doom,
 * emerald plate+rim for `doom_emerald`, deep plum + electric violet/magenta for `phantom_violet`).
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
        explicitPackageName: String? = null,
        onPinnedCallback: IntentSender? = null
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
            val isViolet = ThemeEngine.isVioletTheme(activeTheme)
            val useFaithful = DoomPrefs.isFaithfulIconStyle(context)
            val resolved = FaithfulIconRenderer.resolveIconBitmap(
                context = context,
                entry = entry,
                installedPackage = targetPackage,
                sizePx = 192,
                useFaithfulStyle = useFaithful,
                isVioletTheme = isViolet
            )
            val alphaBitmap = if (resolved.config == Bitmap.Config.ARGB_8888 && resolved.hasAlpha()) {
                resolved
            } else {
                resolved.copy(Bitmap.Config.ARGB_8888, false).apply { setHasAlpha(true) }
            }
            val shortcut = ShortcutInfoCompat.Builder(
                context,
                "jkos_icon_${entry.id}_${activeTheme.id}"
            )
                .setShortLabel(entry.displayName)
                .setLongLabel(entry.displayName)
                .setIcon(IconCompat.createWithBitmap(alphaBitmap))
                .setIntent(launchIntent)
                .build()

            val requested = ShortcutManagerCompat.requestPinShortcut(context, shortcut, onPinnedCallback)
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
