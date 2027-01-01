package com.edisound.skin.zune3d.model;

import java.util.Arrays;

/**
 * Domain model representing a 5-band Equalizer Preset in Zune 3D.
 * Bands: 60Hz, 230Hz, 910Hz, 4kHz, 14kHz (range -12 dB to +12 dB).
 * Compatible with pure Java 7.
 */
public class EqPreset {

    public static final int BAND_COUNT = 5;
    public static final int MIN_GAIN_DB = -12;
    public static final int MAX_GAIN_DB = 12;

    public static final String[] BAND_LABELS = new String[] {
            "60Hz", "230Hz", "910Hz", "4kHz", "14kHz"
    };

    public static final int[] BAND_CENTER_FREQS = new int[] {
            60, 230, 910, 4000, 14000
    };

    private final String name;
    private final int[] bands;

    public EqPreset(String name, int[] bands) {
        this.name = (name != null) ? name : "Custom";
        this.bands = new int[BAND_COUNT];
        if (bands != null) {
            for (int i = 0; i < BAND_COUNT && i < bands.length; i++) {
                this.bands[i] = Math.max(MIN_GAIN_DB, Math.min(MAX_GAIN_DB, bands[i]));
            }
        }
    }

    public String getName() {
        return name;
    }

    public int[] getBands() {
        return Arrays.copyOf(bands, bands.length);
    }

    public int getBandGain(int bandIndex) {
        if (bandIndex >= 0 && bandIndex < BAND_COUNT) {
            return bands[bandIndex];
        }
        return 0;
    }

    public boolean matches(int[] testBands) {
        if (testBands == null || testBands.length != BAND_COUNT) {
            return false;
        }
        for (int i = 0; i < BAND_COUNT; i++) {
            if (this.bands[i] != testBands[i]) {
                return false;
            }
        }
        return true;
    }

    /**
     * Standard built-in equalizer presets identical to the Zune 3D web edition.
     */
    public static EqPreset[] createDefaultPresets() {
        return new EqPreset[] {
                new EqPreset("Vocal Forward", new int[] { -1, 1, 4, 2, 0 }),
                new EqPreset("Flat",          new int[] { 0, 0, 0, 0, 0 }),
                new EqPreset("Bass Boost",    new int[] { 5, 4, 1, 0, -1 }),
                new EqPreset("Warm",          new int[] { 3, 2, 1, -1, -2 }),
                new EqPreset("Electronic",    new int[] { 4, 2, -1, 2, 4 }),
                new EqPreset("Rock",          new int[] { 4, 2, -2, 2, 5 })
        };
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EqPreset eqPreset = (EqPreset) o;
        if (!name.equals(eqPreset.name)) return false;
        return Arrays.equals(bands, eqPreset.bands);
    }

    @Override
    public int hashCode() {
        int result = name.hashCode();
        result = 31 * result + Arrays.hashCode(bands);
        return result;
    }

    @Override
    public String toString() {
        return "EqPreset{" +
                "name='" + name + '\'' +
                ", bands=" + Arrays.toString(bands) +
                '}';
    }
}
