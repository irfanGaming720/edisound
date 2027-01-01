package com.edisound.skin.turntableair.visualizer;

/**
 * Snapshot data hasil pemrosesan gelombang visualizer (WAVE Mode Oscilloscope).
 * Berisi koordinat titik garis primer (Primary Wave) dan trace harmonik cermin (Quasi-Mirrored),
 * serta posisi live endpoint dot untuk layar compact 720x720.
 * Menggunakan array primitif float[] murni tanpa pembentukan objek per-titik.
 * Kompatibel dengan Java 7 murni.
 */
public class MarketWaveState {

    private final int pointCount;
    private final float[] primaryX;
    private final float[] primaryY;
    private final float[] mirrorX;
    private final float[] mirrorY;
    private final float[] norms;

    private final float centerY;
    private final float peakDev;
    private final int zeroCrossingIndex;
    private final boolean silent;
    private final float endpointDotX;
    private final float endpointDotY;

    public MarketWaveState(int pointCount, float[] primaryX, float[] primaryY,
                           float[] mirrorX, float[] mirrorY, float[] norms,
                           float centerY, float peakDev, int zeroCrossingIndex,
                           boolean silent, float endpointDotX, float endpointDotY) {
        this.pointCount = pointCount;
        this.primaryX = primaryX;
        this.primaryY = primaryY;
        this.mirrorX = mirrorX;
        this.mirrorY = mirrorY;
        this.norms = norms;
        this.centerY = centerY;
        this.peakDev = peakDev;
        this.zeroCrossingIndex = zeroCrossingIndex;
        this.silent = silent;
        this.endpointDotX = endpointDotX;
        this.endpointDotY = endpointDotY;
    }

    public int getPointCount() {
        return pointCount;
    }

    public float[] getPrimaryX() {
        return primaryX;
    }

    public float[] getPrimaryY() {
        return primaryY;
    }

    public float[] getMirrorX() {
        return mirrorX;
    }

    public float[] getMirrorY() {
        return mirrorY;
    }

    public float[] getNorms() {
        return norms;
    }

    public float getCenterY() {
        return centerY;
    }

    public float getPeakDev() {
        return peakDev;
    }

    public int getZeroCrossingIndex() {
        return zeroCrossingIndex;
    }

    public boolean isSilent() {
        return silent;
    }

    public float getEndpointDotX() {
        return endpointDotX;
    }

    public float getEndpointDotY() {
        return endpointDotY;
    }
}
