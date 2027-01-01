package com.edisound.player.ui;

import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

/**
 * Lightweight, zero-jank API 18 micro-animations using only ViewPropertyAnimator
 * (alpha, translationX, translationY, scaleX, scaleY).
 * Always cancels any in-flight animation on the target view before starting a new one.
 */
public final class UiMicroAnim {

    public static final long DUR_SKIN_ENTER_MS = 180L;
    public static final long DUR_TAB_SLIDE_MS = 160L;
    public static final long DUR_MODAL_OPEN_MS = 180L;
    public static final long DUR_MODAL_CLOSE_MS = 120L;
    public static final long DUR_TAP_BOUNCE_MS = 110L;
    public static final long DUR_TOGGLE_PULSE_MS = 140L;
    public static final long DUR_CONTENT_SWAP_MS = 150L;

    private static final DecelerateInterpolator DECEL = new DecelerateInterpolator();
    private static final AccelerateDecelerateInterpolator ACCEL_DECEL = new AccelerateDecelerateInterpolator();

    private UiMicroAnim() {}

    public static void cancel(View v) {
        if (v == null) return;
        v.animate().cancel();
    }

    public static void cancelAll(View... views) {
        if (views == null) return;
        for (int i = 0; i < views.length; i++) {
            View v = views[i];
            if (v != null) {
                v.animate().cancel();
            }
        }
    }

    /** Reset transform/alpha cleanly after canceling (e.g. on pause/skin teardown). */
    public static void resetAndCancel(View v) {
        if (v == null) return;
        v.animate().cancel();
        v.setAlpha(1f);
        v.setTranslationX(0f);
        v.setTranslationY(0f);
        v.setScaleX(1f);
        v.setScaleY(1f);
    }

    /** Skin switch entrance: alpha 0 -> 1, translationY +16px -> 0 (180ms). */
    public static void skinEnter(View v) {
        if (v == null) return;
        v.animate().cancel();
        v.setAlpha(0f);
        v.setTranslationY(16f);
        v.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(DUR_SKIN_ENTER_MS)
                .setInterpolator(DECEL)
                .start();
    }

    /** Tab / sub-view slide: translationX +/-24px -> 0, alpha 0 -> 1 (160ms). */
    public static void tabSlide(View v, int direction) {
        if (v == null) return;
        v.animate().cancel();
        float startX = (direction >= 0) ? 24f : -24f;
        v.setAlpha(0f);
        v.setTranslationX(startX);
        v.animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(DUR_TAB_SLIDE_MS)
                .setInterpolator(DECEL)
                .start();
    }

    /** Modal / Now Playing / Queue / Lyrics / EQ open: translationY +40px -> 0, alpha 0 -> 1 (180ms). */
    public static void modalOpen(View v) {
        if (v == null) return;
        v.animate().cancel();
        v.setAlpha(0f);
        v.setTranslationY(40f);
        v.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(DUR_MODAL_OPEN_MS)
                .setInterpolator(DECEL)
                .start();
    }

    /** Modal close: fade out (120ms) and invoke onEnd. */
    public static void modalClose(final View v, final Runnable onEnd) {
        if (v == null) {
            if (onEnd != null) onEnd.run();
            return;
        }
        v.animate().cancel();
        v.animate()
                .alpha(0f)
                .translationY(24f)
                .setDuration(DUR_MODAL_CLOSE_MS)
                .setInterpolator(DECEL)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        v.setAlpha(1f);
                        v.setTranslationY(0f);
                        if (onEnd != null) onEnd.run();
                    }
                })
                .start();
    }

    /** Tactile button press micro-bounce: scale 0.92 -> 1.0 (110ms). */
    public static void tapBounce(View v) {
        if (v == null) return;
        v.animate().cancel();
        v.setScaleX(0.92f);
        v.setScaleY(0.92f);
        v.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(DUR_TAP_BOUNCE_MS)
                .setInterpolator(ACCEL_DECEL)
                .start();
    }

    /** Toggle state pulse (Shuffle / Repeat): alpha 0.45 -> 1.0, scale 0.90 -> 1.0 (140ms). */
    public static void togglePulse(View v) {
        if (v == null) return;
        v.animate().cancel();
        v.setAlpha(0.45f);
        v.setScaleX(0.90f);
        v.setScaleY(0.90f);
        v.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(DUR_TOGGLE_PULSE_MS)
                .setInterpolator(ACCEL_DECEL)
                .start();
    }

    /** Quick metadata / cover art cross-fade on track change: alpha 0.3 -> 1.0 (150ms). */
    public static void contentSwap(View v) {
        if (v == null) return;
        v.animate().cancel();
        v.setAlpha(0.3f);
        v.animate()
                .alpha(1f)
                .setDuration(DUR_CONTENT_SWAP_MS)
                .setInterpolator(DECEL)
                .start();
    }
}
