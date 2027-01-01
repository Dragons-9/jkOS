package com.jkos.app.theme

import com.jkos.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeEngineTest {

    @Test
    fun registry_exposesDoomEmeraldAndPhantomVioletThemes() {
        assertEquals(2, ThemeEngine.themes.size)
        assertEquals(ThemeEngine.THEME_DOOM_EMERALD, ThemeEngine.defaultTheme.id)

        val doom = ThemeEngine.getById(ThemeEngine.THEME_DOOM_EMERALD)
        assertEquals("Dr. Doom — Emerald", doom.displayName)
        assertEquals("#050806", doom.bgColorHex)
        assertEquals("#00C853", doom.accentPrimaryHex)
        assertEquals("#10E068", doom.accentVividHex)
        assertEquals(R.drawable.doom_user_custom, doom.wallpaperDrawableRes)
        assertEquals(LiveEffectStyle.LATVERIAN_RUNES_EMBERS, doom.liveEffectStyle)
        assertFalse(ThemeEngine.isVioletTheme(doom))

        val violet = ThemeEngine.getById(ThemeEngine.THEME_PHANTOM_VIOLET)
        assertEquals("Flammes Violettes", violet.displayName)
        assertEquals("#0C0512", violet.bgColorHex)
        assertEquals("#1E0B2B", violet.glassFillHex)
        assertEquals("#A855F7", violet.accentPrimaryHex)
        assertEquals("#E040FB", violet.accentVividHex)
        assertEquals("#F8F0FF", violet.textPrimaryHex)
        assertEquals("#D1B3FF", violet.textSecondaryHex)
        assertEquals(R.drawable.phantom_wallpaper_main, violet.wallpaperDrawableRes)
        assertEquals(LiveEffectStyle.PHANTOM_VIOLET_FLAMES, violet.liveEffectStyle)
        assertTrue(ThemeEngine.isVioletTheme(violet))

        // Verify zero RP wording in theme metadata
        val forbidden = listOf("latvérie", "fatalis", "armure", "réacteur", "citadelle")
        for (theme in ThemeEngine.themes) {
            val combined = "${theme.displayName} ${theme.subtitle} ${theme.heroKicker} ${theme.heroTitle} ${theme.widgetBrandTag}".lowercase()
            for (word in forbidden) {
                assertFalse("Unexpected RP word '$word' in theme '${theme.id}'", combined.contains(word))
            }
        }
    }

    @Test
    fun getById_fallsBackSafelyToDefaultThemeOnUnknownOrNullId() {
        assertEquals(ThemeEngine.defaultTheme, ThemeEngine.getById(null))
        assertEquals(ThemeEngine.defaultTheme, ThemeEngine.getById("non_existent_theme"))
        assertTrue(ThemeEngine.themes.map { it.id }.toSet().size == ThemeEngine.themes.size)
    }
}
