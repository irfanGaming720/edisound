package com.edisound.skin.zune3d.lyrics;

/**
 * Result metrics for word-level or character-level sinusoidal wave displacement in lyrics animation.
 * Compatible with pure Java 7.
 */
public class WaveStepResult {

    private final float progress;
    private final float envelope;
    private final float translateY;
    private final float rotate;
    private final boolean wordArrived;
    private final boolean settled;

    public WaveStepResult(float progress, float envelope, float translateY, float rotate, boolean wordArrived, boolean settled) {
        this.progress = progress;
        this.envelope = envelope;
        this.translateY = translateY;
        this.rotate = rotate;
        this.wordArrived = wordArrived;
        this.settled = settled;
    }

    public float getProgress() {
        return progress;
    }

    public float getEnvelope() {
        return envelope;
    }

    public float getTranslateY() {
        return translateY;
    }

    public float getRotate() {
        return rotate;
    }

    public boolean isWordArrived() {
        return wordArrived;
    }

    public boolean isSettled() {
        return settled;
    }

    @Override
    public String toString() {
        return "WaveStepResult{" +
                "progress=" + progress +
                ", envelope=" + envelope +
                ", translateY=" + translateY +
                ", rotate=" + rotate +
                ", wordArrived=" + wordArrived +
                ", settled=" + settled +
                '}';
    }
}
