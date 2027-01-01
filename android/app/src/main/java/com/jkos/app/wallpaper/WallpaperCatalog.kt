package com.jkos.app.wallpaper

import androidx.annotation.DrawableRes
import com.jkos.app.R

/**
 * Registry of selectable jkOS wallpapers for `doom_emerald` (default hooded Doom + MCU alternates +
 * classic 4K visuals + user custom gallery image).
 */
object WallpaperCatalog {

    const val ID_USER_CUSTOM = "doom_user_custom"
    const val ID_DOOMSDAY_MCU = "doom_doomsday_mcu"
    const val ID_DOOMSDAY_ALT_01 = "doomsday_alt_01"
    const val ID_DOOMSDAY_ALT_02 = "doomsday_alt_02"
    const val ID_DOOM_MAIN_4K = "doom_main_4k"
    const val ID_PHOTO_01 = "photo_01"
    const val ID_PHOTO_02 = "photo_02"
    const val ID_PHOTO_03 = "photo_03"
    const val ID_PHOTO_04 = "photo_04"
    const val ID_CUSTOM = "custom"

    const val DEFAULT_WALLPAPER_ID = ID_USER_CUSTOM

    data class BuiltInWallpaper(
        val id: String,
        val label: String,
        val subtitle: String,
        @DrawableRes val drawableRes: Int
    )

    val builtInWallpapers: List<BuiltInWallpaper> = listOf(
        BuiltInWallpaper(
            id = ID_USER_CUSTOM,
            label = "Doom — Capuche & Bouclier",
            subtitle = "Dr. Doom • Capuche, Casque & Bouclier",
            drawableRes = R.drawable.doom_user_custom
        ),
        BuiltInWallpaper(
            id = ID_DOOMSDAY_MCU,
            label = "Doomsday",
            subtitle = "Avengers: Doomsday • Capuche & Masque",
            drawableRes = R.drawable.doom_doomsday_mcu
        ),
        BuiltInWallpaper(
            id = ID_DOOMSDAY_ALT_01,
            label = "Masque MCU",
            subtitle = "Avengers: Doomsday • Gros plan AMOLED",
            drawableRes = R.drawable.doomsday_alt_01
        ),
        BuiltInWallpaper(
            id = ID_DOOMSDAY_ALT_02,
            label = "Cathédrale",
            subtitle = "Avengers: Doomsday • Vitraux Émeraude",
            drawableRes = R.drawable.doomsday_alt_02
        ),
        BuiltInWallpaper(
            id = ID_DOOM_MAIN_4K,
            label = "Doom 4K",
            subtitle = "Classique • Édition Originale",
            drawableRes = R.drawable.doom_wallpaper_main
        ),
        BuiltInWallpaper(
            id = ID_PHOTO_01,
            label = "Masque",
            subtitle = "Visuel • 01",
            drawableRes = R.drawable.doom_photo_01
        ),
        BuiltInWallpaper(
            id = ID_PHOTO_02,
            label = "Émeraude",
            subtitle = "Visuel • 02",
            drawableRes = R.drawable.doom_photo_02
        ),
        BuiltInWallpaper(
            id = ID_PHOTO_03,
            label = "Sceau",
            subtitle = "Visuel • 03",
            drawableRes = R.drawable.doom_photo_03
        ),
        BuiltInWallpaper(
            id = ID_PHOTO_04,
            label = "Gantelet",
            subtitle = "Visuel • 04",
            drawableRes = R.drawable.doom_photo_04
        )
    )

    fun findBuiltIn(choiceId: String): BuiltInWallpaper =
        builtInWallpapers.firstOrNull { it.id == choiceId } ?: builtInWallpapers.first()

    @DrawableRes
    fun resolveDrawable(choiceId: String): Int = findBuiltIn(choiceId).drawableRes

    fun resolveLabel(choiceId: String): String =
        if (choiceId == ID_CUSTOM) "Ma photo" else findBuiltIn(choiceId).label

    fun resolveSubtitle(choiceId: String): String =
        if (choiceId == ID_CUSTOM) "Photo personnelle • Cadrage libre" else findBuiltIn(choiceId).subtitle

    fun isValidChoice(choiceId: String): Boolean =
        choiceId == ID_CUSTOM || builtInWallpapers.any { it.id == choiceId }
}
