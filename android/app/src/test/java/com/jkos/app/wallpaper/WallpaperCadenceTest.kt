package com.jkos.app.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperCadenceTest {

    @Test
    fun frameDelayMs_returnsBatteryOptimizedCadencesForNormalEcoAndPowerSave() {
        assertEquals(40L, WallpaperCadence.frameDelayMs(normalIntensity = true, powerSaveMode = false))
        assertEquals(66L, WallpaperCadence.frameDelayMs(normalIntensity = false, powerSaveMode = false))
        assertEquals(100L, WallpaperCadence.frameDelayMs(normalIntensity = true, powerSaveMode = true))
        assertEquals(100L, WallpaperCadence.frameDelayMs(normalIntensity = false, powerSaveMode = true))
    }

    @Test
    fun clampDeltaSeconds_clampsExtremesAndHandlesFirstFrame() {
        assertEquals(0.040f, WallpaperCadence.clampDeltaSeconds(elapsedMs = 0L, fallbackDelayMs = 40L), 0.0001f)
        assertEquals(0.066f, WallpaperCadence.clampDeltaSeconds(elapsedMs = -10L, fallbackDelayMs = 66L), 0.0001f)
        assertEquals(0.01f, WallpaperCadence.clampDeltaSeconds(elapsedMs = 2L, fallbackDelayMs = 40L), 0.0001f)
        assertEquals(0.15f, WallpaperCadence.clampDeltaSeconds(elapsedMs = 5000L, fallbackDelayMs = 40L), 0.0001f)
        assertEquals(0.040f, WallpaperCadence.clampDeltaSeconds(elapsedMs = 40L, fallbackDelayMs = 40L), 0.0001f)
    }

    @Test
    fun motionScaleFor_preservesIdenticalVisualSpeedAcrossCadences() {
        val normalScale = WallpaperCadence.motionScaleFor(0.040f, normalIntensity = true)
        assertEquals(0.040f / 0.028f, normalScale, 0.001f)

        val ecoScale = WallpaperCadence.motionScaleFor(0.066f, normalIntensity = false)
        assertEquals(0.066f / 0.050f, ecoScale, 0.001f)
    }

    @Test
    fun parallaxEpsilon_filtersMicroJitterAndAcceptsRealScroll() {
        assertFalse(WallpaperCadence.isParallaxChangeSignificant(0.500f, 0.501f))
        assertFalse(WallpaperCadence.isParallaxChangeSignificant(0.500f, 0.5019f))
        assertTrue(WallpaperCadence.isParallaxChangeSignificant(0.500f, 0.5021f))
        assertTrue(WallpaperCadence.isParallaxChangeSignificant(0.25f, 0.50f))
    }

    @Test
    fun shouldSkipImmediateOffsetRedraw_skipsOnlyWhenNextFrameImminent() {
        assertTrue(
            WallpaperCadence.shouldSkipImmediateOffsetRedraw(
                nowMs = 1000L,
                nextScheduledFrameMs = 1015L,
                animEnabled = true,
                visible = true
            )
        )
        assertFalse(
            WallpaperCadence.shouldSkipImmediateOffsetRedraw(
                nowMs = 1000L,
                nextScheduledFrameMs = 1035L,
                animEnabled = true,
                visible = true
            )
        )
        assertFalse(
            WallpaperCadence.shouldSkipImmediateOffsetRedraw(
                nowMs = 1000L,
                nextScheduledFrameMs = 1010L,
                animEnabled = false,
                visible = true
            )
        )
    }
}
