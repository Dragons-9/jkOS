package com.jkos.app.icons

import com.jkos.app.data.DoomPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FaithfulIconRendererTest {

    @Test
    fun monochromeDarkGlyph_isLiftedToHighContrastLuminousSilverWhite() {
        val w = 24
        val h = 24
        val pixels = IntArray(w * h)
        val black = 0xFF0A0A0A.toInt()
        for (y in 6 until 18) {
            for (x in 6 until 18) {
                pixels[y * w + x] = black
            }
        }

        val styled = FaithfulIconStyleMath.styleLogoPixels(pixels, w, h)
        assertFalse(styled.isFullArtwork)
        assertEquals(12 * 12, styled.visiblePixelCount)
        assertEquals(0, (styled.pixels[0] ushr 24) and 0xFF)

        val topGlyphPixel = styled.pixels[6 * w + 12]
        val bottomGlyphPixel = styled.pixels[17 * w + 12]
        assertEquals(255, (topGlyphPixel ushr 24) and 0xFF)
        val topLum = FaithfulIconStyleMath.relativeLuminance(topGlyphPixel)
        val bottomLum = FaithfulIconStyleMath.relativeLuminance(bottomGlyphPixel)
        val frameLum = FaithfulIconStyleMath.relativeLuminance(FaithfulIconStyleMath.FRAME_BOTTOM_ARGB)

        assertTrue("Expected luminous top glyph (>0.85), got $topLum", topLum > 0.85f)
        assertTrue("Expected metallic silver bottom glyph (>0.70), got $bottomLum", bottomLum > 0.70f)
        assertTrue("Expected top-to-bottom silver gradient sheen", topLum > bottomLum)
        assertTrue("Expected strong contrast over dark metal frame", topLum - frameLum > 0.75f)
    }

    @Test
    fun multiToneLogo_preservesSilhouetteAndInternalDetailContrast() {
        val w = 32
        val h = 32
        val pixels = IntArray(w * h)
        val redBody = 0xFFE52D27.toInt()
        val whitePlay = 0xFFFFFFFF.toInt()
        for (y in 6 until 26) {
            for (x in 4 until 28) {
                pixels[y * w + x] = redBody
            }
        }
        for (y in 12 until 20) {
            for (x in 13 until 20) {
                pixels[y * w + x] = whitePlay
            }
        }

        val styled = FaithfulIconStyleMath.styleLogoPixels(pixels, w, h)
        assertFalse(styled.isFullArtwork)
        assertEquals(0, (styled.pixels[0] ushr 24) and 0xFF)

        val bodyLum = FaithfulIconStyleMath.relativeLuminance(styled.pixels[8 * w + 8])
        val playLum = FaithfulIconStyleMath.relativeLuminance(styled.pixels[15 * w + 15])
        val frameLum = FaithfulIconStyleMath.relativeLuminance(FaithfulIconStyleMath.FRAME_TOP_ARGB)

        assertTrue("Colored logo body ($bodyLum) must stand out clearly over metal frame ($frameLum)", bodyLum > 0.55f)
        assertTrue("Inner white glyph ($playLum) must shine brighter than body ($bodyLum)", playLum > bodyLum + 0.15f)
        assertTrue("Inner white glyph ($playLum) should be luminous white (>0.82)", playLum > 0.82f)
    }

    @Test
    fun darkCarvedDetailInsideBrightLogo_staysLegible() {
        val w = 24
        val h = 24
        val pixels = IntArray(w * h)
        val green = 0xFF1ED760.toInt()
        val darkWave = 0xFF080808.toInt()
        for (y in 4 until 20) {
            for (x in 4 until 20) {
                pixels[y * w + x] = green
            }
        }
        for (x in 8 until 16) {
            pixels[12 * w + x] = darkWave
        }

        val styled = FaithfulIconStyleMath.styleLogoPixels(pixels, w, h)
        val circleLum = FaithfulIconStyleMath.relativeLuminance(styled.pixels[6 * w + 12])
        val waveLum = FaithfulIconStyleMath.relativeLuminance(styled.pixels[12 * w + 12])

        assertTrue("Outer brand shape ($circleLum) should be bright silver/white", circleLum > 0.75f)
        assertTrue("Dark inner detail ($waveLum) should remain carved dark (<0.20)", waveLum < 0.20f)
    }

    @Test
    fun opaqueUniformBackgroundIcon_peelsSolidCarrierAndExtractsLogo() {
        val w = 24
        val h = 24
        val whiteBg = 0xFFFFFFFF.toInt()
        val blueLogo = 0xFF1A73E8.toInt()
        val pixels = IntArray(w * h) { whiteBg }
        for (y in 7 until 17) {
            for (x in 7 until 17) {
                pixels[y * w + x] = blueLogo
            }
        }

        val detectedBg = FaithfulIconStyleMath.detectOpaqueEdgeBackground(pixels, w, h)
        assertNotNull("Uniform white border should be detected", detectedBg)

        val styled = FaithfulIconStyleMath.styleLogoPixels(pixels, w, h)
        assertFalse("Uniform carrier background should not be treated as full-bleed artwork", styled.isFullArtwork)
        assertEquals(0, (styled.pixels[0] ushr 24) and 0xFF)
        val center = styled.pixels[12 * w + 12]
        assertEquals(255, (center ushr 24) and 0xFF)
        assertTrue(FaithfulIconStyleMath.relativeLuminance(center) > 0.75f)
    }

    @Test
    fun emeraldAndVioletRimConstants_matchDesignSpec() {
        assertEquals("faithful", DoomPrefs.ICON_STYLE_FAITHFUL)
        assertEquals("classic", DoomPrefs.ICON_STYLE_CLASSIC)

        assertEquals(FaithfulIconStyleMath.EMERALD_VIVID_ARGB, FaithfulIconStyleMath.emeraldRimColorAt(0f))
        assertEquals(FaithfulIconStyleMath.EMERALD_PRIMARY_ARGB, FaithfulIconStyleMath.emeraldRimColorAt(0.5f))
        assertEquals(FaithfulIconStyleMath.EMERALD_DEEP_ARGB, FaithfulIconStyleMath.emeraldRimColorAt(1f))

        for (t in floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            val c = FaithfulIconStyleMath.emeraldRimColorAt(t)
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            assertTrue("Green channel ($g) must dominate R($r) & B($b) at t=$t", g > r * 4 && g > b)
        }

        // Phantom Violet electric violet/magenta rim & deep plum plate (#12061B)
        assertEquals(FaithfulIconStyleMath.VIOLET_VIVID_ARGB, FaithfulIconStyleMath.violetRimColorAt(0f))
        assertEquals(FaithfulIconStyleMath.VIOLET_PRIMARY_ARGB, FaithfulIconStyleMath.violetRimColorAt(0.5f))
        assertEquals(FaithfulIconStyleMath.VIOLET_DEEP_ARGB, FaithfulIconStyleMath.violetRimColorAt(1f))
        assertEquals(0x0012061B, FaithfulIconStyleMath.frameMidArgb(isVioletTheme = true) and 0x00FFFFFF)
        assertEquals(0x00050C08, FaithfulIconStyleMath.frameMidArgb(isVioletTheme = false) and 0x00FFFFFF)

        // Separate cache keys per theme
        assertNotEquals(
            FaithfulIconRenderer.cacheKey("com.whatsapp", 192, isVioletTheme = false),
            FaithfulIconRenderer.cacheKey("com.whatsapp", 192, isVioletTheme = true)
        )

        assertTrue(FaithfulIconStyleMath.computeRimStrokeWidthPx(192) in 2.5f..4.5f)
        assertTrue(FaithfulIconStyleMath.computeCornerRadiusPx(192) in 32f..42f)
        assertNull(FaithfulIconStyleMath.detectOpaqueEdgeBackground(IntArray(16) { 0 }, 4, 4))
    }

    @Test
    fun trueClearEmeraldGlassPlateAndSleekInset_matchV2Spec() {
        val plateAlpha = FaithfulIconStyleMath.FRAME_PLATE_ALPHA
        val topAlpha = (FaithfulIconStyleMath.FRAME_TOP_ARGB ushr 24) and 0xFF
        val midAlpha = (FaithfulIconStyleMath.FRAME_MID_ARGB ushr 24) and 0xFF
        val botAlpha = (FaithfulIconStyleMath.FRAME_BOTTOM_ARGB ushr 24) and 0xFF

        assertTrue(plateAlpha in 64..96)
        assertTrue(topAlpha in 64..96)
        assertTrue(midAlpha in 64..96)
        assertTrue(botAlpha in 64..96)

        for (plateArgb in intArrayOf(
            FaithfulIconStyleMath.FRAME_TOP_ARGB,
            FaithfulIconStyleMath.FRAME_MID_ARGB,
            FaithfulIconStyleMath.FRAME_BOTTOM_ARGB
        )) {
            val r = (plateArgb ushr 16) and 0xFF
            val g = (plateArgb ushr 8) and 0xFF
            val b = plateArgb and 0xFF
            assertTrue("Glass plate must be dark emerald (g > b > r), got rgb($r,$g,$b)", g > b && b > r)
            assertTrue(FaithfulIconStyleMath.relativeLuminance(plateArgb) < 0.08f)
        }
        assertEquals(0x00050C08, FaithfulIconStyleMath.FRAME_MID_ARGB and 0x00FFFFFF)
        assertEquals(0x48FFFFFF, FaithfulIconStyleMath.SPECULAR_TOP_ARGB)
        assertEquals(0x00FFFFFF, FaithfulIconStyleMath.SPECULAR_BOTTOM_ARGB)

        assertEquals(0.125f, FaithfulIconStyleMath.ICON_INSET_FRACTION, 0.0001f)
        assertEquals(24f, FaithfulIconStyleMath.computeOuterInsetPx(192), 0.01f)
        assertEquals(144f, FaithfulIconStyleMath.computeVisibleCardSizePx(192), 0.01f)
    }

    @Test
    fun extractClassicLogoPixels_peelsDarkPlateAndLegacyBezelWhileKeepingGlyphOpaque() {
        val w = 40
        val h = 40
        val darkPlate = 0xFF0A140E.toInt()
        val legacyRim = 0xFF5DFFA2.toInt()
        val whiteGlyph = 0xFFD8E6DD.toInt()
        val pixels = IntArray(w * h) { darkPlate }

        for (x in 0 until w) {
            pixels[2 * w + x] = legacyRim
        }
        for (y in 14 until 26) {
            for (x in 14 until 26) {
                pixels[y * w + x] = whiteGlyph
            }
        }

        val extracted = FaithfulIconStyleMath.extractClassicLogoPixels(pixels, w, h)
        assertEquals(12 * 12, extracted.visiblePixelCount)
        assertEquals(0, (extracted.pixels[2 * w + 20] ushr 24) and 0xFF)
        assertEquals(0, (extracted.pixels[10 * w + 10] ushr 24) and 0xFF)
        val center = extracted.pixels[20 * w + 20]
        assertEquals(255, (center ushr 24) and 0xFF)
        assertTrue("Extracted classic glyph must stay bright (>0.82)", FaithfulIconStyleMath.relativeLuminance(center) > 0.82f)
    }
}
