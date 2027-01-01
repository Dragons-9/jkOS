package com.jkos.app.theme

import android.content.Context
import android.graphics.Color
import com.jkos.app.R
import com.jkos.app.data.DoomPrefs
import com.jkos.app.widget.BatteryWidgetProvider
import com.jkos.app.widget.ClockWidgetProvider
import com.jkos.app.widget.GeminiShortcutWidgetProvider
import com.jkos.app.widget.PhotoWidgetProvider
import com.jkos.app.widget.WeatherWidgetProvider

/**
 * Extensible multi-theme registry for jkOS.
 * Ships with 2 built-in themes:
 * - [THEME_DOOM_EMERALD]: Dr. Doom — Emerald (default: bold emerald `#00C853`/`#10E068` on `#050806`)
 * - [THEME_PHANTOM_VIOLET]: Flammes Violettes / Phantom Violet (`#0C0512`, `#1E0B2B`/`#2A113B`,
 *   `#A855F7`/`#9C27FF`, neon magenta `#E040FB`/`#F062FF`, `#F8F0FF`/`#D1B3FF`)
 */
object ThemeEngine {

    const val THEME_DOOM_EMERALD = "doom_emerald"
    const val THEME_PHANTOM_VIOLET = "phantom_violet"

    val doomEmerald = ThemePack(
        id = THEME_DOOM_EMERALD,
        displayName = "Dr. Doom — Emerald",
        subtitle = "Émeraude & Runes",
        heroKicker = "THÈME ACTIF • 4K AMOLED",
        heroTitle = "Dr. Doom — Emerald",
        widgetBrandTag = "DOOM OS • LATVÉRIE",
        bgColorHex = "#050806",
        glassFillHex = "#0C1711",
        accentPrimaryHex = "#00C853",
        accentVividHex = "#10E068",
        textPrimaryHex = "#F2FBF5",
        textSecondaryHex = "#9EC2AD",
        onAccentHex = "#03140A",
        orb1Rgb = Triple(0, 230, 118),
        orb2Rgb = Triple(16, 224, 104),
        orb3Rgb = Triple(0, 200, 83),
        wallpaperDrawableRes = R.drawable.doom_wallpaper_main,
        wallpaperFocusBias = 0.44f,
        ctaBgRes = R.drawable.bg_liquid_cta,
        ctaAuraRes = R.drawable.bg_liquid_cta_aura,
        pillOutlineRes = R.drawable.bg_liquid_pill_outline,
        navIndicatorRes = R.drawable.bg_liquid_nav_indicator,
        widgetFrameRes = R.drawable.bg_doom_widget_frame,
        liveEffectStyle = LiveEffectStyle.LATVERIAN_RUNES_EMBERS
    )

    val phantomViolet = ThemePack(
        id = THEME_PHANTOM_VIOLET,
        displayName = "Flammes Violettes",
        subtitle = "Phantom Violet • Néon",
        heroKicker = "THÈME ACTIF • PHANTOM VIOLET",
        heroTitle = "Flammes Violettes",
        widgetBrandTag = "jkOS • PHANTOM VIOLET",
        bgColorHex = "#0C0512",
        glassFillHex = "#1E0B2B",
        accentPrimaryHex = "#A855F7",
        accentVividHex = "#E040FB",
        textPrimaryHex = "#F8F0FF",
        textSecondaryHex = "#D1B3FF",
        onAccentHex = "#12041C",
        orb1Rgb = Triple(168, 85, 247),  // Electric violet (#A855F7)
        orb2Rgb = Triple(224, 64, 251),  // Neon magenta-pink (#E040FB)
        orb3Rgb = Triple(156, 39, 255),  // Vivid violet core (#9C27FF)
        wallpaperDrawableRes = R.drawable.phantom_wallpaper_main,
        wallpaperFocusBias = 0.50f,
        ctaBgRes = R.drawable.bg_violet_cta,
        ctaAuraRes = R.drawable.bg_violet_cta_aura,
        pillOutlineRes = R.drawable.bg_violet_pill_outline,
        navIndicatorRes = R.drawable.bg_violet_nav_indicator,
        widgetFrameRes = R.drawable.bg_violet_widget_frame,
        liveEffectStyle = LiveEffectStyle.PHANTOM_VIOLET_FLAMES
    )

    val themes: List<ThemePack> = listOf(doomEmerald, phantomViolet)

    val defaultTheme: ThemePack = doomEmerald

    fun getById(id: String?): ThemePack =
        themes.firstOrNull { it.id == id } ?: defaultTheme

    fun getActiveTheme(context: Context): ThemePack =
        getById(DoomPrefs.getActiveThemeId(context))

    fun setActiveTheme(context: Context, themeId: String): ThemePack {
        val resolved = getById(themeId)
        DoomPrefs.setActiveThemeId(context, resolved.id)
        refreshAllWidgetsForTheme(context)
        return resolved
    }

    fun parseColorSafe(hex: String, fallback: Int): Int =
        try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            fallback
        }

    fun refreshAllWidgetsForTheme(context: Context) {
        ClockWidgetProvider.updateAll(context)
        WeatherWidgetProvider.refreshCachedDisplay(context)
        PhotoWidgetProvider.updateAllPhotoWidgets(context)
        BatteryWidgetProvider.updateAll(context)
        GeminiShortcutWidgetProvider.updateAll(context)
    }
}
