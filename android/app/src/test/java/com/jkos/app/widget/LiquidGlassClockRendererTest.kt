package com.jkos.app.widget

import com.jkos.app.data.DoomPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class LiquidGlassClockRendererTest {

    @Test
    fun depthClockDefaultsAndClamping_areSafeAndEnabledByDefault() {
        assertEquals("wallpaper_depth_clock_enabled", DoomPrefs.KEY_DEPTH_CLOCK_ENABLED)
        assertEquals("wallpaper_depth_clock_y", DoomPrefs.KEY_DEPTH_CLOCK_Y)
        assertEquals("wallpaper_depth_clock_page", DoomPrefs.KEY_DEPTH_CLOCK_PAGE)
        assertEquals("wallpaper_depth_clock_page_index", DoomPrefs.KEY_DEPTH_CLOCK_PAGE_INDEX)
        assertEquals(-1, DoomPrefs.PAGE_INDEX_ALL)
        assertEquals("center", DoomPrefs.PAGE_CENTER)
        assertTrue(LiquidGlassClockSpec.DEFAULT_DEPTH_CLOCK_ENABLED)
        assertTrue(LiquidGlassClockSpec.DEPTH_HERO_SHOWS_DATE_ABOVE)
        assertTrue(
            "Depth hero date size ratio should be refined (~18-22% smaller than 0.21f)",
            LiquidGlassClockSpec.DEPTH_HERO_DATE_SIZE_RATIO in 0.16f..0.175f
        )
        assertEquals(0.21f, LiquidGlassClockSpec.DEFAULT_DEPTH_CLOCK_Y, 0.0001f)

        assertEquals(LiquidGlassClockSpec.MIN_DEPTH_CLOCK_Y, LiquidGlassClockSpec.clampDepthClockY(0.02f), 0.0001f)
        assertEquals(LiquidGlassClockSpec.MAX_DEPTH_CLOCK_Y, LiquidGlassClockSpec.clampDepthClockY(0.95f), 0.0001f)
        assertEquals(LiquidGlassClockSpec.DEFAULT_DEPTH_CLOCK_Y, LiquidGlassClockSpec.clampDepthClockY(Float.NaN), 0.0001f)

        assertEquals(21, LiquidGlassClockSpec.depthClockYToPercent(0.21f))
        assertEquals(0.24f, LiquidGlassClockSpec.depthClockPercentToY(24), 0.0001f)
    }

    @Test
    fun timeAndFrenchDateFormatting_produceCrispCleanLabels() {
        assertEquals("09:05", LiquidGlassClockSpec.formatTimeHHmm(9, 5))
        assertEquals("23:59", LiquidGlassClockSpec.formatTimeHHmm(23, 59))
        assertEquals("00:00", LiquidGlassClockSpec.formatTimeHHmm(-2, -1))
        assertEquals("23:59", LiquidGlassClockSpec.formatTimeHHmm(99, 99))

        assertEquals("Ven 1 Jan", LiquidGlassClockSpec.formatShortFrenchDate(Calendar.FRIDAY, 1, Calendar.JANUARY))
        assertEquals("Dim 18 Déc", LiquidGlassClockSpec.formatShortFrenchDate(Calendar.SUNDAY, 18, Calendar.DECEMBER))
    }

    @Test
    fun computeBinderSafeWidgetSize_keepsClockAndPhotoCrispUnder1MbBinderLimit() {
        val (w4x2, h4x2) = LiquidGlassClockSpec.computeBinderSafeWidgetSize(280, 140, density = 3.0f)
        assertTrue("4x2 clock width ($w4x2) should be crisp >= 600px", w4x2 >= 600)
        assertTrue("4x2 raw ARGB_8888 (${w4x2 * h4x2 * 4} B) must stay safely under 1 MB Binder cap", w4x2 * h4x2 * 4 <= 900_000)
        assertEquals(2.0f, w4x2.toFloat() / h4x2.toFloat(), 0.05f)

        val (w2x2, h2x2) = LiquidGlassClockSpec.computeBinderSafeWidgetSize(150, 150, density = 3.0f)
        assertTrue("2x2 clock width ($w2x2) should be crisp >= 420px", w2x2 >= 420)
        assertEquals(w2x2, h2x2)
        assertTrue(w2x2 * h2x2 * 4 <= 900_000)
    }

    @Test
    fun outerSilhouetteRimMaskAndThemeAccents_matchSpec() {
        assertTrue(LiquidGlassClockSpec.USE_OUTER_SILHOUETTE_RIM_MASK)
        val visible = LiquidGlassClockSpec.computeOuterRimVisibleWidthPx(textSizePx = 220f, supersample = 2.0f)
        val masked = LiquidGlassClockSpec.computeMaskedStrokeWidthPx(textSizePx = 220f, supersample = 2.0f)
        assertTrue("Visible outer rim ($visible) should be crisp and thin", visible in 2.5f..6.5f)
        assertEquals("Pre-DST_OUT stroke width must be exactly 2x visible rim width", visible * 2.0f, masked, 0.0001f)

        val emeraldRim = LiquidGlassClockSpec.rimAccentBottomArgb(isVioletTheme = false)
        val violetRim = LiquidGlassClockSpec.rimAccentBottomArgb(isVioletTheme = true)
        assertEquals(LiquidGlassClockSpec.RIM_BOTTOM_EMERALD_ARGB, emeraldRim)
        assertEquals(LiquidGlassClockSpec.RIM_BOTTOM_VIOLET_ARGB, violetRim)
        assertNotEquals(emeraldRim, violetRim)
    }
}
