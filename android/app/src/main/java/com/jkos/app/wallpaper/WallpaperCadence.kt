package com.jkos.app.wallpaper

import kotlin.math.abs

/**
 * Pure-Kotlin timing & redraw-throttling policy for [DoomLiveWallpaperService].
 * Reduces CPU/GPU wakeups across Normal (~25 FPS), Éco (~15 FPS), and Android Power Save (~10 FPS)
 * while keeping identical perceived motion speed via clamped real-time delta (`dt`).
 */
object WallpaperCadence {

    const val NORMAL_FRAME_DELAY_MS = 40L       // ~25 FPS (vs 28ms previously, ~30% fewer wakeups)
    const val ECO_FRAME_DELAY_MS = 66L          // ~15 FPS (vs 50ms previously, ~25% fewer wakeups)
    const val POWER_SAVE_FRAME_DELAY_MS = 100L  // ~10 FPS when Android Battery Saver is active

    const val MIN_DT_SECONDS = 0.01f
    const val MAX_DT_SECONDS = 0.15f

    const val NORMAL_REF_FRAME_SEC = 0.028f
    const val ECO_REF_FRAME_SEC = 0.050f

    const val PARALLAX_EPSILON = 0.002f
    const val OFFSET_REDRAW_SKIP_WINDOW_MS = 20L

    fun frameDelayMs(normalIntensity: Boolean, powerSaveMode: Boolean): Long = when {
        powerSaveMode -> POWER_SAVE_FRAME_DELAY_MS
        normalIntensity -> NORMAL_FRAME_DELAY_MS
        else -> ECO_FRAME_DELAY_MS
    }

    /**
     * Converts elapsed milliseconds into seconds clamped to [[MIN_DT_SECONDS], [MAX_DT_SECONDS]]
     * so resuming from screen-off never causes animation jumps.
     */
    fun clampDeltaSeconds(elapsedMs: Long, fallbackDelayMs: Long): Float {
        val rawSec = if (elapsedMs <= 0L) {
            fallbackDelayMs / 1000f
        } else {
            elapsedMs / 1000f
        }
        return rawSec.coerceIn(MIN_DT_SECONDS, MAX_DT_SECONDS)
    }

    /**
     * Scales per-frame step constants by real elapsed time so motion speed stays identical
     * across 25 FPS, 15 FPS, and 10 FPS Power Save cadences.
     */
    fun motionScaleFor(dtSeconds: Float, normalIntensity: Boolean): Float {
        val clamped = dtSeconds.coerceIn(MIN_DT_SECONDS, MAX_DT_SECONDS)
        val refSec = if (normalIntensity) NORMAL_REF_FRAME_SEC else ECO_REF_FRAME_SEC
        return clamped / refSec
    }

    /** Ignores micro-jitter in launcher scroll offsets smaller than [PARALLAX_EPSILON]. */
    fun isParallaxChangeSignificant(oldOffset: Float, newOffset: Float): Boolean {
        val a = oldOffset.coerceIn(0f, 1f)
        val b = newOffset.coerceIn(0f, 1f)
        return abs(b - a) >= PARALLAX_EPSILON
    }

    /**
     * Avoids a redundant synchronous double-draw during `onOffsetsChanged` when the next
     * scheduled animation frame is already due within [OFFSET_REDRAW_SKIP_WINDOW_MS].
     */
    fun shouldSkipImmediateOffsetRedraw(
        nowMs: Long,
        nextScheduledFrameMs: Long,
        animEnabled: Boolean,
        visible: Boolean
    ): Boolean {
        if (!animEnabled || !visible || nextScheduledFrameMs <= 0L) return false
        val remaining = nextScheduledFrameMs - nowMs
        return remaining in 0L..OFFSET_REDRAW_SKIP_WINDOW_MS
    }
}
