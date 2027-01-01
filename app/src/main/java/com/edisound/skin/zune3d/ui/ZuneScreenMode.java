package com.edisound.skin.zune3d.ui;

/**
 * Screen modes and view states for the Zune 3D user interface.
 * Compatible with pure Java 7 and Android API 18+.
 */
public enum ZuneScreenMode {
    /** 2D Linked-Panorama menu (Music, Photos, Settings, Playlists) */
    PANORAMA,

    /** 3D Cover Flow album wall */
    COVERFLOW,

    /** Fullscreen Now Playing screen with album art, controls, and scrubber */
    NOW_PLAYING,

    /** Fullscreen synchronized lyrics track with 750ms wave animations */
    LYRICS,

    /** Sub-view: Skin selector (Default EdiSound, Zune 3D, Turntable Air) */
    SETTINGS_SKINS,

    /** Sub-view: 5-Band Hardware/DSP Equalizer */
    SETTINGS_EQUALIZER,

    /** Sub-view: Library folder storage and rescan */
    SETTINGS_STORAGE,

    /** Sub-view: Display brightness slider */
    SETTINGS_BRIGHTNESS,

    /** Sub-view: Physical QWERTY keymap reference */
    SETTINGS_KEYBOARD,

    /** Sub-view: About Zune 3D */
    SETTINGS_ABOUT,

    /** Sub-view: Support Project (SociaBuzz and QRIS thumbnail) */
    SETTINGS_SUPPORT
}
