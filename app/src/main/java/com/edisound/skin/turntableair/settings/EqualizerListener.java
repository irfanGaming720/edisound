package com.edisound.skin.turntableair.settings;

import com.edisound.skin.turntableair.model.EqPreset;

/**
 * Pendengar perubahan status Equalizer (Preset & Gain Band).
 * Kompatibel dengan Java 7 murni.
 */
public interface EqualizerListener {

    /**
     * Dipanggil saat preset equalizer berubah (misal beralih ke VOCAL_FORWARD, FLAT, atau CUSTOM).
     * @param newPreset preset baru yang aktif
     * @param gains array float[5] gain desibel yang baru diterapkan
     */
    void onPresetChanged(EqPreset newPreset, float[] gains);

    /**
     * Dipanggil saat salah satu gain band frekuensi digeser secara manual.
     * @param bandIndex indeks band (0 s/d 4)
     * @param newGainDb nilai gain desibel baru (-12.0 s/d +12.0)
     * @param currentPreset preset yang aktif (biasanya otomatis beralih ke CUSTOM)
     */
    void onBandGainChanged(int bandIndex, float newGainDb, EqPreset currentPreset);
}
