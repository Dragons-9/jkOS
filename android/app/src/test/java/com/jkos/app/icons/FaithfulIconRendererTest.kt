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
    fun monochromeDarkGlyph_isLiftedToVividEmeraldMintWithGreenDominant() {
        val w = 24
        val h = 24
        val pixels = IntArray(w * h)
        val black = 0xFF0A0A0A.toInt()
        for (y in 6 until 18) {
            for (x in 6 until 18) {
                pixels[y * w + x] = black
            }
        }

        val styled = FaithfulIconStyleMath.styleLogoPixels(pixels, w, h, isVioletTheme = false)
        assertFalse(styled.isFullArtwork)
        assertEquals(12 * 12, styled.visiblePixelCount)
        assertEquals(0, (styled.pixels[0] ushr 24) and 0xFF)

        val topGlyphPixel = styled.pixels[6 * w + 12]
        val bottomGlyphPixel = styled.pixels[17 * w + 12]
        assertEquals(255, (topGlyphPixel ushr 24) and 0xFF)
        assertEquals(255, (bottomGlyphPixel ushr 24) and 0xFF)

        // Green channel must clearly dominate red & blue on doom_emerald (no washed-out grey/white!)
        val topR = (topGlyphPixel ushr 16) and 0xFF
        val topG = (topGlyphPixel ushr 8) and 0xFF
        val topB = topGlyphPixel and 0xFF
        assertTrue("Top glyph green ($topG) must dominate R($topR) & B($topB)", topG > topR + 20 && topG > topB + 10)

        val botR = (bottomGlyphPixel ushr 16) and 0xFF
        val botG = (bottomGlyphPixel ushr 8) and 0xFF
        val botB = bottomGlyphPixel and 0xFF
        assertTrue("Bottom glyph green ($botG) must strongly dominate R($botR) & B($botB)", botG > botR * 2 && botG > botB + 40)

        val topLum = FaithfulIconStyleMath.relativeLuminance(topGlyphPixel)
        val bottomLum = FaithfulIconStyleMath.relativeLuminance(bottomGlyphPixel)
        val frameLum = FaithfulIconStyleMath.relativeLuminance(FaithfulIconStyleMath.FRAME_BOTTOM_ARGB)

        assertTrue("Expected bright luminous emerald top glyph (>0.75), got $topLum", topLum > 0.75f)
        assertTrue("Expected vivid emerald bottom glyph (>0.55), got $bottomLum", bottomLum > 0.55f)
        assertTrue("Expected top-to-bottom emerald metallic sheen", topLum > bottomLum)
        assertTrue("Expected crisp contrast over dark obsidian plate", topLum - frameLum > 0.70f)
    }

    @Test
    fun monochromeDarkGlyph_usesElectricVioletAndLavenderOnPhantomViolet() {
        val w = 24
        val h = 24
        val pixels = IntArray(w * h)
        val black = 0xFF0A0A0A.toInt()
        for (y in 6 until 18) {
            for (x in 6 until 18) {
                pixels[y * w + x] = black
            }
        }

        val styled = FaithfulIconStyleMath.styleLogoPixels(pixels, w, h, isVioletTheme = true)
        val botPixel = styled.pixels[17 * w + 12]
        val r = (botPixel ushr 16) and 0xFF
        val g = (botPixel ushr 8) and 0xFF
        val b = botPixel and 0xFF
        assertTrue("Violet logo R($r) & B($b) must clearly exceed G($g)", r > g + 50 && b > g + 80)
        assertTrue("Violet logo must stand out cleanly over dark plum plate", FaithfulIconStyleMath.relativeLuminance(botPixel) > 0.35f)
    }

    @Test
    fun multiToneLogo_preservesSilhouetteAndInternalDetailContrastInEmerald() {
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

        val styled = FaithfulIconStyleMath.styleLogoPixels(pixels, w, h, isVioletTheme = false)
        assertFalse(styled.isFullArtwork)
        assertEquals(0, (styled.pixels[0] ushr 24) and 0xFF)

        val bodyPx = styled.pixels[8 * w + 8]
        val playPx = styled.pixels[15 * w + 15]
        val bodyLum = FaithfulIconStyleMath.relativeLuminance(bodyPx)
        val playLum = FaithfulIconStyleMath.relativeLuminance(playPx)
        val frameLum = FaithfulIconStyleMath.relativeLuminance(FaithfulIconStyleMath.FRAME_TOP_ARGB)

        val bodyG = (bodyPx ushr 8) and 0xFF
        val bodyR = (bodyPx ushr 16) and 0xFF
        assertTrue("Midtone brand body must be vivid emerald (G=$bodyG >> R=$bodyR)", bodyG > bodyR + 120)
        assertTrue("Colored logo body ($bodyLum) must stand out clearly over dark plate ($frameLum)", bodyLum > 0.45f)
        assertTrue("Inner highlight glyph ($playLum) must shine brighter than body ($bodyLum)", playLum > bodyLum + 0.18f)
        assertTrue("Inner highlight glyph ($playLum) should be luminous mint (>0.82)", playLum > 0.82f)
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

        val styled = FaithfulIconStyleMath.styleLogoPixels(pixels, w, h, isVioletTheme = false)
        val circleLum = FaithfulIconStyleMath.relativeLuminance(styled.pixels[6 * w + 12])
        val waveLum = FaithfulIconStyleMath.relativeLuminance(styled.pixels[12 * w + 12])

        assertTrue("Outer brand shape ($circleLum) should be bright emerald-mint", circleLum > 0.72f)
        assertTrue("Dark inner detail ($waveLum) should remain carved deep obsidian (<0.18)", waveLum < 0.18f)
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

        val styled = FaithfulIconStyleMath.styleLogoPixels(pixels, w, h, isVioletTheme = false)
        assertFalse("Uniform carrier background should not be treated as full-bleed artwork", styled.isFullArtwork)
        assertEquals(0, (styled.pixels[0] ushr 24) and 0xFF)
        val center = styled.pixels[12 * w + 12]
        assertEquals(255, (center ushr 24) and 0xFF)
        assertTrue(FaithfulIconStyleMath.relativeLuminance(center) > 0.65f)
    }

    @Test
    fun opaqueDarkEmeraldAndPlumPlates_preventHyperOsWhiteWashAndKeepCompactLogo() {
        assertEquals("faithful", DoomPrefs.ICON_STYLE_FAITHFUL)
        assertEquals("classic", DoomPrefs.ICON_STYLE_CLASSIC)

        // Fully opaque (alpha = 255) dark emerald-obsidian plate prevents HyperOS white backdrop grey-wash
        assertEquals(255, FaithfulIconStyleMath.FRAME_PLATE_ALPHA)
        for (plateArgb in intArrayOf(
            FaithfulIconStyleMath.FRAME_TOP_ARGB,
            FaithfulIconStyleMath.FRAME_MID_ARGB,
            FaithfulIconStyleMath.FRAME_BOTTOM_ARGB
        )) {
            val a = (plateArgb ushr 24) and 0xFF
            val r = (plateArgb ushr 16) and 0xFF
            val g = (plateArgb ushr 8) and 0xFF
            val b = plateArgb and 0xFF
            assertEquals("Plate must be opaque alpha=255 for HyperOS", 255, a)
            assertTrue("Glass plate must be dark emerald (g > b > r), got rgb($r,$g,$b)", g > b && b > r)
            assertTrue("Glass plate must be deep obsidian (lum < 0.12), got ${FaithfulIconStyleMath.relativeLuminance(plateArgb)}",
                FaithfulIconStyleMath.relativeLuminance(plateArgb) < 0.12f)
        }
        assertEquals(0xFF0B2116.toInt(), FaithfulIconStyleMath.FRAME_TOP_ARGB)
        assertEquals(0xFF06130C.toInt(), FaithfulIconStyleMath.FRAME_MID_ARGB)
        assertEquals(0xFF040B07.toInt(), FaithfulIconStyleMath.FRAME_BOTTOM_ARGB)

        // Phantom Violet opaque deep plum plate (#170924 -> #11061B -> #0B0412)
        for (plateArgb in intArrayOf(
            FaithfulIconStyleMath.VIOLET_FRAME_TOP_ARGB,
            FaithfulIconStyleMath.VIOLET_FRAME_MID_ARGB,
            FaithfulIconStyleMath.VIOLET_FRAME_BOTTOM_ARGB
        )) {
            val a = (plateArgb ushr 24) and 0xFF
            val r = (plateArgb ushr 16) and 0xFF
            val g = (plateArgb ushr 8) and 0xFF
            val b = plateArgb and 0xFF
            assertEquals("Violet plate must be opaque alpha=255", 255, a)
            assertTrue("Violet plate must lean deep plum (b > r > g)", b > r && r > g)
        }
        assertEquals(FaithfulIconStyleMath.VIOLET_FRAME_MID_ARGB, FaithfulIconStyleMath.frameMidArgb(isVioletTheme = true))
        assertEquals(FaithfulIconStyleMath.FRAME_MID_ARGB, FaithfulIconStyleMath.frameMidArgb(isVioletTheme = false))

        // Full-bleed edge-to-edge plate (0% outer margin) + compact ~54% inner logo scale
        assertEquals(0.0f, FaithfulIconStyleMath.ICON_INSET_FRACTION, 0.0001f)
        assertEquals(192f, FaithfulIconStyleMath.computeVisibleCardSizePx(192), 0.01f)
        assertEquals(0.54f, FaithfulIconStyleMath.LOGO_SCALE_FRACTION, 0.001f)
        val logoInset = FaithfulIconStyleMath.computeLogoInsetPx(192, isFullArtwork = false)
        assertEquals(192f * 0.23f, logoInset, 0.1f)

        // Crisp emerald & violet rim colors + subtle diagonal specular sheen
        assertEquals(FaithfulIconStyleMath.EMERALD_VIVID_ARGB, FaithfulIconStyleMath.emeraldRimColorAt(0f))
        assertEquals(FaithfulIconStyleMath.EMERALD_PRIMARY_ARGB, FaithfulIconStyleMath.emeraldRimColorAt(0.5f))
        assertEquals(FaithfulIconStyleMath.VIOLET_VIVID_ARGB, FaithfulIconStyleMath.violetRimColorAt(0f))
        assertEquals(FaithfulIconStyleMath.VIOLET_PRIMARY_ARGB, FaithfulIconStyleMath.violetRimColorAt(0.5f))
        assertEquals(0x32FFFFFF, FaithfulIconStyleMath.SPECULAR_TOP_ARGB)
        assertEquals(0x00FFFFFF, FaithfulIconStyleMath.SPECULAR_BOTTOM_ARGB)

        // Separate cache keys per theme
        assertNotEquals(
            FaithfulIconRenderer.cacheKey("com.whatsapp", 192, isVioletTheme = false),
            FaithfulIconRenderer.cacheKey("com.whatsapp", 192, isVioletTheme = true)
        )
        assertNull(FaithfulIconStyleMath.detectOpaqueEdgeBackground(IntArray(16) { 0 }, 4, 4))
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

        val extracted = FaithfulIconStyleMath.extractClassicLogoPixels(pixels, w, h, isVioletTheme = false)
        assertEquals(12 * 12, extracted.visiblePixelCount)
        assertEquals(0, (extracted.pixels[2 * w + 20] ushr 24) and 0xFF)
        assertEquals(0, (extracted.pixels[10 * w + 10] ushr 24) and 0xFF)
        val center = extracted.pixels[20 * w + 20]
        assertEquals(255, (center ushr 24) and 0xFF)
        assertTrue("Extracted classic glyph must stay bright (>0.80)", FaithfulIconStyleMath.relativeLuminance(center) > 0.80f)
        val g = (center ushr 8) and 0xFF
        val r = (center ushr 16) and 0xFF
        assertTrue("Extracted classic glyph should have crisp emerald-mint tint (G=$g > R=$r)", g > r)
    }
}
