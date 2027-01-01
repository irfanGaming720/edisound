package com.edisound.skin.turntableair.model;

/**
 * Preset Equalizer 5-Band Hardware DSP (-12dB s/d +12dB).
 * Frekuensi band standar: 60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz.
 * Nilai gain disinkronkan 100% dengan audioEngine.ts.
 * Kompatibel dengan Java 7 murni.
 */
public enum EqPreset {
    FLAT("Flat", new float[] { 0.0f, 0.0f, 0.0f, 0.0f, 0.0f }),
    VOCAL_FORWARD("Vocal Forward", new float[] { -1.0f, 0.0f, 4.5f, 5.0f, 2.0f }),
    WARM_BASS("Warm Bass", new float[] { 7.0f, 5.0f, -1.0f, -2.0f, -2.5f }),
    ACOUSTIC("Acoustic", new float[] { 2.0f, 1.5f, 3.0f, 3.5f, 4.0f }),
    HI_RES_CLARITY("Hi-Res Clarity", new float[] { -1.0f, 0.0f, 1.5f, 4.5f, 7.0f }),
    CUSTOM("Custom", new float[] { 0.0f, 0.0f, 0.0f, 0.0f, 0.0f });

    public static final int[] STANDARD_FREQUENCIES_HZ = new int[] { 60, 230, 910, 3600, 14000 };

    private final String label;
    private final float[] gains;

    private EqPreset(String label, float[] defaultGains) {
        this.label = label;
        this.gains = defaultGains;
    }

    public String getLabel() {
        return label;
    }

    public float[] getDefaultGains() {
        float[] copy = new float[gains.length];
        System.arraycopy(gains, 0, copy, 0, gains.length);
        return copy;
    }

    public static EqPreset fromLabel(String label) {
        if (label == null) return VOCAL_FORWARD;
        for (EqPreset preset : values()) {
            if (preset.label.equalsIgnoreCase(label) || preset.name().equalsIgnoreCase(label)) {
                return preset;
            }
        }
        return CUSTOM;
    }
}
