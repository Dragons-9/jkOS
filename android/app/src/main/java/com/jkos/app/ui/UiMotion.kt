package com.jkos.app.ui

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator

/**
 * Tactile motion helpers for the Doom OS v1.1.0 Liquid Glass interface.
 */
object UiMotion {

    /**
     * Attaches a springy scale press feedback (0.95f -> 1.0f with OvershootInterpolator)
     * without intercepting click listeners.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun attachSpringPress(view: View, pressedScale: Float = 0.95f) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate()
                        .scaleX(pressedScale)
                        .scaleY(pressedScale)
                        .setDuration(105L)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(230L)
                        .setInterpolator(OvershootInterpolator(1.8f))
                        .start()
                }
            }
            false
        }
    }

    /**
     * Smooth crossfade + gentle upward glide when entering or switching tabs.
     */
    fun animateTabEnter(view: View) {
        view.animate().cancel()
        view.alpha = 0f
        view.translationY = 24f
        view.visibility = View.VISIBLE
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(240L)
            .setInterpolator(DecelerateInterpolator(1.6f))
            .start()
    }

    /**
     * Subtle infinite pulsing emerald aura for primary Hero CTA.
     * Caller should cancel in onPause() and restart in onResume().
     */
    fun startEmeraldAuraPulse(auraView: View): AnimatorSet {
        val alphaAnim = ObjectAnimator.ofFloat(auraView, View.ALPHA, 0.32f, 0.88f).apply {
            duration = 2000L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }
        val scaleXAnim = ObjectAnimator.ofFloat(auraView, View.SCALE_X, 0.985f, 1.025f).apply {
            duration = 2000L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }
        val scaleYAnim = ObjectAnimator.ofFloat(auraView, View.SCALE_Y, 0.97f, 1.06f).apply {
            duration = 2000L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }
        return AnimatorSet().apply {
            playTogether(alphaAnim, scaleXAnim, scaleYAnim)
            start()
        }
    }
}
