package com.jkos.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryRuneRendererTest {

    @Test
    fun clampingAndSweepAngle_map0To100PercentLinearly() {
        assertEquals(0, BatteryRuneMath.clampPercent(-15))
        assertEquals(0, BatteryRuneMath.clampPercent(0))
        assertEquals(50, BatteryRuneMath.clampPercent(50))
        assertEquals(100, BatteryRuneMath.clampPercent(140))

        assertEquals(0f, BatteryRuneMath.sweepAngleDeg(0), 0.001f)
        assertEquals(90f, BatteryRuneMath.sweepAngleDeg(25), 0.001f)
        assertEquals(180f, BatteryRuneMath.sweepAngleDeg(50), 0.001f)
        assertEquals(270f, BatteryRuneMath.sweepAngleDeg(75), 0.001f)
        assertEquals(360f, BatteryRuneMath.sweepAngleDeg(100), 0.001f)
        assertEquals(0.84f, BatteryRuneMath.normalizedFill(84), 0.0001f)
    }

    @Test
    fun accentColors_distinguishThemesNormalChargingAndLowBatteryCleanly() {
        assertFalse(BatteryRuneMath.isLowBattery(50, isCharging = false))
        assertTrue(BatteryRuneMath.isLowBattery(18, isCharging = false))
        assertFalse(BatteryRuneMath.isLowBattery(18, isCharging = true))

        // Doom Emerald theme
        assertEquals(BatteryRuneMath.ACCENT_NORMAL_ARGB, BatteryRuneMath.computeAccentColorArgb(75, isCharging = false, isVioletTheme = false))
        assertEquals(BatteryRuneMath.ACCENT_CHARGING_ARGB, BatteryRuneMath.computeAccentColorArgb(75, isCharging = true, isVioletTheme = false))
        assertEquals(BatteryRuneMath.ACCENT_CHARGING_ARGB, BatteryRuneMath.computeAccentColorArgb(10, isCharging = true, isVioletTheme = false))
        assertEquals(BatteryRuneMath.ACCENT_LOW_ARGB, BatteryRuneMath.computeAccentColorArgb(15, isCharging = false, isVioletTheme = false))

        // Phantom Violet theme
        assertEquals(BatteryRuneMath.VIOLET_NORMAL_ARGB, BatteryRuneMath.computeAccentColorArgb(75, isCharging = false, isVioletTheme = true))
        assertEquals(BatteryRuneMath.VIOLET_CHARGING_ARGB, BatteryRuneMath.computeAccentColorArgb(75, isCharging = true, isVioletTheme = true))
        assertEquals(BatteryRuneMath.ACCENT_LOW_ARGB, BatteryRuneMath.computeAccentColorArgb(15, isCharging = false, isVioletTheme = true))
    }

    @Test
    fun computeRuneWidgetSize_preservesAspectRatioAndStaysBinderSafe() {
        val (w2x1, h2x1) = BatteryRuneMath.computeRuneWidgetSize(160, 64, density = 3.0f)
        assertTrue("2x1 bitmap must be crisp >= 360px wide, got $w2x1", w2x1 >= 360)
        assertTrue("2x1 pixel budget must stay <= MAX_WIDGET_PIXELS", w2x1 * h2x1 <= BatteryRuneMath.MAX_WIDGET_PIXELS + 1024)
        assertEquals(160f / 64f, w2x1.toFloat() / h2x1.toFloat(), 0.08f)

        val (wLarge, hLarge) = BatteryRuneMath.computeRuneWidgetSize(360, 260, density = 3.0f)
        assertTrue("Large resized battery bitmap must stay Binder-safe (< 840 KB ARGB_8888)", wLarge * hLarge * 4 <= 840_000)
        assertEquals(360f / 260f, wLarge.toFloat() / hLarge.toFloat(), 0.06f)
    }

    @Test
    fun shouldShowPercent_hidesPercentIn1x1AndShowsInLargerSizes() {
        assertFalse(BatteryRuneMath.shouldShowPercent(64, 64))
        assertFalse(BatteryRuneMath.shouldShowPercent(80, 80))
        assertFalse(BatteryRuneMath.shouldShowPercent(115, 115))

        assertTrue(BatteryRuneMath.shouldShowPercent(148, 64))
        assertTrue(BatteryRuneMath.shouldShowPercent(150, 150))
        assertTrue(BatteryRuneMath.shouldShowPercent(80, 148))
        assertTrue(BatteryRuneMath.shouldShowPercent(220, 72))
    }
}
