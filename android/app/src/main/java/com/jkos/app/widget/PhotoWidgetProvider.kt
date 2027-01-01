package com.jkos.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.jkos.app.R
import com.jkos.app.data.DoomPrefs
import com.jkos.app.data.GalleryExporter
import com.jkos.app.data.WidgetStateHelper
import com.jkos.app.wallpaper.WallpaperBitmapHelper
import kotlin.math.min

/**
 * High-resolution borderless 2x2 and 4x2 MCU Photo Widget with smooth 24dp rounded corners,
 * aspect-matched Binder-safe rendering (~230k pixels max), per-widget independent state & Fixed Image lock,
 * and zero overlay text. Tap-to-cycle routed exclusively via non-exported [WidgetActionReceiver] (SEC-02).
 */
open class PhotoWidgetProvider : AppWidgetProvider() {

    companion object {
        private const val PHOTO_WIDGET_MAX_PIXELS = 230_000

        /**
         * Complete 24-image curated MCU & original vector graphic collection.
         */
        val BUILT_IN_VISUALS: List<WidgetStateHelper.PhotoSlot.BuiltInResource> = listOf(
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_photo_ironman_split, "Iron Man Split"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.doomsday_alt_01, "Masque MCU"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_vec_doom_mask, "Masque Vector"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_vec_iron_helmet, "Casque Vector"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_vec_shield_broken, "Bouclier Vector"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_vec_avengers_a, "Emblème Avengers"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_vec_loki_horns, "Couronne Loki"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_vec_doom_cloak, "Silhouette Cape"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_photo_02, "Flamme émeraude"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_photo_03, "Vitrail Avengers"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_photo_05, "Avengers: Doomsday"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_photo_06, "Masque & Torches"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_photo_07, "Sentinelle"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_photo_08, "Magnéto & Shuri"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_photo_01, "Loki"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.widget_photo_04, "Hulk"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.doom_user_custom, "Capuche & Bouclier"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.doom_doomsday_mcu, "Doomsday"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.doomsday_alt_02, "Cathédrale"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.doom_wallpaper_main, "Doom 4K"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.doom_photo_01, "Masque"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.doom_photo_02, "Émeraude"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.doom_photo_03, "Sceau"),
            WidgetStateHelper.PhotoSlot.BuiltInResource(R.drawable.doom_photo_04, "Gantelet")
        )

        /**
         * Complete 24-image MCU & vector gallery for 1-tap export to `Pictures/jkOS/`.
         */
        val GALLERY_EXPORT_ITEMS: List<GalleryExporter.ExportItem> = listOf(
            GalleryExporter.ExportItem("mcu_ironman_split", "Iron Man Split", R.drawable.widget_photo_ironman_split, isPng = false),
            GalleryExporter.ExportItem("doomsday_mask_closeup", "Masque MCU", R.drawable.doomsday_alt_01, isPng = false),
            GalleryExporter.ExportItem("vec_doom_mask", "Masque Vector", R.drawable.widget_vec_doom_mask, isPng = true),
            GalleryExporter.ExportItem("vec_iron_helmet", "Casque Vector", R.drawable.widget_vec_iron_helmet, isPng = true),
            GalleryExporter.ExportItem("vec_shield_broken", "Bouclier Vector", R.drawable.widget_vec_shield_broken, isPng = true),
            GalleryExporter.ExportItem("vec_avengers_a", "Emblème Avengers", R.drawable.widget_vec_avengers_a, isPng = true),
            GalleryExporter.ExportItem("vec_loki_horns", "Couronne Loki", R.drawable.widget_vec_loki_horns, isPng = true),
            GalleryExporter.ExportItem("vec_doom_cloak", "Silhouette Cape", R.drawable.widget_vec_doom_cloak, isPng = true),
            GalleryExporter.ExportItem("doomsday_emerald_fire", "Flamme émeraude", R.drawable.widget_photo_02, isPng = false),
            GalleryExporter.ExportItem("doomsday_avengers_glass", "Vitrail Avengers", R.drawable.widget_photo_03, isPng = false),
            GalleryExporter.ExportItem("doomsday_ensemble", "Avengers: Doomsday", R.drawable.widget_photo_05, isPng = false),
            GalleryExporter.ExportItem("doomsday_mask_torches", "Masque & Torches", R.drawable.widget_photo_06, isPng = false),
            GalleryExporter.ExportItem("doomsday_sentinel", "Sentinelle", R.drawable.widget_photo_07, isPng = false),
            GalleryExporter.ExportItem("doomsday_magneto_shuri", "Magnéto & Shuri", R.drawable.widget_photo_08, isPng = false),
            GalleryExporter.ExportItem("mcu_loki_emerald", "Loki", R.drawable.widget_photo_01, isPng = false),
            GalleryExporter.ExportItem("mcu_hulk_obsidian", "Hulk", R.drawable.widget_photo_04, isPng = false),
            GalleryExporter.ExportItem("doom_hood_shield", "Capuche & Bouclier", R.drawable.doom_user_custom, isPng = false),
            GalleryExporter.ExportItem("doomsday_poster_main", "Doomsday", R.drawable.doom_doomsday_mcu, isPng = false),
            GalleryExporter.ExportItem("doomsday_cathedral", "Cathédrale", R.drawable.doomsday_alt_02, isPng = false),
            GalleryExporter.ExportItem("doom_4k_classic", "Doom 4K", R.drawable.doom_wallpaper_main, isPng = false),
            GalleryExporter.ExportItem("doom_mask", "Masque", R.drawable.doom_photo_01, isPng = false),
            GalleryExporter.ExportItem("doom_emerald", "Émeraude", R.drawable.doom_photo_02, isPng = false),
            GalleryExporter.ExportItem("doom_emblem", "Sceau", R.drawable.doom_photo_03, isPng = true),
            GalleryExporter.ExportItem("doom_gauntlet", "Gantelet", R.drawable.doom_photo_04, isPng = false)
        )

        data class PlacedPhotoWidget(
            val appWidgetId: Int,
            val isWide: Boolean
        )

        fun getAllPlacedPhotoWidgets(context: Context): List<PlacedPhotoWidget> {
            val manager = AppWidgetManager.getInstance(context)
            val squareIds = manager.getAppWidgetIds(ComponentName(context, PhotoWidgetProvider::class.java))
            val wideIds = manager.getAppWidgetIds(ComponentName(context, PhotoWideWidgetProvider::class.java))
            val list = ArrayList<PlacedPhotoWidget>(squareIds.size + wideIds.size)
            squareIds.forEach { list += PlacedPhotoWidget(it, isWide = false) }
            wideIds.forEach { list += PlacedPhotoWidget(it, isWide = true) }
            return list.sortedBy { it.appWidgetId }
        }

        fun isWideWidget(context: Context, appWidgetId: Int): Boolean {
            val manager = AppWidgetManager.getInstance(context)
            val wideIds = manager.getAppWidgetIds(ComponentName(context, PhotoWideWidgetProvider::class.java))
            return appWidgetId in wideIds
        }

        fun updateSingleWidget(context: Context, appWidgetId: Int) {
            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
            val manager = AppWidgetManager.getInstance(context)
            val isWide = isWideWidget(context, appWidgetId)
            renderSingle(context, manager, appWidgetId, isWide, manager.getAppWidgetOptions(appWidgetId))
        }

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

        fun cycleWidgetPhotoAndRefresh(context: Context, appWidgetId: Int) {
            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
            val pool = currentPool(context)
            if (DoomPrefs.cycleWidgetPhoto(context, appWidgetId, pool.size)) {
                updateSingleWidget(context, appWidgetId)
            }
        }

        fun cycleNextAndRefresh(context: Context) {
            val pool = currentPool(context)
            val current = DoomPrefs.getCurrentPhotoIndex(context)
            val next = WidgetStateHelper.nextPhotoIndex(current, pool.size)

            val placed = getAllPlacedPhotoWidgets(context)
            for (widget in placed) {
                if (DoomPrefs.cycleWidgetPhoto(context, widget.appWidgetId, pool.size)) {
                    updateSingleWidget(context, widget.appWidgetId)
                }
            }
            DoomPrefs.setCurrentPhotoIndex(context, next)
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
            for (id in widgetIds) {
                renderSingle(context, manager, id, isWide, manager.getAppWidgetOptions(id))
            }
        }

        internal fun renderSingle(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            isWide: Boolean,
            options: Bundle?
        ) {
            val pool = currentPool(context)
            val index = DoomPrefs.getWidgetPhotoIndex(context, widgetId, pool.size)

            val defaultW = if (isWide) 280 else 150
            val defaultH = if (isWide) 140 else 150
            val widthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, defaultW)
                ?.takeIf { it > 0 } ?: defaultW
            val heightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, defaultH)
                ?.takeIf { it > 0 } ?: defaultH
            val density = context.resources.displayMetrics.density

            val (targetW, targetH) = LiquidGlassClockSpec.computeBinderSafeWidgetSize(
                widthDp = widthDp,
                heightDp = heightDp,
                density = density,
                maxPixels = PHOTO_WIDGET_MAX_PIXELS
            )
            val cornerRadiusPx = (min(targetW, targetH) * 0.145f).coerceIn(28f, 64f)

            val rawBitmap = when (val slot = pool.getOrNull(index)) {
                is WidgetStateHelper.PhotoSlot.CustomFile -> {
                    WallpaperBitmapHelper.loadCenterCroppedFile(context, slot.path, targetW, targetH)
                        ?: WallpaperBitmapHelper.loadCenterCroppedDrawable(
                            context,
                            R.drawable.widget_photo_02,
                            targetW,
                            targetH,
                            0.5f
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
                        R.drawable.widget_photo_02,
                        targetW,
                        targetH,
                        0.5f
                    )
                }
            }

            val roundedBitmap = WallpaperBitmapHelper.roundBitmapCorners(rawBitmap, cornerRadiusPx)
            if (roundedBitmap !== rawBitmap && !rawBitmap.isRecycled) {
                rawBitmap.recycle()
            }

            val views = RemoteViews(context.packageName, R.layout.widget_photo)
            views.setImageViewBitmap(R.id.widget_photo_image, roundedBitmap)

            val nextIntent = Intent(context, WidgetActionReceiver::class.java).apply {
                action = WidgetActionReceiver.ACTION_NEXT_PHOTO
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
            val pending = PendingIntent.getBroadcast(
                context,
                widgetId,
                nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_photo_root, pending)
            manager.updateAppWidget(widgetId, views)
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

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        renderSingle(context, appWidgetManager, appWidgetId, isWideVariant, newOptions)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        DoomPrefs.clearWidgetPhotoPrefs(context, appWidgetIds)
    }
}

class PhotoWideWidgetProvider : PhotoWidgetProvider() {
    override val isWideVariant: Boolean = true
}
