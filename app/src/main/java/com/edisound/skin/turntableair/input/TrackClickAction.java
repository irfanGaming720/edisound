package com.edisound.skin.turntableair.input;

/**
 * Aksi yang dihasilkan dari deteksi klik / tap pada baris daftar lagu.
 * Kompatibel dengan Java 7 murni.
 */
public enum TrackClickAction {
    /** Memulai pemutaran lagu baru di background tanpa membuka layar penuh player */
    PLAY_BACKGROUND,

    /** Membuka layar penuh Now Playing / piringan hitam vinyl (Double-tap < 450ms atau klik lagu yang sedang aktif) */
    OPEN_NOW_PLAYING,

    /** Toggle play / pause lagu yang sedang berjalan */
    TOGGLE_PLAY_PAUSE
}
