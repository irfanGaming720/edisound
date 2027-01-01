package com.edisound.skin.zune3d.adapter;

import com.edisound.skin.zune3d.model.EqPreset;

/**
 * Adapter interface for the 5-band Hardware/DSP Equalizer.
 * Bands: 60Hz, 230Hz, 910Hz, 4kHz, 14kHz (-12 dB to +12 dB).
 * Compatible with pure Java 7 and Android android.media.audiofx.Equalizer API 18+.
 */
public interface EqualizerAdapter {

    interface EqualizerListener {
        void onBandGainChanged(int bandIndex, int gainDb);
        void onPresetChanged(int presetIndex);
    }

    int getBandCount();

    int getBandGain(int bandIndex);

    void setBandGain(int bandIndex, int gainDb);

    int[] getAllBandGains();

    void setAllBandGains(int[] gainsDb);

    EqPreset[] getAvailablePresets();

    int getActivePresetIndex();

    void applyPreset(int presetIndex);

    void addEqualizerListener(EqualizerListener listener);

    void removeEqualizerListener(EqualizerListener listener);
}
