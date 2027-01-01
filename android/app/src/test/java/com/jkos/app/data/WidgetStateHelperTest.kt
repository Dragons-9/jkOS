package com.jkos.app.data

import com.jkos.app.wallpaper.WallpaperBitmapHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetStateHelperTest {

    private val sampleBuiltIns = listOf(
        WidgetStateHelper.PhotoSlot.BuiltInResource(1, "Masque"),
        WidgetStateHelper.PhotoSlot.BuiltInResource(2, "Latvérie"),
        WidgetStateHelper.PhotoSlot.BuiltInResource(3, "Sceau")
    )

    @Test
    fun buildPhotoPool_combinesCustomAndBuiltInVisuals() {
        val pool = WidgetStateHelper.buildPhotoPool(
            customPaths = listOf("/data/user_1.jpg", "  "),
            useBuiltIn = true,
            builtInItems = sampleBuiltIns
        )
        assertEquals(4, pool.size)
        assertEquals(WidgetStateHelper.PhotoSlot.CustomFile("/data/user_1.jpg"), pool[0])
    }

    @Test
    fun buildPhotoPool_fallsBackToBuiltInWhenCustomEmptyAndBuiltInDisabled() {
        val pool = WidgetStateHelper.buildPhotoPool(
            customPaths = emptyList(),
            useBuiltIn = false,
            builtInItems = sampleBuiltIns
        )
        assertEquals(3, pool.size)
    }

    @Test
    fun nextPhotoIndex_wrapsCleanlyAndHandlesNegativeOrZero() {
        assertEquals(1, WidgetStateHelper.nextPhotoIndex(0, 4))
        assertEquals(0, WidgetStateHelper.nextPhotoIndex(3, 4))
        assertEquals(0, WidgetStateHelper.nextPhotoIndex(-1, 4))
        assertEquals(0, WidgetStateHelper.nextPhotoIndex(5, 0))
        assertEquals("2/4", WidgetStateHelper.formatPhotoBadge(1, 4))
        assertEquals("0/0", WidgetStateHelper.formatPhotoBadge(0, 0))
    }

    @Test
    fun formatBatteryStatus_returnsAccurateFrenchArmorStates() {
        assertEquals("⚡ CHARGE COMPLÈTE", WidgetStateHelper.formatBatteryStatus(100, isCharging = true))
        assertEquals("⚡ RÉACTEUR EN CHARGE", WidgetStateHelper.formatBatteryStatus(65, isCharging = true))
        assertEquals("⚠ ÉNERGIE CRITIQUE", WidgetStateHelper.formatBatteryStatus(12, isCharging = false))
        assertEquals("ÉNERGIE FAIBLE", WidgetStateHelper.formatBatteryStatus(25, isCharging = false))
        assertEquals("ARMURE STABLE", WidgetStateHelper.formatBatteryStatus(60, isCharging = false))
        assertEquals("ARMURE OPTIMALE", WidgetStateHelper.formatBatteryStatus(92, isCharging = false))
    }

    @Test
    fun parseCoordinateInput_validatesLatLonRanges() {
        assertEquals(48.8566 to 2.3522, WidgetStateHelper.parseCoordinateInput("48.8566, 2.3522"))
        assertNull(WidgetStateHelper.parseCoordinateInput("Paris"))
        assertNull(WidgetStateHelper.parseCoordinateInput("95.0, 2.35"))
        assertNull(WidgetStateHelper.parseCoordinateInput("48.85, 200.0"))
    }

    @Test
    fun geminiCounter_incrementsAndResetsSafely() {
        assertEquals(1, WidgetStateHelper.incrementGeminiCounter(0))
        assertEquals(1, WidgetStateHelper.incrementGeminiCounter(-4))
        assertEquals(0, WidgetStateHelper.resetGeminiCounter())
        assertEquals("12/50 • Ouvrir", WidgetStateHelper.formatGeminiCounterLine(12, 50))
    }

    @Test
    fun manualWeatherCooldown_enforces60SecondWindow() {
        val base = 1_700_000_000_000L
        assertTrue(WidgetStateHelper.canManualRefreshWeather(nowMs = base, lastAttemptMs = 0L))
        assertFalse(WidgetStateHelper.canManualRefreshWeather(nowMs = base + 30_000L, lastAttemptMs = base))
        assertFalse(WidgetStateHelper.canManualRefreshWeather(nowMs = base + 59_999L, lastAttemptMs = base))
        assertTrue(WidgetStateHelper.canManualRefreshWeather(nowMs = base + 60_000L, lastAttemptMs = base))
    }

    @Test
    fun autoWeatherRefresh_respectsNormalVsEcoStaleAnd5MinAttemptGap() {
        val min = 60_000L
        val t0 = 1_700_000_000_000L

        // Empty cache should trigger immediately if no recent attempt
        assertTrue(WidgetStateHelper.shouldAutoRefreshWeather(t0, lastSuccessMs = 0L, lastAttemptMs = 0L, isNormalIntensity = false))

        // Rapid wake within 5 minutes of previous attempt is always suppressed (even if cache stale/empty)
        assertFalse(WidgetStateHelper.shouldAutoRefreshWeather(t0 + 4 * min, lastSuccessMs = 0L, lastAttemptMs = t0, isNormalIntensity = true))
        assertTrue(WidgetStateHelper.shouldAutoRefreshWeather(t0 + 5 * min, lastSuccessMs = 0L, lastAttemptMs = t0, isNormalIntensity = true))

        // Normal mode stale after 30 min; Éco mode stale after 60 min
        assertFalse(WidgetStateHelper.shouldAutoRefreshWeather(t0 + 29 * min, lastSuccessMs = t0, lastAttemptMs = t0, isNormalIntensity = true))
        assertTrue(WidgetStateHelper.shouldAutoRefreshWeather(t0 + 30 * min, lastSuccessMs = t0, lastAttemptMs = t0, isNormalIntensity = true))

        assertFalse(WidgetStateHelper.shouldAutoRefreshWeather(t0 + 45 * min, lastSuccessMs = t0, lastAttemptMs = t0, isNormalIntensity = false))
        assertTrue(WidgetStateHelper.shouldAutoRefreshWeather(t0 + 60 * min, lastSuccessMs = t0, lastAttemptMs = t0, isNormalIntensity = false))
    }

    @Test
    fun bitmapInSampleSize_downsamplesExtremeAspectRatiosSafely() {
        val sample = WallpaperBitmapHelper.calculateInSampleSize(
            rawW = 40_000,
            rawH = 200,
            reqW = 512,
            reqH = 288
        )
        assertTrue("Extreme width must be downsampled, got $sample", sample >= 32)
        assertTrue(40_000 / sample <= 1024)
    }
}
