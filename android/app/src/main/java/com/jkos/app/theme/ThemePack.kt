package com.jkos.app.theme

import androidx.annotation.DrawableRes

enum class LiveEffectStyle {
    LATVERIAN_RUNES_EMBERS,
    PHANTOM_VIOLET_FLAMES
}

/**
 * Immutable visual & behavioral specification for a jkOS theme pack.
 * Adding a new theme requires only registering a new [ThemePack] in [ThemeEngine.themes].
 */
data class ThemePack(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val heroKicker: String,
    val heroTitle: String,
    val widgetBrandTag: String,
    val bgColorHex: String,
    val glassFillHex: String,
    val accentPrimaryHex: String,
    val accentVividHex: String,
    val textPrimaryHex: String,
    val textSecondaryHex: String,
    val onAccentHex: String,
    val orb1Rgb: Triple<Int, Int, Int>,
    val orb2Rgb: Triple<Int, Int, Int>,
    val orb3Rgb: Triple<Int, Int, Int>,
    @DrawableRes val wallpaperDrawableRes: Int,
    val wallpaperFocusBias: Float,
    @DrawableRes val ctaBgRes: Int,
    @DrawableRes val ctaAuraRes: Int,
    @DrawableRes val pillOutlineRes: Int,
    @DrawableRes val navIndicatorRes: Int,
    @DrawableRes val widgetFrameRes: Int,
    val liveEffectStyle: LiveEffectStyle
)
