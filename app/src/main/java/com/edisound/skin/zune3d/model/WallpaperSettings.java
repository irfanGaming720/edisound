package com.edisound.skin.zune3d.model;

/**
 * Wallpaper configuration settings in Zune 3D.
 * Compatible with pure Java 7.
 */
public class WallpaperSettings {

    private WallpaperMode mode;
    private String activeWallpaperId;

    public WallpaperSettings() {
        this(WallpaperMode.FIXED, null);
    }

    public WallpaperSettings(WallpaperMode mode, String activeWallpaperId) {
        this.mode = (mode != null) ? mode : WallpaperMode.FIXED;
        this.activeWallpaperId = activeWallpaperId;
    }

    public WallpaperMode getMode() {
        return mode;
    }

    public void setMode(WallpaperMode mode) {
        if (mode != null) {
            this.mode = mode;
        }
    }

    public String getActiveWallpaperId() {
        return activeWallpaperId;
    }

    public void setActiveWallpaperId(String activeWallpaperId) {
        this.activeWallpaperId = activeWallpaperId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        WallpaperSettings that = (WallpaperSettings) o;
        if (mode != that.mode) return false;
        return activeWallpaperId != null ? activeWallpaperId.equals(that.activeWallpaperId) : that.activeWallpaperId == null;
    }

    @Override
    public int hashCode() {
        int result = mode.hashCode();
        result = 31 * result + (activeWallpaperId != null ? activeWallpaperId.hashCode() : 0);
        return result;
    }

    @Override
    public String toString() {
        return "WallpaperSettings{" +
                "mode=" + mode +
                ", activeWallpaperId='" + activeWallpaperId + '\'' +
                '}';
    }
}
