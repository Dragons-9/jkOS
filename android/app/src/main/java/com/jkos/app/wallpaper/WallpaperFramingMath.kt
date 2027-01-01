package com.jkos.app.wallpaper

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure, JVM-testable framing, zoom, pan, parallax, and battery-aware cadence math
 * shared between [DoomLiveWallpaperService], static wallpaper application, and the
 * real-time Hero preview in [com.jkos.app.MainActivity].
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

    const val FRAME_DELAY_NORMAL_MS = 40L
    const val FRAME_DELAY_ECO_MS = 66L
    const val FRAME_DELAY_BATTERY_SAVER_MS = 100L

    const val DEPTH_CLOCK_PAGE_LEFT = "left"
    const val DEPTH_CLOCK_PAGE_CENTER = "center"
    const val DEPTH_CLOCK_PAGE_RIGHT = "right"
    const val DEPTH_CLOCK_PAGE_ALL = "all"
    const val DEFAULT_DEPTH_CLOCK_PAGE = DEPTH_CLOCK_PAGE_CENTER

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
        transform: CropTransform
    ): Float = transform.translateY + v * transform.scaledHeight

    fun mapImagePointToScreen(
        u: Float,
        v: Float,
        transform: CropTransform,
        parallaxDrawLeft: Float = 0f
    ): ScreenPoint = ScreenPoint(
        x = mapImageXToScreen(u, transform, parallaxDrawLeft),
        y = mapImageYToScreen(v, transform)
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

    fun normalizeDepthClockPage(pageMode: String?): String = when (pageMode) {
        DEPTH_CLOCK_PAGE_LEFT -> DEPTH_CLOCK_PAGE_LEFT
        DEPTH_CLOCK_PAGE_CENTER -> DEPTH_CLOCK_PAGE_CENTER
        DEPTH_CLOCK_PAGE_RIGHT -> DEPTH_CLOCK_PAGE_RIGHT
        DEPTH_CLOCK_PAGE_ALL -> DEPTH_CLOCK_PAGE_ALL
        else -> DEFAULT_DEPTH_CLOCK_PAGE
    }

    /**
     * Computes smooth swipe-fade opacity (`0f..1f`) for the Lock-Screen Depth Clock based on the
     * launcher's normalized horizontal scroll offset [xOffset] (`0f..1f`) and selected [pageMode]:
     * - `all`: always `1f`
     * - `left` (`0.0f`), `center` (`0.5f`, default), `right` (`1.0f`):
     *   - `1f` when `|xOffset - target| <= 0.06f`
     *   - smoothstep fade from `1f` → `0f` across `0.06f..0.24f`
     *   - `0f` when `|xOffset - target| >= 0.24f` (completely invisible on adjacent pages)
     */
    fun computeDepthClockPageAlpha(xOffset: Float, pageMode: String): Float {
        val normalized = normalizeDepthClockPage(pageMode)
        if (normalized == DEPTH_CLOCK_PAGE_ALL) return 1f

        val target = when (normalized) {
            DEPTH_CLOCK_PAGE_LEFT -> 0.0f
            DEPTH_CLOCK_PAGE_RIGHT -> 1.0f
            else -> 0.5f
        }
        val safeOffset = if (xOffset.isNaN()) 0.5f else xOffset.coerceIn(0f, 1f)
        val dist = kotlin.math.abs(safeOffset - target)
        if (dist <= DEPTH_CLOCK_FADE_FULL_RADIUS) return 1f
        if (dist >= DEPTH_CLOCK_FADE_ZERO_RADIUS) return 0f

        val t = ((dist - DEPTH_CLOCK_FADE_FULL_RADIUS) /
            (DEPTH_CLOCK_FADE_ZERO_RADIUS - DEPTH_CLOCK_FADE_FULL_RADIUS)).coerceIn(0f, 1f)
        return 1f - (t * t * (3f - 2f * t))
    }
}
