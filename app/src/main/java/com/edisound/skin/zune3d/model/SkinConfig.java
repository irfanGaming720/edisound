package com.edisound.skin.zune3d.model;

/**
 * Global Constants & Configuration Specifications for Zune 3D Skin.
 * Target Hardware: 720x720 1:1 Square Viewport (BlackBerry Q10 / Android API 18).
 * Compatible with pure Java 7.
 */
public final class SkinConfig {

    private SkinConfig() {
        // Prevent instantiation
    }

    // ========================================================
    // 1. Hardware Viewport & Display Dimensions
    // ========================================================
    public static final int VIEWPORT_WIDTH = 720;
    public static final int VIEWPORT_HEIGHT = 720;
    public static final float VIEWPORT_ASPECT_RATIO = 1.0f; // 1:1 Square

    // ========================================================
    // 2. Metro Panorama & Scrim Parameters
    // ========================================================
    public static final float METRO_SCRIM_DARKNESS = 0.72f; // Exact 0.72 dark scrim
    public static final int PANORAMA_TRANSITION_MS = 240;
    public static final int TAB_LEFT_ANCHOR_PX = 32; // Prevents left-edge clipping

    // ========================================================
    // 3. 3D Cover Flow Physics & Interaction Geometry
    // ========================================================
    public static final float COVERFLOW_STIFFNESS = 0.20f;
    public static final float COVERFLOW_VELOCITY_DAMPING = 0.78f;
    public static final float COVERFLOW_CRITICAL_DAMPING = 0.50f;
    public static final float COVERFLOW_SNAP_DISTANCE_EPSILON = 0.005f;
    public static final float COVERFLOW_SNAP_VELOCITY_EPSILON = 0.005f;
    public static final float COVERFLOW_CLICK_VS_DRAG_THRESHOLD_PX = 6.0f;
    public static final float COVERFLOW_DRAG_SCALE_PX_PER_ALBUM = 110.0f;

    // Cover Flow Transforms (Center Album)
    public static final int COVER_CENTER_SIZE_PX = 310;
    public static final float COVER_CENTER_SCALE = 1.0f;
    public static final float COVER_CENTER_ROTATE_Y_DEG = 0.0f;
    public static final float COVER_CENTER_TRANSLATE_Z_PX = 135.0f;
    public static final int COVER_CENTER_Z_INDEX = 100;

    // Cover Flow Transforms (Flank 1)
    public static final float COVER_FLANK1_TRANSLATE_X_PX = 145.0f;
    public static final float COVER_FLANK1_ROTATE_Y_DEG = 66.0f;
    public static final float COVER_FLANK1_SCALE = 0.88f;
    public static final int COVER_FLANK1_Z_INDEX = 90;

    // ========================================================
    // 4. Now Playing Action Bar, Scrubber & Geometry
    // ========================================================
    public static final int NOW_PLAYING_ARTWORK_SIZE_PX = 320;
    public static final int SCRUBBER_HIT_AREA_HEIGHT_PX = 32;
    public static final int SCRUBBER_THUMB_RADIUS_IDLE_PX = 6;  // 12px diameter
    public static final int SCRUBBER_THUMB_RADIUS_ACTIVE_PX = 8; // 16px diameter

    // ========================================================
    // 5. Synced Lyrics (Sweep-to-Settle Wave)
    // ========================================================
    public static final long LYRIC_SWEEP_DURATION_MS = 750L;
    public static final float LYRIC_WAVE_AMPLITUDE_Y_PX = 4.5f;
    public static final float LYRIC_WAVE_TILT_DEG = 1.4f;
    public static final float LYRIC_DECAY_POWER = 2.2f;

    // ========================================================
    // 6. QWERTY Dial Hardware Engine Constants
    // ========================================================
    public static final char[] QWERTY_RING_KEYS = new char[] {
            'y', 'u', 'j', 'n', 'b', 'v', 'c', 'f', 'r', 't'
    };
    public static final long ROTARY_SLOW_PACE_DT_MS = 180L;
    public static final long ROTARY_RAPID_PACE_DT_MS = 100L;
    public static final float COVERFLOW_ROTARY_INITIAL_KICK = 0.28f;

    // ========================================================
    // 7. Typography (Bundled in assets/fonts/)
    // ========================================================
    public static final String FONT_DISPLAY_PATH = "fonts/Fredoka-Bold.ttf";
    public static final String FONT_DISPLAY_REGULAR_PATH = "fonts/Fredoka-SemiBold.ttf";
    public static final String FONT_BODY_PATH = "fonts/Rubik-Regular.ttf";
    public static final String FONT_BODY_MEDIUM_PATH = "fonts/Rubik-Medium.ttf";
    public static final String FONT_BODY_BOLD_PATH = "fonts/Rubik-Bold.ttf";

    // ========================================================
    // 8. Colors (ARGB 32-bit Integers)
    // ========================================================
    public static final int COLOR_ACCENT_CYAN = 0xFF00F0FF;
    public static final int COLOR_ACCENT_MAGENTA = 0xFFFF0055;
    public static final int COLOR_BACKGROUND_BLACK = 0xFF000000;
    public static final int COLOR_CARD_BACKGROUND = 0xFF121820;
    public static final int COLOR_TEXT_PRIMARY = 0xFFFFFFFF;
    public static final int COLOR_TEXT_MUTED = 0x88FFFFFF;
    public static final int COLOR_SCRIM = 0xB8000000; // ~0.72 alpha black

    // ========================================================
    // 9. Standardized Universal EdiSound Support & QRIS
    // ========================================================
    public static final String SUPPORT_URL_SOCIABUZZ = "https://sociabuzz.com/irfanae";
    public static final String SUPPORT_QRIS_ASSET_NAME = "qris-support.jpg";
    public static final int SUPPORT_QRIS_LIGHTBOX_MAX_SIZE_PX = 504; // 70% of 720px
    public static final float SUPPORT_QRIS_LIGHTBOX_RATIO = 0.70f;

    public static final String SUPPORT_STANDARDIZED_MESSAGE =
            "Thank you for using EdiSound! This project, along with all its interface themes, " +
            "is independently crafted with passion. If you'd like to support ongoing development " +
            "and future updates across EdiSound, you can leave a tip via SociaBuzz or scan the QRIS " +
            "code below. Every bit of support is deeply appreciated!";
}
