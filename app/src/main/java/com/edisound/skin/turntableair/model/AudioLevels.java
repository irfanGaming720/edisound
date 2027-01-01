package com.edisound.skin.turntableair.model;

/**
 * Data snapshot level audio real-time dari Analyser DSP.
 * Digunakan untuk visualizer (BASS, MID, FULL, WAVE, MAX) dan animasi vinyl/tonearm.
 * Kompatibel dengan Java 7 murni.
 */
public class AudioLevels {
    private final float bass;      // 0.0f - 1.0f (Low freq ~20Hz - 250Hz)
    private final float mid;       // 0.0f - 1.0f (Mid freq ~250Hz - 2000Hz)
    private final float full;      // 0.0f - 1.0f (Spectrum average)
    private final int max;         // 0 - 255 (Peak frequency value)
    private final float dominantHz;// Dominant peak frequency in Hz
    private final byte[] wave;     // Time-domain raw wave data (around 128)
    private final byte[] rawFreq;  // Frequency bins data (0 - 255)

    public AudioLevels(float bass, float mid, float full, int max, float dominantHz,
                       byte[] wave, byte[] rawFreq) {
        this.bass = bass;
        this.mid = mid;
        this.full = full;
        this.max = max;
        this.dominantHz = dominantHz;

        if (wave != null) {
            this.wave = new byte[wave.length];
            System.arraycopy(wave, 0, this.wave, 0, wave.length);
        } else {
            this.wave = new byte[0];
        }

        if (rawFreq != null) {
            this.rawFreq = new byte[rawFreq.length];
            System.arraycopy(rawFreq, 0, this.rawFreq, 0, rawFreq.length);
        } else {
            this.rawFreq = new byte[0];
        }
    }

    public float getBass() {
        return bass;
    }

    public float getMid() {
        return mid;
    }

    public float getFull() {
        return full;
    }

    public int getMax() {
        return max;
    }

    public float getDominantHz() {
        return dominantHz;
    }

    public byte[] getWave() {
        byte[] copy = new byte[wave.length];
        System.arraycopy(wave, 0, copy, 0, wave.length);
        return copy;
    }

    public byte[] getRawFreq() {
        byte[] copy = new byte[rawFreq.length];
        System.arraycopy(rawFreq, 0, copy, 0, rawFreq.length);
        return copy;
    }
}
