package com.edisound.skin.turntableair.model;

/**
 * Enumerasi Skin / Mode Tampilan yang didukung oleh aplikasi EdiSound.
 * Kompatibel dengan Java 7 murni.
 */
public enum SkinMode {
    TURNTABLE_AIR("turntable-air", "Turntable Air", "Clean Light Vinyl"),
    DEFAULT("default-edisound", "Default EdiSound Mode", "Classic Minimalist List"),
    ZUNE_3D("zune-3d", "Zune 3D", "Dark Retro Typography");

    private final String id;
    private final String displayName;
    private final String tagline;

    private SkinMode(String id, String displayName, String tagline) {
        this.id = id;
        this.displayName = displayName;
        this.tagline = tagline;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getTagline() {
        return tagline;
    }

    public static SkinMode fromId(String id) {
        if (id == null) return TURNTABLE_AIR;
        for (SkinMode mode : values()) {
            if (mode.id.equalsIgnoreCase(id)) {
                return mode;
            }
        }
        return TURNTABLE_AIR;
    }
}
