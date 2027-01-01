package com.edisound.skin.turntableair.settings;

/**
 * Sub-tampilan navigasi di dalam menu Settings (SettingsView).
 * Mendukung tombol kembali (Backspace / physical key) untuk kembali ke level MAIN.
 * Kompatibel dengan Java 7 murni.
 */
public enum SettingsSubView {
    MAIN("main", "Settings", "System & Player Configuration"),
    SKINS("skins", "Skins", "Select Player Skin"),
    EQUALIZER("equalizer", "Equalizer", "5-Band DSP & Hardware Audio Presets"),
    LIBRARY("library", "Music Library", "Audio Directories & Track Indexing"),
    BRIGHTNESS("brightness", "Display Brightness", "BlackBerry Compact Screen Luminance"),
    KEYBOARD("keyboard", "Keyboard Shortcuts", "BlackBerry Q10 Hardware Keys"),
    ABOUT("about", "About EdiSound", "System Information & Version"),
    SUPPORT("support", "Support Project", "Donation & QRIS/SociaBuzz");

    private final String id;
    private final String title;
    private final String subtitle;

    private SettingsSubView(String id, String title, String subtitle) {
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public boolean isMain() {
        return this == MAIN;
    }

    /**
     * Parsing ID string ke enum SettingsSubView.
     * Mendukung alias "appearance" yang secara otomatis dipetakan ke SKINS.
     */
    public static SettingsSubView fromId(String id) {
        if (id == null) return MAIN;
        String lower = id.trim().toLowerCase();
        if (lower.equals("appearance") || lower.equals("skins") || lower.equals("skin")) {
            return SKINS;
        }
        for (SettingsSubView v : values()) {
            if (v.id.equalsIgnoreCase(lower) || v.name().equalsIgnoreCase(lower)) {
                return v;
            }
        }
        return MAIN;
    }
}
