package com.edisound.skin.turntableair.settings;

import com.edisound.skin.turntableair.bridge.AudioEngineAdapter;
import com.edisound.skin.turntableair.model.EqPreset;
import java.util.ArrayList;
import java.util.List;

/**
 * Controller Hardware Equalizer 5-Band DSP (-12.0 dB s/d +12.0 dB).
 * 
 * Mengatur:
 * 1. 5 Band Frekuensi Standar:
 *    - 60Hz  (Sub-Bass / Depth)
 *    - 230Hz (Bass / Warmth)
 *    - 910Hz (Mid / Vocal)
 *    - 3.6kHz (Presence / Clarity)
 *    - 14kHz (Air / Sparkle)
 * 2. Pemilihan Preset EQ:
 *    - FLAT, VOCAL_FORWARD, WARM_BASS, ACOUSTIC, HI_RES_CLARITY, CUSTOM.
 * 3. Logika Perpindahan Otomatis ke CUSTOM:
 *    - Setiap kali slider band diubah secara manual, preset otomatis beralih ke CUSTOM.
 * 4. Sinkronisasi Dua Arah:
 *    - Terhubung langsung ke AudioEngineAdapter (sinkronisasi hardware/audio graph)
 *    - Terhubung ke SettingsStorageAdapter (persistensi pengaturan antar sesi).
 * 
 * Kompatibel dengan Java 7 murni.
 */
public class EqualizerController {

    public static final String KEY_EQ_PRESET = "turntable_air_eq_preset";
    public static final String KEY_EQ_GAINS = "turntable_air_eq_gains";

    public static final int BAND_COUNT = 5;
    public static final int[] FREQUENCIES_HZ = new int[] { 60, 230, 910, 3600, 14000 };
    public static final String[] FREQUENCY_LABELS = new String[] { "60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz" };
    public static final String[] BAND_NAMES = new String[] { "Sub-Bass", "Bass", "Mid", "Presence", "Air" };
    public static final String[] BAND_ROLES = new String[] { "Depth", "Warmth", "Vocal", "Clarity", "Sparkle" };

    private final EqualizerBand[] bands = new EqualizerBand[BAND_COUNT];
    private EqPreset currentPreset = EqPreset.VOCAL_FORWARD;

    private AudioEngineAdapter audioEngine;
    private SettingsStorageAdapter storage;
    private final List<EqualizerListener> listeners = new ArrayList<EqualizerListener>();

    public EqualizerController() {
        this(null, null);
    }

    public EqualizerController(AudioEngineAdapter audioEngine, SettingsStorageAdapter storage) {
        this.audioEngine = audioEngine;
        this.storage = storage;

        float[] defaultGains = EqPreset.VOCAL_FORWARD.getDefaultGains();
        for (int i = 0; i < BAND_COUNT; i++) {
            bands[i] = new EqualizerBand(
                    i,
                    FREQUENCIES_HZ[i],
                    FREQUENCY_LABELS[i],
                    BAND_NAMES[i],
                    BAND_ROLES[i],
                    defaultGains[i]
            );
        }

        // Muat dari penyimpanan jika tersedia
        if (this.storage != null) {
            loadFromStorage();
        }

        // Sinkronisasi awal ke audio engine
        if (this.audioEngine != null) {
            syncToAudioEngine();
        }
    }

    /**
     * Memuat konfigurasi preset dan gain dari storage adapter.
     */
    public void loadFromStorage() {
        if (storage == null) return;

        String savedPresetStr = storage.getString(KEY_EQ_PRESET, null);
        if (savedPresetStr != null) {
            this.currentPreset = EqPreset.fromLabel(savedPresetStr);
        }

        float[] defaultGains = currentPreset != EqPreset.CUSTOM
                ? currentPreset.getDefaultGains()
                : EqPreset.VOCAL_FORWARD.getDefaultGains();

        float[] savedGains = storage.getFloatArray(KEY_EQ_GAINS, defaultGains);
        if (savedGains != null && savedGains.length >= BAND_COUNT) {
            for (int i = 0; i < BAND_COUNT; i++) {
                bands[i].setGainDb(savedGains[i]);
            }
        }
    }

    /**
     * Menyimpan konfigurasi preset dan gain saat ini ke storage adapter.
     */
    public void saveToStorage() {
        if (storage == null) return;
        storage.putString(KEY_EQ_PRESET, currentPreset.name().toLowerCase());
        storage.putFloatArray(KEY_EQ_GAINS, getGains());
        storage.commit();
    }

    /**
     * Menyinkronkan konfigurasi preset dan seluruh band ke AudioEngineAdapter.
     */
    public void syncToAudioEngine() {
        if (audioEngine == null) return;
        audioEngine.setEqPreset(currentPreset);
        if (currentPreset == EqPreset.CUSTOM) {
            for (int i = 0; i < BAND_COUNT; i++) {
                audioEngine.setEqGain(i, bands[i].getGainDb());
            }
        }
    }

    /**
     * Mengatur preset equalizer (misal FLAT, VOCAL_FORWARD, WARM_BASS, ACOUSTIC, HI_RES_CLARITY).
     * Jika preset bukan CUSTOM, nilai 5 band akan otomatis diisi dengan gain default preset tersebut.
     */
    public void setPreset(EqPreset preset) {
        if (preset == null) preset = EqPreset.VOCAL_FORWARD;
        this.currentPreset = preset;

        if (preset != EqPreset.CUSTOM) {
            float[] def = preset.getDefaultGains();
            for (int i = 0; i < BAND_COUNT && i < def.length; i++) {
                bands[i].setGainDb(def[i]);
            }
        }

        if (audioEngine != null) {
            audioEngine.setEqPreset(preset);
            if (preset == EqPreset.CUSTOM) {
                float[] g = getGains();
                for (int i = 0; i < BAND_COUNT; i++) {
                    audioEngine.setEqGain(i, g[i]);
                }
            }
        }

        saveToStorage();
        notifyPresetChanged();
    }

    /**
     * Mengatur gain desibel salah satu band frekuensi (-12.0 s/d +12.0 dB).
     * Secara otomatis mengubah status preset aktif menjadi CUSTOM.
     */
    public void setBandGain(int bandIndex, float gainDb) {
        if (bandIndex < 0 || bandIndex >= BAND_COUNT) {
            return;
        }

        bands[bandIndex].setGainDb(gainDb);
        this.currentPreset = EqPreset.CUSTOM;

        if (audioEngine != null) {
            audioEngine.setEqGain(bandIndex, bands[bandIndex].getGainDb());
        }

        saveToStorage();
        notifyBandGainChanged(bandIndex, bands[bandIndex].getGainDb());
    }

    /**
     * Mengatur nilai seluruh 5 band sekaligus.
     * Mengubah preset menjadi CUSTOM.
     */
    public void setAllGains(float[] gains) {
        if (gains == null) return;
        for (int i = 0; i < BAND_COUNT && i < gains.length; i++) {
            bands[i].setGainDb(gains[i]);
        }
        this.currentPreset = EqPreset.CUSTOM;

        if (audioEngine != null) {
            for (int i = 0; i < BAND_COUNT; i++) {
                audioEngine.setEqGain(i, bands[i].getGainDb());
            }
        }

        saveToStorage();
        notifyPresetChanged();
    }

    /**
     * Reset equalizer ke nilai standar bawaan Turntable Air (VOCAL_FORWARD).
     */
    public void resetToDefault() {
        setPreset(EqPreset.VOCAL_FORWARD);
    }

    /**
     * Reset equalizer ke FLAT (semua band 0.0 dB).
     */
    public void resetToFlat() {
        setPreset(EqPreset.FLAT);
    }

    public EqPreset getPreset() {
        return currentPreset;
    }

    public EqualizerBand getBand(int bandIndex) {
        if (bandIndex < 0 || bandIndex >= BAND_COUNT) return null;
        return bands[bandIndex];
    }

    public float getBandGain(int bandIndex) {
        if (bandIndex < 0 || bandIndex >= BAND_COUNT) return 0.0f;
        return bands[bandIndex].getGainDb();
    }

    public float[] getGains() {
        float[] copy = new float[BAND_COUNT];
        for (int i = 0; i < BAND_COUNT; i++) {
            copy[i] = bands[i].getGainDb();
        }
        return copy;
    }

    public EqualizerBand[] getBands() {
        EqualizerBand[] copy = new EqualizerBand[BAND_COUNT];
        System.arraycopy(bands, 0, copy, 0, BAND_COUNT);
        return copy;
    }

    public void setAudioEngine(AudioEngineAdapter audioEngine) {
        this.audioEngine = audioEngine;
        if (this.audioEngine != null) {
            syncToAudioEngine();
        }
    }

    public void setStorage(SettingsStorageAdapter storage) {
        this.storage = storage;
        if (this.storage != null) {
            saveToStorage();
        }
    }

    public void addListener(EqualizerListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(EqualizerListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    private void notifyPresetChanged() {
        float[] currentGains = getGains();
        for (int i = 0; i < listeners.size(); i++) {
            try {
                listeners.get(i).onPresetChanged(currentPreset, currentGains);
            } catch (Exception ignored) {}
        }
    }

    private void notifyBandGainChanged(int bandIndex, float newGainDb) {
        for (int i = 0; i < listeners.size(); i++) {
            try {
                listeners.get(i).onBandGainChanged(bandIndex, newGainDb, currentPreset);
            } catch (Exception ignored) {}
        }
    }
}
