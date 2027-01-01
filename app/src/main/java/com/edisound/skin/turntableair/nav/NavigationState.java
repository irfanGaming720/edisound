package com.edisound.skin.turntableair.nav;

/**
 * Interface abstraksi state navigasi UI yang dibutuhkan oleh GlobalKeyboardNavigator.
 * Mengontrol fokus input teks, status search overlay, tampilan Now Playing,
 * display mode (turntable vs lyrics), serta menu tabs.
 * Kompatibel dengan Java 7 murni.
 */
public interface NavigationState {

    /** Memeriksa apakah kursor sedang berada di dalam input teks / search field */
    boolean isTextInputFocused();
    void setTextInputFocused(boolean focused);

    /** Memeriksa apakah search bar overlay sedang terbuka */
    boolean isSearchOpen();
    void setIsSearchOpen(boolean open);

    /** Mengambil teks query pencarian */
    String getSearchQuery();
    void setSearchQuery(String query);

    /** Membuka search bar dan fokus ke input */
    void openSearch();

    /** Menutup search bar dan mereset query */
    void closeSearch();

    /** Memeriksa apakah tampilan Now Playing layar penuh sedang aktif */
    boolean isPlayerOpen();
    void setIsPlayerOpen(boolean open);

    /** Mengambil view aktif saat ini ("menu" atau "player") */
    String getActiveView();
    void setActiveView(String view);

    /** Mengambil mode tampilan Now Playing ("turntable" atau "lyrics") */
    String getPlayerDisplayMode();
    void setPlayerDisplayMode(String mode);

    /** Toggle antara mode turntable vinyl dan synced lyrics */
    void togglePlayerDisplayMode();

    /** Mengambil mode menu aktif ("list", "cards", "market", "settings") */
    String getMenuMode();
    void setMenuMode(String mode);

    /** Memeriksa apakah terdapat lagu yang sedang dimuat */
    boolean hasCurrentTrack();

    /** Perintah playback */
    void togglePlay();
    void nextTrack();
    void prevTrack();
}
