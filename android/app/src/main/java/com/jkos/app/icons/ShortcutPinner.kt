package com.jkos.app.icons

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

/**
 * 1-tap shortcut pinning onto the stock Xiaomi HyperOS launcher using ShortcutManagerCompat.
 * Preserves native HyperOS gestures and user folders ("petits dossiers") without any replacement launcher.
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
            val bitmap = renderIconBitmap(context, entry.drawableRes, 192)
            val shortcut = ShortcutInfoCompat.Builder(context, "doom_icon_${entry.id}")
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

    fun renderIconBitmap(context: Context, @DrawableRes drawableRes: Int, sizePx: Int): Bitmap {
        val drawable = ContextCompat.getDrawable(context, drawableRes)
            ?: return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bitmap
    }
}
