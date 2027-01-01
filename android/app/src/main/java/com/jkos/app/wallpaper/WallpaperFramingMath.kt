package com.jkos.app.wallpaper

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure, JVM-testable framing, zoom, pan, scroll/tilt parallax, dynamic launcher page-count
 * detection, and battery-aware cadence math shared between [DoomLiveWallpaperService], static
 * wallpaper application, and the real-time Hero preview in [com.jkos.app.MainActivity].
 */
object WallpaperFramingMath {

    const val MIN_ZOOM = 1.00f
    const val MAX_ZOOM = 1.35f
    const val DEFAULT_ZOOM = 1.00f

    const val MIN_PAN_X = 0.00f
    const val MAX_PAN_X = 1.00f
    const val DEFAULT_PAN_X = 0.50f

    const val DEFAULT_PARALLAX_ENABLED = false
    const val PARALLAX_OVERSCAN_FACTOR = 1.08f
    const val PARALLAX_VERTICAL_OVERSCAN_FACTOR = 1.06f

    const val FRAME_DELAY_NORMAL_MS = 40L
    const val FRAME_DELAY_ECO_MS = 66L
    const val FRAME_DELAY_BATTERY_SAVER_MS = 100L

    const val DEPTH_CLOCK_PAGE_LEFT = "left"
    const val DEPTH_CLOCK_PAGE_CENTER = "center"
    const val DEPTH_CLOCK_PAGE_RIGHT = "right"
    const val DEPTH_CLOCK_PAGE_ALL = "all"
    const val DEFAULT_DEPTH_CLOCK_PAGE = DEPTH_CLOCK_PAGE_CENTER

    /** `-1` means show Depth Clock on all pages (`Toutes`); `0..N-1` selects a specific page (`Page 1..N`). */
    const val DEPTH_CLOCK_PAGE_ALL_INDEX = -1
    const val MAX_DETECTED_PAGES = 9

    const val DEPTH_CLOCK_FADE_FULL_RADIUS = 0.06f
    const val DEPTH_CLOCK_FADE_ZERO_RADIUS = 0.24f

    data class CropTransform(
        val scale: Float,
        val translateX: Float,
        val translateY: Float,
        val scaledWidth: Float,
        val scaledHeight: Float
    )

    data class ScreenPoint(
        val x: Float,
        val y: Float
    )

    fun clampZoom(zoom: Float): Float {
        if (zoom.isNaN()) return DEFAULT_ZOOM
        return zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
    }

    fun clampPanX(panX: Float): Float {
        if (panX.isNaN()) return DEFAULT_PAN_X
        return panX.coerceIn(MIN_PAN_X, MAX_PAN_X)
    }

    fun renderTargetWidth(viewportWidth: Int, parallaxEnabled: Boolean): Int {
        val safeWidth = viewportWidth.coerceAtLeast(1)
        if (!parallaxEnabled) return safeWidth
        return (safeWidth * PARALLAX_OVERSCAN_FACTOR).roundToInt().coerceAtLeast(safeWidth)
    }

    fun renderTargetHeight(viewportHeight: Int, parallaxEnabled: Boolean): Int {
        val safeHeight = viewportHeight.coerceAtLeast(1)
        if (!parallaxEnabled) return safeHeight
        return (safeHeight * PARALLAX_VERTICAL_OVERSCAN_FACTOR).roundToInt().coerceAtLeast(safeHeight)
    }

    fun computeCropTransform(
        sourceWidth: Int,
        sourceHeight: Int,
        targetWidth: Int,
        targetHeight: Int,
        zoom: Float = DEFAULT_ZOOM,
        panX: Float = DEFAULT_PAN_X
    ): CropTransform {
        val safeSrcW = sourceWidth.coerceAtLeast(1).toFloat()
        val safeSrcH = sourceHeight.coerceAtLeast(1).toFloat()
        val safeTargetW = targetWidth.coerceAtLeast(1).toFloat()
        val safeTargetH = targetHeight.coerceAtLeast(1).toFloat()

        val clampedZoom = clampZoom(zoom)
        val clampedPanX = clampPanX(panX)

        val baseScale = max(safeTargetW / safeSrcW, safeTargetH / safeSrcH)
        val effectiveScale = baseScale * clampedZoom
        val scaledW = safeSrcW * effectiveScale
        val scaledH = safeSrcH * effectiveScale

        val translateX = (safeTargetW - scaledW) * clampedPanX
        val translateY = (safeTargetH - scaledH) * 0.5f

        return CropTransform(
            scale = effectiveScale,
            translateX = translateX,
            translateY = translateY,
            scaledWidth = scaledW,
            scaledHeight = scaledH
        )
    }

    fun mapImageXToScreen(
        u: Float,
        transform: CropTransform,
        parallaxDrawLeft: Float = 0f
    ): Float = transform.translateX + u * transform.scaledWidth + parallaxDrawLeft

    fun mapImageYToScreen(
        v: Float,
        transform: CropTransform,
        parallaxDrawTop: Float = 0f
    ): Float = transform.translateY + v * transform.scaledHeight + parallaxDrawTop

    fun mapImagePointToScreen(
        u: Float,
        v: Float,
        transform: CropTransform,
        parallaxDrawLeft: Float = 0f,
        parallaxDrawTop: Float = 0f
    ): ScreenPoint = ScreenPoint(
        x = mapImageXToScreen(u, transform, parallaxDrawLeft),
        y = mapImageYToScreen(v, transform, parallaxDrawTop)
    )

    fun mapImageWidthToScreen(du: Float, transform: CropTransform): Float =
        du * transform.scaledWidth

    fun mapImageHeightToScreen(dv: Float, transform: CropTransform): Float =
        dv * transform.scaledHeight

    fun parallaxDrawLeft(
        bitmapWidth: Int,
        viewportWidth: Int,
        parallaxEnabled: Boolean,
        parallaxOffset: Float
    ): Float {
        if (!parallaxEnabled) return 0f
        val maxShift = (bitmapWidth - viewportWidth).coerceAtLeast(0)
        if (maxShift == 0) return 0f
        val clampedOffset = if (parallaxOffset.isNaN()) 0.5f else parallaxOffset.coerceIn(0f, 1f)
        return -(maxShift * clampedOffset)
    }

    fun parallaxDrawTop(
        bitmapHeight: Int,
        viewportHeight: Int,
        parallaxEnabled: Boolean,
        verticalOffset: Float
    ): Float {
        if (!parallaxEnabled) return 0f
        val maxShift = (bitmapHeight - viewportHeight).coerceAtLeast(0)
        if (maxShift == 0) return 0f
        val clampedOffset = if (verticalOffset.isNaN()) 0.5f else verticalOffset.coerceIn(0f, 1f)
        return -(maxShift * clampedOffset)
    }

    /**
     * Combines page-scroll offset (`0f..1f`) and phone tilt (`-1f..1f`) into a normalized `0f..1f`
     * horizontal parallax offset so parallax visibly glides even when HyperOS disables scroll offsets.
     */
    fun combineScrollAndTiltOffset(
        scrollOffset: Float,
        hasLiveScroll: Boolean,
        tiltNormalized: Float
    ): Float {
        val tilt = if (tiltNormalized.isNaN()) 0f else tiltNormalized.coerceIn(-1f, 1f)
        if (hasLiveScroll) {
            val base = if (scrollOffset.isNaN()) 0.5f else scrollOffset.coerceIn(0f, 1f)
            return (base + tilt * 0.28f).coerceIn(0f, 1f)
        }
        return (0.5f + tilt * 0.5f).coerceIn(0f, 1f)
    }

    fun computeFrameDelayMs(normalIntensity: Boolean, powerSaveMode: Boolean): Long = when {
        powerSaveMode -> FRAME_DELAY_BATTERY_SAVER_MS
        normalIntensity -> FRAME_DELAY_NORMAL_MS
        else -> FRAME_DELAY_ECO_MS
    }

    fun clampDeltaSeconds(elapsedMs: Long): Float =
        (elapsedMs.coerceAtLeast(10L) / 1000f).coerceIn(0.01f, 0.15f)

    fun panFloatToPercent(panX: Float): Int = (clampPanX(panX) * 100f).roundToInt()

    fun panPercentToFloat(percent: Int): Float = clampPanX(percent / 100f)

    fun zoomFloatToPercent(zoom: Float): Int = (clampZoom(zoom) * 100f).roundToInt()

    fun zoomPercentToFloat(percent: Int): Float = clampZoom(percent / 100f)

    /**
     * Detects the launcher's home-screen page count from `WallpaperService.Engine.onOffsetsChanged`'s
     * `xOffsetStep`:
     * - If `xOffsetStep in 0.05f..0.99f`, returns `((1f / xOffsetStep).roundToInt() + 1).coerceIn(2, 9)`.
     * - Otherwise returns `1` (launcher is not reporting multi-page scroll).
     */
    fun detectPageCountFromStep(xOffsetStep: Float): Int {
        if (xOffsetStep.isNaN() || xOffsetStep !in 0.05f..0.99f) return 1
        return ((1f / xOffsetStep).roundToInt() + 1).coerceIn(2, MAX_DETECTED_PAGES)
    }

    /**
     * Computes dynamic Depth Clock opacity (`0f..1f`) for any detected launcher page count (`2..9`)
     * with a smart HyperOS fallback:
     * - `selectedPageIndex < 0` (`Toutes`) → always `1f`.
     * - `!hasLiveScroll || pageCount <= 1` → always `1f` (NEVER hides the clock when HyperOS does
     *   not transmit page scroll offsets!).
     * - Otherwise computes `step = 1f / (pageCount - 1f)` and `target = clampedIdx * step`:
     *   - `1f` when `dist <= step * 0.14f`
     *   - smoothstep fade down to `0f` by `dist >= step * 0.48f` (0% invisible on adjacent pages).
     */
    fun computeDynamicDepthClockPageAlpha(
        xOffset: Float,
        selectedPageIndex: Int,
        pageCount: Int,
        hasLiveScroll: Boolean
    ): Float {
        if (selectedPageIndex < 0) return 1f
        if (!hasLiveScroll || pageCount <= 1) return 1f

        val clampedIdx = selectedPageIndex.coerceIn(0, pageCount - 1)
        val step = 1f / (pageCount - 1f)
        val target = clampedIdx * step
        val safeOffset = if (xOffset.isNaN()) target else xOffset.coerceIn(0f, 1f)
        val dist = abs(safeOffset - target)
        val fullRadius = step * 0.14f
        val zeroRadius = step * 0.48f
        if (dist <= fullRadius) return 1f
        if (dist >= zeroRadius) return 0f

        val t = ((dist - fullRadius) / (zeroRadius - fullRadius)).coerceIn(0f, 1f)
        return 1f - (t * t * (3f - 2f * t))
    }

    fun normalizeDepthClockPage(pageMode: String?): String = when (pageMode) {
        DEPTH_CLOCK_PAGE_LEFT -> DEPTH_CLOCK_PAGE_LEFT
        DEPTH_CLOCK_PAGE_CENTER -> DEPTH_CLOCK_PAGE_CENTER
        DEPTH_CLOCK_PAGE_RIGHT -> DEPTH_CLOCK_PAGE_RIGHT
        DEPTH_CLOCK_PAGE_ALL -> DEPTH_CLOCK_PAGE_ALL
        else -> DEFAULT_DEPTH_CLOCK_PAGE
    }

    fun computeDepthClockPageAlpha(xOffset: Float, pageMode: String): Float {
        val normalized = normalizeDepthClockPage(pageMode)
        if (normalized == DEPTH_CLOCK_PAGE_ALL) return 1f

        val target = when (normalized) {
            DEPTH_CLOCK_PAGE_LEFT -> 0.0f
            DEPTH_CLOCK_PAGE_RIGHT -> 1.0f
            else -> 0.5f
        }
        val safeOffset = if (xOffset.isNaN()) 0.5f else xOffset.coerceIn(0f, 1f)
        val dist = abs(safeOffset - target)
        if (dist <= DEPTH_CLOCK_FADE_FULL_RADIUS) return 1f
        if (dist >= DEPTH_CLOCK_FADE_ZERO_RADIUS) return 0f

        val t = ((dist - DEPTH_CLOCK_FADE_FULL_RADIUS) /
            (DEPTH_CLOCK_FADE_ZERO_RADIUS - DEPTH_CLOCK_FADE_FULL_RADIUS)).coerceIn(0f, 1f)
        return 1f - (t * t * (3f - 2f * t))
    }
}
