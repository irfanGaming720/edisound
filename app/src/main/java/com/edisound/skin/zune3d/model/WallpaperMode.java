package com.edisound.skin.zune3d.model;

/**
 * Wallpaper background display mode for Zune 3D panorama canvas.
 * Compatible with pure Java 7.
 */
public enum WallpaperMode {
    FIXED,
    SHUFFLE,
    CUSTOM,
    SLIDESHOW,
    ALBUM_ART;

    public static WallpaperMode fromString(String modeStr, WallpaperMode defaultMode) {
        if (modeStr == null) return defaultMode;
        try {
            return WallpaperMode.valueOf(modeStr.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return defaultMode;
        }
    }
}
