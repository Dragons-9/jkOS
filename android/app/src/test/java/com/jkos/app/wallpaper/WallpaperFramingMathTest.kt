package com.jkos.app.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperFramingMathTest {

    @Test
    fun defaults_areExactCenteredNoZoomNoParallax() {
        assertEquals(1.00f, WallpaperFramingMath.DEFAULT_ZOOM, 0.0001f)
        assertEquals(0.50f, WallpaperFramingMath.DEFAULT_PAN_X, 0.0001f)
        assertFalse(WallpaperFramingMath.DEFAULT_PARALLAX_ENABLED)
    }

    @Test
    fun renderTargetWidth_hasZeroOverscanWhenParallaxDisabled() {
        assertEquals(1280, WallpaperFramingMath.renderTargetWidth(1280, parallaxEnabled = false))
        assertEquals(1382, WallpaperFramingMath.renderTargetWidth(1280, parallaxEnabled = true))
    }

    @Test
    fun computeCropTransform_centersDoomsdayPosterCleanlyOnXiaomi17TPro() {
        // Xiaomi 17T Pro 1280x2772 viewport with 1086x1610 MCU Avengers: Doomsday poster
        val centered = WallpaperFramingMath.computeCropTransform(
            sourceWidth = 1086,
            sourceHeight = 1610,
            targetWidth = 1280,
            targetHeight = 2772,
            zoom = 1.00f,
            panX = 0.50f
        )

        val expectedScale = 2772f / 1610f
        assertEquals(expectedScale, centered.scale, 0.0001f)
        assertEquals(2772f, centered.scaledHeight, 0.5f)
        assertEquals(0f, centered.translateY, 0.5f)

        val expectedOverflowX = centered.scaledWidth - 1280f
        assertTrue(expectedOverflowX > 0f)
        assertEquals(-expectedOverflowX * 0.5f, centered.translateX, 0.5f)

        // Pan left (0%) aligns left edge to 0; pan right (100%) aligns right edge to viewport width
        val leftAligned = WallpaperFramingMath.computeCropTransform(1086, 1610, 1280, 2772, 1.00f, 0.0f)
        assertEquals(0f, leftAligned.translateX, 0.01f)

        val rightAligned = WallpaperFramingMath.computeCropTransform(1086, 1610, 1280, 2772, 1.00f, 1.0f)
        assertEquals(-expectedOverflowX, rightAligned.translateX, 0.5f)
    }

    @Test
    fun computeCropTransform_exactMatchingAspectHasZeroShiftAtDefaultZoom() {
        val exact = WallpaperFramingMath.computeCropTransform(
            sourceWidth = 1280,
            sourceHeight = 2772,
            targetWidth = 1280,
            targetHeight = 2772,
            zoom = 1.00f,
            panX = 0.50f
        )
        assertEquals(1.0f, exact.scale, 0.0001f)
        assertEquals(0f, exact.translateX, 0.001f)
        assertEquals(0f, exact.translateY, 0.001f)

        // Zooming to 1.25x enlarges uniformly and enables horizontal panning
        val zoomed = WallpaperFramingMath.computeCropTransform(
            sourceWidth = 1280,
            sourceHeight = 2772,
            targetWidth = 1280,
            targetHeight = 2772,
            zoom = 1.25f,
            panX = 0.50f
        )
        assertEquals(1.25f, zoomed.scale, 0.0001f)
        assertEquals(1600f, zoomed.scaledWidth, 0.5f)
        assertEquals(-160f, zoomed.translateX, 0.5f)
    }

    @Test
    fun clamping_protectsAgainstOutOfRangeAndNaN() {
        assertEquals(1.00f, WallpaperFramingMath.clampZoom(0.4f), 0.0001f)
        assertEquals(1.35f, WallpaperFramingMath.clampZoom(2.5f), 0.0001f)
        assertEquals(1.00f, WallpaperFramingMath.clampZoom(Float.NaN), 0.0001f)

        assertEquals(0.00f, WallpaperFramingMath.clampPanX(-1f), 0.0001f)
        assertEquals(1.00f, WallpaperFramingMath.clampPanX(2f), 0.0001f)
        assertEquals(0.50f, WallpaperFramingMath.clampPanX(Float.NaN), 0.0001f)
    }

    @Test
    fun parallaxDrawLeft_isZeroWhenDisabledAndSmoothWhenEnabled() {
        // Page 1 reports xOffset=0f; disabled parallax must keep drawLeft=0f with no shift
        assertEquals(0f, WallpaperFramingMath.parallaxDrawLeft(1382, 1280, false, 0.0f), 0.001f)
        assertEquals(0f, WallpaperFramingMath.parallaxDrawLeft(1382, 1280, false, 1.0f), 0.001f)

        // Enabled parallax smoothly shifts across the 102px overscan buffer
        assertEquals(0f, WallpaperFramingMath.parallaxDrawLeft(1382, 1280, true, 0.0f), 0.001f)
        assertEquals(-51f, WallpaperFramingMath.parallaxDrawLeft(1382, 1280, true, 0.5f), 0.001f)
        assertEquals(-102f, WallpaperFramingMath.parallaxDrawLeft(1382, 1280, true, 1.0f), 0.001f)
    }

    @Test
    fun batteryCadence_andDeltaClamping_followEcoNormalBatterySaverSpec() {
        assertEquals(40L, WallpaperFramingMath.computeFrameDelayMs(normalIntensity = true, powerSaveMode = false))
        assertEquals(66L, WallpaperFramingMath.computeFrameDelayMs(normalIntensity = false, powerSaveMode = false))
        assertEquals(100L, WallpaperFramingMath.computeFrameDelayMs(normalIntensity = true, powerSaveMode = true))
        assertEquals(100L, WallpaperFramingMath.computeFrameDelayMs(normalIntensity = false, powerSaveMode = true))

        assertEquals(0.01f, WallpaperFramingMath.clampDeltaSeconds(0L), 0.0001f)
        assertEquals(0.04f, WallpaperFramingMath.clampDeltaSeconds(40L), 0.0001f)
        assertEquals(0.15f, WallpaperFramingMath.clampDeltaSeconds(5000L), 0.0001f)

        assertEquals(50, WallpaperFramingMath.panFloatToPercent(0.50f))
        assertEquals(0.50f, WallpaperFramingMath.panPercentToFloat(50), 0.0001f)
        assertEquals(135, WallpaperFramingMath.zoomFloatToPercent(1.35f))
        assertEquals(1.20f, WallpaperFramingMath.zoomPercentToFloat(120), 0.0001f)
    }

    @Test
    fun mapImagePointToScreen_shiftsAnchorsIdenticallyToBitmapPixelsAcrossZoomPanAndParallax() {
        val srcW = CapeMeshMath.SOURCE_WIDTH // 1080
        val srcH = CapeMeshMath.SOURCE_HEIGHT // 1920
        val viewportW = 1280
        val viewportH = 2772

        val anchors = listOf(
            CapeMeshMath.IRON_MAN_LEFT_EYE_U to CapeMeshMath.IRON_MAN_LEFT_EYE_V,
            CapeMeshMath.IRON_MAN_RIGHT_EYE_U to CapeMeshMath.IRON_MAN_RIGHT_EYE_V,
            CapeMeshMath.DOOM_VISOR_GLINT_RIGHT_U to CapeMeshMath.DOOM_VISOR_GLINT_RIGHT_V,
            CapeMeshMath.DOOM_SHOULDER_BACKLIGHT_U to CapeMeshMath.DOOM_SHOULDER_BACKLIGHT_V
        )

        val zooms = floatArrayOf(1.00f, 1.18f, 1.35f)
        val pans = floatArrayOf(0.00f, 0.50f, 1.00f)
        val parallaxOffsets = floatArrayOf(0.00f, 0.50f, 1.00f)

        for (parallaxOn in booleanArrayOf(false, true)) {
            val bitmapW = WallpaperFramingMath.renderTargetWidth(viewportW, parallaxOn)
            for (zoom in zooms) {
                for (panX in pans) {
                    val transform = WallpaperFramingMath.computeCropTransform(
                        sourceWidth = srcW,
                        sourceHeight = srcH,
                        targetWidth = bitmapW,
                        targetHeight = viewportH,
                        zoom = zoom,
                        panX = panX
                    )
                    for (pOffset in parallaxOffsets) {
                        val drawLeft = WallpaperFramingMath.parallaxDrawLeft(
                            bitmapWidth = bitmapW,
                            viewportWidth = viewportW,
                            parallaxEnabled = parallaxOn,
                            parallaxOffset = pOffset
                        )
                        for ((u, v) in anchors) {
                            // Exact bitmap pixel transformation: (px * scale + translate) + drawLeft
                            val expectedBitmapPixelX = (u * srcW) * transform.scale + transform.translateX + drawLeft
                            val expectedBitmapPixelY = (v * srcH) * transform.scale + transform.translateY

                            val mapped = WallpaperFramingMath.mapImagePointToScreen(u, v, transform, drawLeft)
                            assertEquals(expectedBitmapPixelX, mapped.x, 0.01f)
                            assertEquals(expectedBitmapPixelY, mapped.y, 0.01f)
                        }
                    }
                }
            }
        }

        // Verify panX shift from 0.0 -> 1.0 moves every anchor by the exact same horizontal delta
        val tLeft = WallpaperFramingMath.computeCropTransform(srcW, srcH, viewportW, viewportH, zoom = 1.25f, panX = 0.0f)
        val tRight = WallpaperFramingMath.computeCropTransform(srcW, srcH, viewportW, viewportH, zoom = 1.25f, panX = 1.0f)
        val expectedPanDelta = tRight.translateX - tLeft.translateX
        assertTrue("Zoomed pan delta should shift horizontally", expectedPanDelta < -100f)
        for ((u, v) in anchors) {
            val pLeft = WallpaperFramingMath.mapImagePointToScreen(u, v, tLeft)
            val pRight = WallpaperFramingMath.mapImagePointToScreen(u, v, tRight)
            assertEquals(expectedPanDelta, pRight.x - pLeft.x, 0.01f)
            assertEquals(0f, pRight.y - pLeft.y, 0.01f)
        }
    }

    @Test
    fun computeDepthClockPageAlpha_showsOnSelectedHomePageAndFadesCleanlyToZeroOnAdjacentPages() {
        // Default center (Page 2 of 3-page Xiaomi setup: pages at 0.0, 0.5, 1.0)
        assertEquals(1.0f, WallpaperFramingMath.computeDepthClockPageAlpha(0.50f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_CENTER), 0.0001f)
        assertEquals(1.0f, WallpaperFramingMath.computeDepthClockPageAlpha(0.55f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_CENTER), 0.0001f)
        assertEquals(1.0f, WallpaperFramingMath.computeDepthClockPageAlpha(0.44f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_CENTER), 0.0001f)

        // Mid-swipe smoothstep fade
        val midFadeLeft = WallpaperFramingMath.computeDepthClockPageAlpha(0.35f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_CENTER)
        val midFadeRight = WallpaperFramingMath.computeDepthClockPageAlpha(0.65f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_CENTER)
        assertEquals(0.5f, midFadeLeft, 0.02f)
        assertEquals(0.5f, midFadeRight, 0.02f)
        assertTrue(WallpaperFramingMath.computeDepthClockPageAlpha(0.40f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_CENTER) > midFadeLeft)
        assertTrue(WallpaperFramingMath.computeDepthClockPageAlpha(0.30f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_CENTER) < midFadeLeft)

        // Strictly 0f on adjacent pages (Page 1 = 0.0f, Page 3 = 1.0f)
        assertEquals(0.0f, WallpaperFramingMath.computeDepthClockPageAlpha(0.0f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_CENTER), 0.0001f)
        assertEquals(0.0f, WallpaperFramingMath.computeDepthClockPageAlpha(1.0f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_CENTER), 0.0001f)
        assertEquals(0.0f, WallpaperFramingMath.computeDepthClockPageAlpha(0.26f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_CENTER), 0.0001f)

        // Left (Page 1 = 0.0f)
        assertEquals(1.0f, WallpaperFramingMath.computeDepthClockPageAlpha(0.0f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_LEFT), 0.0001f)
        assertEquals(1.0f, WallpaperFramingMath.computeDepthClockPageAlpha(0.06f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_LEFT), 0.0001f)
        assertEquals(0.0f, WallpaperFramingMath.computeDepthClockPageAlpha(0.50f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_LEFT), 0.0001f)
        assertEquals(0.0f, WallpaperFramingMath.computeDepthClockPageAlpha(1.0f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_LEFT), 0.0001f)

        // Right (Page 3 = 1.0f)
        assertEquals(1.0f, WallpaperFramingMath.computeDepthClockPageAlpha(1.0f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_RIGHT), 0.0001f)
        assertEquals(1.0f, WallpaperFramingMath.computeDepthClockPageAlpha(0.94f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_RIGHT), 0.0001f)
        assertEquals(0.0f, WallpaperFramingMath.computeDepthClockPageAlpha(0.50f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_RIGHT), 0.0001f)
        assertEquals(0.0f, WallpaperFramingMath.computeDepthClockPageAlpha(0.0f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_RIGHT), 0.0001f)

        // All pages: always 1f
        assertEquals(1.0f, WallpaperFramingMath.computeDepthClockPageAlpha(0.0f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_ALL), 0.0001f)
        assertEquals(1.0f, WallpaperFramingMath.computeDepthClockPageAlpha(0.5f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_ALL), 0.0001f)
        assertEquals(1.0f, WallpaperFramingMath.computeDepthClockPageAlpha(1.0f, WallpaperFramingMath.DEPTH_CLOCK_PAGE_ALL), 0.0001f)

        // NaN and unknown mode fall back safely to center (0.5f -> 1.0f)
        assertEquals(1.0f, WallpaperFramingMath.computeDepthClockPageAlpha(Float.NaN, "unknown_mode"), 0.0001f)
    }
}
