package com.edisound.skin.turntableair.settings;

/**
 * Representasi satu band frekuensi pada Hardware Equalizer 5-Band.
 * 
 * Frekuensi standar:
 * - Band 0: 60Hz  (Sub-Bass / Depth)
 * - Band 1: 230Hz (Bass / Warmth)
 * - Band 2: 910Hz (Mid / Vocal)
 * - Band 3: 3.6kHz (Presence / Clarity)
 * - Band 4: 14kHz (Air / Sparkle)
 * 
 * Rentang gain: -12.0 dB s/d +12.0 dB (step 0.5 dB).
 * Kompatibel dengan Java 7 murni.
 */
public class EqualizerBand {

    public static final float MIN_GAIN_DB = -12.0f;
    public static final float MAX_GAIN_DB = 12.0f;

    private final int index;
    private final int frequencyHz;
    private final String frequencyLabel;
    private final String name;
    private final String role;
    private float gainDb;

    public EqualizerBand(int index, int frequencyHz, String frequencyLabel, String name, String role, float initialGainDb) {
        this.index = index;
        this.frequencyHz = frequencyHz;
        this.frequencyLabel = frequencyLabel;
        this.name = name;
        this.role = role;
        this.gainDb = clampGain(initialGainDb);
    }

    public static float clampGain(float gain) {
        float rounded = Math.round(gain * 2.0f) / 2.0f;
        if (rounded < MIN_GAIN_DB) return MIN_GAIN_DB;
        if (rounded > MAX_GAIN_DB) return MAX_GAIN_DB;
        return rounded;
    }

    public int getIndex() {
        return index;
    }

    public int getFrequencyHz() {
        return frequencyHz;
    }

    public String getFrequencyLabel() {
        return frequencyLabel;
    }

    public String getName() {
        return name;
    }

    public String getRole() {
        return role;
    }

    public float getGainDb() {
        return gainDb;
    }

    public void setGainDb(float gainDb) {
        this.gainDb = clampGain(gainDb);
    }

    @Override
    public String toString() {
        return index + ": " + frequencyLabel + " (" + name + " / " + role + ") -> " + (gainDb >= 0 ? "+" : "") + gainDb + " dB";
    }
}
