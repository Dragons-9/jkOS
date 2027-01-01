package com.jkos.app.theme

import org.junit.Assert.assertEquals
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
        assertEquals(LiveEffectStyle.LATVERIAN_RUNES_EMBERS, doom.liveEffectStyle)

        val violet = ThemeEngine.getById(ThemeEngine.THEME_PHANTOM_VIOLET)
        assertEquals("Flammes Violettes", violet.displayName)
        assertEquals("#0C0512", violet.bgColorHex)
        assertEquals("#1E0B2B", violet.glassFillHex)
        assertEquals("#A855F7", violet.accentPrimaryHex)
        assertEquals("#E040FB", violet.accentVividHex)
        assertEquals("#F8F0FF", violet.textPrimaryHex)
        assertEquals("#D1B3FF", violet.textSecondaryHex)
        assertEquals(LiveEffectStyle.PHANTOM_VIOLET_FLAMES, violet.liveEffectStyle)
    }

    @Test
    fun getById_fallsBackSafelyToDefaultThemeOnUnknownOrNullId() {
        assertEquals(ThemeEngine.defaultTheme, ThemeEngine.getById(null))
        assertEquals(ThemeEngine.defaultTheme, ThemeEngine.getById("non_existent_theme"))
        assertTrue(ThemeEngine.themes.map { it.id }.toSet().size == ThemeEngine.themes.size)
    }
}
