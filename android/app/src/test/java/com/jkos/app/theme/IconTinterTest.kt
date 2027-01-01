package com.jkos.app.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconTinterTest {

    private fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    private fun alpha(c: Int) = (c ushr 24) and 0xFF
    private fun red(c: Int) = (c ushr 16) and 0xFF
    private fun green(c: Int) = (c ushr 8) and 0xFF
    private fun blue(c: Int) = c and 0xFF

    @Test
    fun doomEmeraldTheme_returnsPixelUnchanged() {
        val emerald = argb(0xFF, 0x00, 0xC8, 0x53)
        val semiTransparent = argb(0x88, 0x10, 0xE0, 0x68)
        assertEquals(emerald, IconTinter.tintPixelForTheme(emerald, ThemeEngine.THEME_DOOM_EMERALD))
        assertEquals(semiTransparent, IconTinter.tintPixelForTheme(semiTransparent, ThemeEngine.THEME_DOOM_EMERALD))
    }

    @Test
    fun phantomViolet_mapsVividEmeraldToElectricVioletAndMagenta() {
        val primaryEmerald = argb(0xFF, 0x00, 0xC8, 0x53) // #00C853
        val outPrimary = IconTinter.tintPixelForTheme(primaryEmerald, ThemeEngine.THEME_PHANTOM_VIOLET)
        assertEquals(0xFF, alpha(outPrimary))
        assertTrue("Expected R > G for electric violet, got R=${red(outPrimary)} G=${green(outPrimary)}", red(outPrimary) > green(outPrimary) + 80)
        assertTrue("Expected B > G for electric violet, got B=${blue(outPrimary)} G=${green(outPrimary)}", blue(outPrimary) > green(outPrimary) + 120)

        val vividEmerald = argb(0xFF, 0x10, 0xE0, 0x68) // #10E068
        val outVivid = IconTinter.tintPixelForTheme(vividEmerald, ThemeEngine.THEME_PHANTOM_VIOLET)
        assertEquals(0xFF, alpha(outVivid))
        assertTrue("Brighter emerald should produce brighter magenta-violet R", red(outVivid) > red(outPrimary))
        assertTrue("Expected strong violet-magenta B", blue(outVivid) >= 220)
        assertTrue("Expected R > G && B > G", red(outVivid) > green(outVivid) && blue(outVivid) > green(outVivid))
    }

    @Test
    fun phantomViolet_preservesAlphaAndKeepsWhiteBrightAndNeutral() {
        val transparent = argb(0x00, 0x00, 0xC8, 0x53)
        assertEquals(transparent, IconTinter.tintPixelForTheme(transparent, ThemeEngine.THEME_PHANTOM_VIOLET))

        val partialAlpha = argb(0x64, 0x10, 0xE0, 0x68)
        assertEquals(0x64, alpha(IconTinter.tintPixelForTheme(partialAlpha, ThemeEngine.THEME_PHANTOM_VIOLET)))

        val pureWhite = argb(0xFF, 0xFF, 0xFF, 0xFF)
        val outWhite = IconTinter.tintPixelForTheme(pureWhite, ThemeEngine.THEME_PHANTOM_VIOLET)
        assertEquals(0xFF, alpha(outWhite))
        assertTrue(red(outWhite) >= 245 && green(outWhite) >= 240 && blue(outWhite) >= 245)
    }

    @Test
    fun phantomViolet_shiftsDarkObsidianShadowToDeepPlum() {
        val obsidian = argb(0xFF, 0x06, 0x0A, 0x08) // #060A08
        val out = IconTinter.tintPixelForTheme(obsidian, ThemeEngine.THEME_PHANTOM_VIOLET)
        assertEquals(0xFF, alpha(out))
        assertTrue("Shadow must stay dark", red(out) < 40 && green(out) < 25 && blue(out) < 55)
        assertTrue("Shadow should lean plum (R > G and B > G)", red(out) > green(out) && blue(out) > green(out))
    }
}
