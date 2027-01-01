package com.edisound.skin.turntableair.bridge;

import com.edisound.skin.turntableair.model.AudioLevels;
import com.edisound.skin.turntableair.model.EqPreset;
import com.edisound.skin.turntableair.model.Track;

/**
 * Interface abstraksi Audio Engine tingkat rendah (Media player / OpenSL ES / Android MediaPlayer).
 * Memisahkan logika rendering UI Turntable Air dari engine audio fisik.
 * Kompatibel dengan Java 7 murni.
 */
public interface AudioEngineAdapter {

    /** Memuat track lagu baru ke engine */
    void loadTrack(Track track);

    /** Memulai pemutaran audio */
    void play();

    /** Menjeda pemutaran audio */
    void pause();

    /** Menghentikan pemutaran audio */
    void stop();

    /** Melompat ke detik tertentu */
    void seekTo(double seconds);

    /** Memeriksa apakah audio sedang berputar */
    boolean isPlaying();

    /** Mengambil posisi waktu pemutaran saat ini (detik) */
    double getCurrentTime();

    /** Mengambil total durasi audio (detik) */
    double getDuration();

    /** Mengatur level volume master (0.0f s/d 1.0f) */
    void setVolume(float volume);

    /** Mengambil volume master saat ini */
    float getVolume();

    /** Mengatur status mute */
    void setMuted(boolean muted);

    /** Memeriksa status mute */
    boolean isMuted();

    /**
     * Mengatur gain desibel pada salah satu dari 5 band EQ hardware.
     * Band 0 = 60Hz, Band 1 = 230Hz, Band 2 = 910Hz, Band 3 = 3.6kHz, Band 4 = 14kHz.
     * Range dB: -12.0f s/d +12.0f.
     */
    void setEqGain(int bandIndex, float gainDb);

    /** Mengambil 5 nilai gain EQ saat ini dalam bentuk array float[5] */
    float[] getEqGains();

    /** Mengatur preset EQ sekaligus memperbarui 5 band */
    void setEqPreset(EqPreset preset);

    /** Mengambil preset EQ aktif */
    EqPreset getEqPreset();

    /** Mengisi buffer dengan data frekuensi FFT (0 - 255) */
    void getByteFrequencyData(byte[] outBuffer);

    /** Mengisi buffer dengan data gelombang time-domain (0 - 255, center ~128) */
    void getByteTimeDomainData(byte[] outBuffer);

    /** Mengambil snapshot level audio (bass, mid, full, wave, rawFreq) */
    AudioLevels getAudioLevels();

    /** Mendaftarkan pendengar event audio */
    void addListener(AudioEventListener listener);

    /** Mencabut pendengar event audio */
    void removeListener(AudioEventListener listener);

    /** Membersihkan memori & menghentikan thread audio */
    void release();
}
