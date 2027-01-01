package com.jkos.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.jkos.app.R
import com.jkos.app.data.DoomPrefs
import com.jkos.app.data.WidgetStateHelper
import com.jkos.app.theme.ThemeEngine
import com.jkos.app.wallpaper.WallpaperBitmapHelper

/**
 * 2x2 Dr. Doom & User Custom Photo Widget.
 * Renders bitmaps directly (safe under Binder limits & compatible with HyperOS launcher).
 * Tap-to-cycle routed exclusively through non-exported [WidgetActionReceiver] (SEC-02).
 */
open class PhotoWidgetProvider : AppWidgetProvider() {

    companion object {
        val BUILT_IN_VISUALS: List<WidgetStateHelper.PhotoSlot.BuiltInResource> = listOf(
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.doom_photo_01, "Masque"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.doom_photo_02, "Latvérie"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.doom_photo_03, "Sceau"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.doom_photo_04, "Gantelet")
        )

        fun updateAllPhotoWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val squareIds = manager.getAppWidgetIds(ComponentName(context, PhotoWidgetProvider::class.java))
            if (squareIds.isNotEmpty()) {
                renderWidgets(context, manager, squareIds, isWide = false)
            }
            val wideIds = manager.getAppWidgetIds(ComponentName(context, PhotoWideWidgetProvider::class.java))
            if (wideIds.isNotEmpty()) {
                renderWidgets(context, manager, wideIds, isWide = true)
            }
        }

        fun cycleNextAndRefresh(context: Context) {
            val pool = currentPool(context)
            val current = DoomPrefs.getCurrentPhotoIndex(context)
            val next = WidgetStateHelper.nextPhotoIndex(current, pool.size)
            DoomPrefs.setCurrentPhotoIndex(context, next)
            updateAllPhotoWidgets(context)
        }

        fun currentPool(context: Context): List<WidgetStateHelper.PhotoSlot> {
            return WidgetStateHelper.buildPhotoPool(
                customPaths = DoomPrefs.getCustomPhotoPaths(context),
                useBuiltIn = DoomPrefs.isUseBuiltInVisuals(context),
                builtInItems = BUILT_IN_VISUALS
            )
        }

        internal fun renderWidgets(
            context: Context,
            manager: AppWidgetManager,
            widgetIds: IntArray,
            isWide: Boolean
        ) {
            val pool = currentPool(context)
            val index = WidgetStateHelper.safePhotoIndex(DoomPrefs.getCurrentPhotoIndex(context), pool.size)
            val badge = WidgetStateHelper.formatPhotoBadge(index, pool.size)

            val targetW = if (isWide) 512 else 380
            val targetH = if (isWide) 288 else 380

            val bitmap = when (val slot = pool.getOrNull(index)) {
                is WidgetStateHelper.PhotoSlot.CustomFile -> {
                    WallpaperBitmapHelper.loadCenterCroppedFile(context, slot.path, targetW, targetH)
                        ?: WallpaperBitmapHelper.loadCenterCroppedDrawable(
                            context,
                            R.drawable.doom_photo_01,
                            targetW,
                            targetH,
                            0.30f
                        )
                }
                is WidgetStateHelper.PhotoSlot.BuiltInResource -> {
                    val bias = if (slot.resourceId == R.drawable.doom_photo_01) 0.30f else 0.5f
                    WallpaperBitmapHelper.loadCenterCroppedDrawable(
                        context = context,
                        drawableRes = slot.resourceId,
                        targetWidth = targetW,
                        targetHeight = targetH,
                        horizontalFocusBias = bias
                    )
                }
                null -> {
                    WallpaperBitmapHelper.loadCenterCroppedDrawable(
                        context,
                        R.drawable.doom_photo_01,
                        targetW,
                        targetH,
                        0.30f
                    )
                }
            }

            val theme = ThemeEngine.getActiveTheme(context)
            val accentVivid = ThemeEngine.parseColorSafe(theme.accentVividHex, 0xFF10E068.toInt())

            for (id in widgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_photo)
                views.setInt(R.id.widget_photo_root, "setBackgroundResource", theme.widgetFrameRes)
                views.setImageViewBitmap(R.id.widget_photo_image, bitmap)
                views.setTextViewText(R.id.widget_photo_badge, badge)
                views.setTextColor(R.id.widget_photo_badge, accentVivid)

                val nextIntent = Intent(context, WidgetActionReceiver::class.java).apply {
                    action = WidgetActionReceiver.ACTION_NEXT_PHOTO
                }
                val pending = PendingIntent.getBroadcast(
                    context,
                    200 + id,
                    nextIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_photo_root, pending)
                manager.updateAppWidget(id, views)
            }
        }
    }

    protected open val isWideVariant: Boolean = false

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        renderWidgets(context, appWidgetManager, appWidgetIds, isWideVariant)
    }
}

/**
 * 4x2 Wide Photo Frame variant.
 */
class PhotoWideWidgetProvider : PhotoWidgetProvider() {
    override val isWideVariant: Boolean = true
}
