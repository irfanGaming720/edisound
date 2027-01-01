package com.edisound.skin.zune3d.lyrics;

import com.edisound.skin.zune3d.model.LyricLine;

import java.util.Collections;
import java.util.List;

/**
 * Pure Java 7 Mathematical Engine for Zune 3D Lyrics Visualization & Synchronization.
 *
 * Implements:
 * 1. 750ms Sweep-to-Settle Sinusoidal Wave & Decay Envelope ("Fullin Dulu Baru Diem"):
 *    - Phase 1 & 2: Progressive word fill + wave sweep with exponential decay (Math.pow(1.0 - progress, 2.2))
 *    - Phase 3: At progress >= 1.0 (750ms), returns 0px displacement, 0° tilt, isSettled = true.
 * 2. Active Lyric Line Resolution via binary search / linear scan on List<LyricLine>.
 * 3. GPU Vertical Lyrics Track Centering Offset Calculation for 720x720 viewport.
 * 4. Progressive Karaoke Highlight & Scrubber Seek Ratio helpers.
 *
 * Compatible with pure Java 7 (Android API 18 / BlackBerry 10 / Dalvik runtime).
 */
public class LyricWaveEngine {

    /** Default sweep duration before settling to steady state (750ms) */
    public static final long SWEEP_DURATION_MS = 750L;

    /**
     * Calculates sinusoidal wave displacement, tilt, envelope decay, and arrival for a word.
     *
     * @param elapsedMs Time elapsed since the lyric line became active in milliseconds
     * @param wordIndex Zero-based index of the word or token in the active line
     * @return WaveStepResult containing progress, envelope, translateY, rotate, wordArrived, settled
     */
    public static WaveStepResult calculateLyricWaveStep(long elapsedMs, int wordIndex) {
        return calculateLyricWaveStep(elapsedMs, wordIndex, SWEEP_DURATION_MS);
    }

    /**
     * Calculates sinusoidal wave displacement, tilt, envelope decay, and arrival for a word.
     *
     * @param elapsedMs Time elapsed since the lyric line became active
     * @param wordIndex Zero-based index of the word in the active line
     * @param durationMs Total sweep duration in milliseconds (defaults to 750ms)
     * @return WaveStepResult containing progress, envelope, translateY, rotate, wordArrived, settled
     */
    public static WaveStepResult calculateLyricWaveStep(long elapsedMs, int wordIndex, long durationMs) {
        long safeDuration = Math.max(1L, durationMs);
        float progress = Math.min(1.0f, Math.max(0.0f, (float) elapsedMs / safeDuration));

        if (progress >= 1.0f) {
            return new WaveStepResult(
                    1.0f,
                    0.0f,
                    0.0f,
                    0.0f,
                    true,
                    true
            );
        }

        // Phase 1 & 2: Progressive fill + wave sweep with exponential decay
        float envelope = (float) Math.pow(1.0f - progress, 2.2);
        float localPhase = progress * (float) Math.PI * 2.0f - wordIndex * 0.55f;
        float translateY = -(float) Math.sin(localPhase) * 4.5f * envelope;
        float rotate = (float) Math.sin(localPhase) * 1.4f * envelope;
        boolean wordArrived = progress * (float) Math.PI * 2.0f >= wordIndex * 0.55f;

        return new WaveStepResult(
                progress,
                envelope,
                translateY,
                rotate,
                wordArrived,
                false
        );
    }

    /**
     * Resolves the active lyric line index for a given playback position.
     *
     * @param lyrics Sorted list of LyricLine objects
     * @param currentTimeMs Current playback position in milliseconds
     * @return Zero-based index of the active lyric line, or -1 if empty
     */
    public static int resolveActiveLyricIndex(List<LyricLine> lyrics, long currentTimeMs) {
        if (lyrics == null || lyrics.isEmpty()) {
            return -1;
        }

        int low = 0;
        int high = lyrics.size() - 1;

        if (currentTimeMs < lyrics.get(0).getTimeMs()) {
            return 0;
        }
        if (currentTimeMs >= lyrics.get(high).getTimeMs()) {
            return high;
        }

        int activeIdx = 0;
        while (low <= high) {
            int mid = (low + high) >>> 1;
            LyricLine line = lyrics.get(mid);
            if (line.getTimeMs() <= currentTimeMs) {
                activeIdx = mid;
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        return activeIdx;
    }

    /**
     * Calculates the translateY offset for the lyrics track to center the active line
     * inside the lyrics viewport.
     *
     * @param lineTop Top offset of the active line relative to the track in pixels
     * @param lineHeight Height of the active line in pixels
     * @param viewportHeight Total height of the lyrics viewport in pixels
     * @return Positive vertical scroll offset in pixels
     */
    public static float calculateLyricsTrackOffset(float lineTop, float lineHeight, float viewportHeight) {
        if (viewportHeight <= 0.0f) return 0.0f;
        float targetOffset = lineTop + lineHeight / 2.0f - viewportHeight / 2.0f;
        return Math.max(0.0f, targetOffset);
    }

    /**
     * Calculates the seek ratio [0.0..1.0] from a touch / click event on a timeline scrubber bar.
     *
     * @param touchX X coordinate of touch
     * @param barLeft Left X coordinate of scrubber bar
     * @param barWidth Total width of scrubber bar
     * @return Clamped ratio between 0.0f and 1.0f
     */
    public static float calculateScrubRatio(float touchX, float barLeft, float barWidth) {
        if (barWidth <= 0.0f) return 0.0f;
        float ratio = (touchX - barLeft) / barWidth;
        return Math.max(0.0f, Math.min(1.0f, ratio));
    }

    /**
     * Calculates progressive karaoke highlight progress percentage [0..100] for a lyric line.
     *
     * @param currentTimeSeconds Current playback time in seconds
     * @param startTimeSeconds Line start time in seconds
     * @param endTimeSeconds Line end time in seconds
     * @return Clamped progress percentage [0.0f..100.0f]
     */
    public static float calculateKaraokeProgress(float currentTimeSeconds, float startTimeSeconds, float endTimeSeconds) {
        float duration = Math.max(0.4f, endTimeSeconds - startTimeSeconds);
        float progress = ((currentTimeSeconds - startTimeSeconds) / duration) * 100.0f;
        return Math.max(0.0f, Math.min(100.0f, progress));
    }
}
