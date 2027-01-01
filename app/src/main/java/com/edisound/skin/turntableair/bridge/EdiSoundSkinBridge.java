package com.edisound.skin.turntableair.bridge;

import com.edisound.skin.turntableair.model.Playlist;
import com.edisound.skin.turntableair.model.RepeatMode;
import com.edisound.skin.turntableair.model.SkinMode;
import com.edisound.skin.turntableair.model.Track;
import java.util.List;

/**
 * Interface Bridge Utama penghubung UI Skin modular (Turntable Air, Default, Zune 3D)
 * dengan Core Engine, Audio DSP, SQLite/Local Storage, dan State aplikasi EdiSound.
 * Memastikan zero platform-lockin dan dapat berjalan pada runtime APK Java 7 murni.
 */
public interface EdiSoundSkinBridge {

    // --- 1. Skin Mode Management ---
    /** Mengambil skin yang sedang aktif */
    SkinMode getCurrentSkin();

    /** Berpindah ke skin antarmuka lain */
    void switchSkin(SkinMode skinMode);

    /** Mendaftarkan listener pergantian skin */
    void addSkinChangeListener(SkinChangeListener listener);

    /** Mencabut listener pergantian skin */
    void removeSkinChangeListener(SkinChangeListener listener);


    // --- 2. Low-Level Audio Engine & DSP ---
    /** Mengambil adapter audio engine untuk kontrol level rendah & visualizer */
    AudioEngineAdapter getAudioEngine();


    // --- 3. Playback Controls & Queue Navigation ---
    /** Mengambil track yang sedang aktif diputar */
    Track getCurrentTrack();

    /** Mengambil indeks track aktif di dalam antrean */
    int getCurrentTrackIndex();

    /** Mengambil daftar lagu dalam antrean putar */
    List<Track> getQueue();

    /** Mengatur antrean baru dan langsung memutar track pada indeks start */
    void setQueueAndPlay(List<Track> tracks, int startIndex);

    /** Memutar track tertentu (menambahkan ke antrean jika belum ada) */
    void playTrack(Track track);

    /** Memutar lagu pada indeks tertentu di antrean */
    void playQueueIndex(int index);

    /** Memulai atau melanjutkan pemutaran */
    void play();

    /** Menjeda pemutaran */
    void pause();

    /** Toggle play / pause */
    void togglePlayPause();

    /** Memutar lagu berikutnya sesuai mode repeat & shuffle */
    void nextTrack();

    /** Memutar lagu sebelumnya (atau rewind ke 0 jika > 3 detik) */
    void prevTrack();

    /** Memeriksa apakah audio sedang diputar */
    boolean isPlaying();

    /** Mengambil mode pengulangan (OFF, ALL, ONE) */
    RepeatMode getRepeatMode();

    /** Mengganti siklus pengulangan (OFF -> ALL -> ONE -> OFF) */
    void cycleRepeatMode();

    /** Mengatur mode pengulangan secara eksplisit */
    void setRepeatMode(RepeatMode mode);

    /** Memeriksa apakah mode shuffle aktif */
    boolean isShuffle();

    /** Toggle acak daftar lagu */
    void toggleShuffle();

    /** Mengatur status shuffle */
    void setShuffle(boolean shuffle);


    // --- 4. Library & Pencarian Lagu ---
    /** Mengambil seluruh pustaka lagu lokal */
    List<Track> getAllTracks();

    /** Mencari lagu berdasarkan judul, artis, atau album (case-insensitive) */
    List<Track> searchTracks(String query);


    // --- 5. Playlist & Favorit (Liked Music) ---
    /** Mengambil seluruh playlist yang tersimpan */
    List<Playlist> getAllPlaylists();

    /** Mengambil playlist berdasarkan ID */
    Playlist getPlaylist(String playlistId);

    /** Membuat playlist baru */
    Playlist createPlaylist(String name);

    /** Menghapus playlist */
    boolean deletePlaylist(String playlistId);

    /** Menambahkan lagu ke playlist */
    boolean addTrackToPlaylist(String playlistId, String trackId);

    /** Menghapus lagu dari playlist */
    boolean removeTrackFromPlaylist(String playlistId, String trackId);

    /** Memeriksa apakah lagu ditandai sebagai favorit (Liked) */
    boolean isTrackLiked(String trackId);

    /** Toggle status favorit lagu */
    void toggleLikeTrack(String trackId);

    /** Mengambil seluruh lagu yang disukai */
    List<Track> getLikedTracks();


    // --- 6. Support Project & Donasi ---
    /** Mengambil judul Support Project */
    String getSupportTitle();

    /** Mengambil subjudul Support Project */
    String getSupportSubtitle();

    /** Mengambil deskripsi lengkap dukungan pengembang */
    String getSupportDescription();

    /** Mengambil nama merchant QRIS */
    String getQrisStoreName();

    /** Mengambil NMID QRIS */
    String getQrisNmid();

    /** Mengambil URI/Path asset gambar QRIS */
    String getQrisImageUri();

    /** Mengambil URL SociaBuzz Tip Jar */
    String getSociaBuzzUrl();

    /** Membuka tautan SociaBuzz di browser perangkat */
    void openSociaBuzzUrl();


    // --- 7. Pengaturan Sistem & Navigasi ---
    /** Mengambil kecerahan layar aplikasi (0 - 100) */
    int getBrightness();

    /** Mengatur kecerahan layar aplikasi (0 - 100) */
    void setBrightness(int percent);

    /** Menangani penekanan tombol fisik Back / ESC / Backspace (LIFO) */
    boolean handleBackPressed();


    // --- 8. Event State Listeners ---
    /** Mendaftarkan listener pemantau status global pemutar */
    void addStateListener(SkinStateListener listener);

    /** Mencabut listener pemantau status global pemutar */
    void removeStateListener(SkinStateListener listener);
}
