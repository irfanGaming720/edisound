package com.edisound.player.utils;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import com.edisound.player.R;
import com.edisound.player.data.MusicScanner;

/**
 * Utility helper for managing app theme, player skin and Retro Deck accent preferences.
 */
public class ThemeUtils {

    public static final String KEY_THEME = "pref_theme";
    public static final String THEME_DARK = "dark";
    public static final String THEME_LIGHT = "light";

    public static final String KEY_PLAYER_MODE = "pref_player_mode";
    public static final String KEY_PLAYER_MODE_ALT = "player_mode";
    public static final String MODE_DEFAULT = "default";
    public static final String MODE_RETRO = "retro_deck";

    public static final String KEY_RETRO_ACCENT = "pref_retro_deck_accent";
    public static final String KEY_RETRO_SECONDARY_ACCENT = "pref_retro_deck_secondary_accent";

    public static final String[] RETRO_TERMINAL_HEX = {
            "#0037DA", "#3A96DD", "#13A10E", "#C19C00", "#881798", "#C50F1F",
            "#3B78FF", "#61D6D6", "#16C60C", "#F9F1A5", "#B4009E", "#E74856"
    };
    public static final String[] RETRO_TERMINAL_LABELS = {
            "Blue", "Cyan", "Green", "Yellow", "Purple", "Red",
            "Bright Blue", "Bright Cyan", "Bright Green", "Bright Yellow", "Bright Purple", "Bright Red"
    };

    public static final String DEFAULT_RETRO_PRIMARY = "#16C60C";
    public static final String DEFAULT_RETRO_SECONDARY = "#61D6D6";

    public static final String ACCENT_EMERALD = "#16C60C";
    public static final String ACCENT_AMBER = "#C19C00";
    public static final String ACCENT_CYAN = "#61D6D6";
    public static final String ACCENT_RED = "#E74856";
    public static final String ACCENT_WHITE = "#F2F2F2";

    public static final String KEY_PLAYER_SKIN = "pref_player_skin";
    public static final String KEY_SKINS_UNLOCKED = "pref_first_full_scan_unlocked";
    public static final String KEY_PENDING_OPEN_SKINS = "pref_pending_open_skins";
    public static final String KEY_HAS_SELECTED_INITIAL_SKIN = "has_selected_initial_skin";
    public static final String SKIN_DEFAULT = "edisound_default";
    public static final String SKIN_TURNTABLE_AIR = "turntable_air";
    public static final String SKIN_ZUNE_3D = "zune_3d";

    public static boolean isSkinsUnlocked(Context context) {
        return context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_SKINS_UNLOCKED, false);
    }

    public static void setSkinsUnlocked(Context context, boolean unlocked) {
        context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_SKINS_UNLOCKED, unlocked).commit();
    }

    public static void applyTheme(Activity activity) {
        String theme = getTheme(activity);
        if (THEME_LIGHT.equals(theme)) {
            activity.setTheme(R.style.Theme_EdiSound_Light);
        } else {
            activity.setTheme(R.style.Theme_EdiSound_Dark);
        }
    }

    public static String getTheme(Context context) {
        SharedPreferences sp = context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE);
        return sp.getString(KEY_THEME, THEME_DARK);
    }

    public static void setTheme(Context context, String theme) {
        SharedPreferences sp = context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE);
        sp.edit().putString(KEY_THEME, theme).commit();
    }

    public static String getPlayerMode(Context context) {
        return isRetroMode(context) ? MODE_RETRO : MODE_DEFAULT;
    }

    public static void setPlayerMode(Context context, String mode) {
        SharedPreferences sp = context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE);
        String val = ("retro".equalsIgnoreCase(mode) || "retro_deck".equalsIgnoreCase(mode)) ? MODE_RETRO : MODE_DEFAULT;
        sp.edit()
                .putString(KEY_PLAYER_MODE, val)
                .putString(KEY_PLAYER_MODE_ALT, val)
                .commit();
    }

    public static boolean isRetroMode(Context context) {
        SharedPreferences sp = context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE);
        String mode = sp.getString(KEY_PLAYER_MODE_ALT, null);
        if (mode == null) {
            mode = sp.getString(KEY_PLAYER_MODE, MODE_DEFAULT);
        }
        return "retro".equalsIgnoreCase(mode) || "retro_deck".equalsIgnoreCase(mode);
    }

    public static void setRetroMode(Context context, boolean isRetro) {
        setPlayerMode(context, isRetro ? MODE_RETRO : MODE_DEFAULT);
    }

    public static String getRetroAccent(Context context) {
        SharedPreferences preferences = context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE);
        return normalizeRetroTerminalColor(preferences.getString(KEY_RETRO_ACCENT, DEFAULT_RETRO_PRIMARY), DEFAULT_RETRO_PRIMARY);
    }

    public static void setRetroAccent(Context context, String hexColor) {
        String normalized = normalizeRetroTerminalColor(hexColor, DEFAULT_RETRO_PRIMARY);
        context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_RETRO_ACCENT, normalized).commit();
    }

    public static int getRetroAccentColor(Context context) {
        return android.graphics.Color.parseColor(getRetroAccent(context));
    }

    public static int getRetroAccentDimColor(Context context) {
        int color = getRetroAccentColor(context);
        return android.graphics.Color.argb(160,
                android.graphics.Color.red(color),
                android.graphics.Color.green(color),
                android.graphics.Color.blue(color));
    }

    public static String getRetroAccentLabel(Context context) {
        return getTerminalLabelForHex(getRetroAccent(context));
    }

    public static String getRetroSecondaryAccent(Context context) {
        SharedPreferences preferences = context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE);
        return normalizeRetroTerminalColor(
                preferences.getString(KEY_RETRO_SECONDARY_ACCENT, DEFAULT_RETRO_SECONDARY),
                DEFAULT_RETRO_SECONDARY);
    }

    public static void setRetroSecondaryAccent(Context context, String hexColor) {
        String normalized = normalizeRetroTerminalColor(hexColor, DEFAULT_RETRO_SECONDARY);
        context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_RETRO_SECONDARY_ACCENT, normalized).commit();
    }

    public static int getRetroSecondaryAccentColor(Context context) {
        return android.graphics.Color.parseColor(getRetroSecondaryAccent(context));
    }

    public static int getRetroSecondaryAccentDimColor(Context context) {
        int color = getRetroSecondaryAccentColor(context);
        return android.graphics.Color.argb(175,
                android.graphics.Color.red(color),
                android.graphics.Color.green(color),
                android.graphics.Color.blue(color));
    }

    public static int getRetroSecondaryAccentFillColor(Context context) {
        int color = getRetroSecondaryAccentColor(context);
        return android.graphics.Color.argb(58,
                android.graphics.Color.red(color),
                android.graphics.Color.green(color),
                android.graphics.Color.blue(color));
    }

    public static String getRetroSecondaryAccentLabel(Context context) {
        return getTerminalLabelForHex(getRetroSecondaryAccent(context));
    }

    private static String getTerminalLabelForHex(String hex) {
        for (int i = 0; i < RETRO_TERMINAL_HEX.length; i++) {
            if (RETRO_TERMINAL_HEX[i].equals(hex)) {
                return RETRO_TERMINAL_LABELS[i];
            }
        }
        return RETRO_TERMINAL_LABELS[8];
    }

    private static String normalizeRetroTerminalColor(String value, String fallback) {
        if (value == null) return fallback;
        if ("emerald".equalsIgnoreCase(value) || "#74D78A".equalsIgnoreCase(value)
                || "#50FA7B".equalsIgnoreCase(value) || "#33FF33".equalsIgnoreCase(value)
                || "#A8FF00".equalsIgnoreCase(value) || "#8AE234".equalsIgnoreCase(value)
                || "#4E9A06".equalsIgnoreCase(value) || "#6EE7B7".equalsIgnoreCase(value)
                || "#8FBCBB".equalsIgnoreCase(value)) return "#16C60C";
        if ("amber".equalsIgnoreCase(value) || "#FFB000".equalsIgnoreCase(value)
                || "#FE8019".equalsIgnoreCase(value) || "#C4A000".equalsIgnoreCase(value)
                || "#EBCB8B".equalsIgnoreCase(value)) return "#C19C00";
        if ("#FCE94F".equalsIgnoreCase(value) || "#FFE600".equalsIgnoreCase(value)
                || "#FABD2F".equalsIgnoreCase(value)) return "#F9F1A5";
        if ("cyan".equalsIgnoreCase(value) || "#00E5FF".equalsIgnoreCase(value)
                || "#88C0D0".equalsIgnoreCase(value) || "#66FFCC".equalsIgnoreCase(value)
                || "#34E2E2".equalsIgnoreCase(value) || "#33B5E5".equalsIgnoreCase(value)
                || "#2AA198".equalsIgnoreCase(value) || "#06989A".equalsIgnoreCase(value)) return "#61D6D6";
        if ("red".equalsIgnoreCase(value) || "#FF4D4D".equalsIgnoreCase(value)
                || "#FB4934".equalsIgnoreCase(value) || "#EF2929".equalsIgnoreCase(value)
                || "#BF616A".equalsIgnoreCase(value)) return "#E74856";
        if ("#CC0000".equalsIgnoreCase(value)) return "#C50F1F";
        if ("#FF6B8B".equalsIgnoreCase(value) || "#FF33CC".equalsIgnoreCase(value)
                || "#FF79C6".equalsIgnoreCase(value) || "#75507B".equalsIgnoreCase(value)
                || "#B48EAD".equalsIgnoreCase(value)) return "#B4009E";
        if ("#BD93F9".equalsIgnoreCase(value) || "#B366FF".equalsIgnoreCase(value)
                || "#6C71C4".equalsIgnoreCase(value)) return "#881798";
        if ("#3D8BFF".equalsIgnoreCase(value) || "#268BD2".equalsIgnoreCase(value)
                || "#3465A4".equalsIgnoreCase(value) || "#729FCF".equalsIgnoreCase(value)
                || "#1793D1".equalsIgnoreCase(value) || "#4C7899".equalsIgnoreCase(value)) return "#3B78FF";
        if ("white".equalsIgnoreCase(value) || "#E0E0E0".equalsIgnoreCase(value)
                || "#D8DEE9".equalsIgnoreCase(value) || "#D3D7CF".equalsIgnoreCase(value)
                || "#ECEFF4".equalsIgnoreCase(value) || "#A3BECE".equalsIgnoreCase(value)) return "#3A96DD";
        String normalized = value.toUpperCase(java.util.Locale.US);
        return isValidAccent(normalized) ? normalized : fallback;
    }

    private static boolean isValidAccent(String accent) {
        for (int i = 0; i < RETRO_TERMINAL_HEX.length; i++) {
            if (RETRO_TERMINAL_HEX[i].equals(accent)) return true;
        }
        return false;
    }

    public static String getPlayerSkin(Context context) {
        if (!isSkinsUnlocked(context)) {
            return SKIN_DEFAULT;
        }
        String skin = context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE)
                .getString(KEY_PLAYER_SKIN, SKIN_DEFAULT);
        if (SKIN_TURNTABLE_AIR.equals(skin) || SKIN_ZUNE_3D.equals(skin)) return skin;
        return SKIN_DEFAULT;
    }

    public static void setPlayerSkin(Context context, String skin) {
        if (!SKIN_DEFAULT.equals(skin) && !SKIN_TURNTABLE_AIR.equals(skin)
                && !SKIN_ZUNE_3D.equals(skin)) return;
        context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_PLAYER_SKIN, skin).commit();
    }

    public static void setPendingOpenSkinsMenu(Context context, boolean pending) {
        context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_PENDING_OPEN_SKINS, pending).commit();
    }

    public static boolean consumePendingOpenSkinsMenu(Context context) {
        SharedPreferences sp = context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE);
        boolean pending = sp.getBoolean(KEY_PENDING_OPEN_SKINS, false);
        if (pending) {
            sp.edit().putBoolean(KEY_PENDING_OPEN_SKINS, false).commit();
        }
        return pending;
    }

    public static boolean hasSelectedInitialSkin(Context context) {
        return context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_HAS_SELECTED_INITIAL_SKIN, false);
    }

    public static void setHasSelectedInitialSkin(Context context, boolean selected) {
        context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_HAS_SELECTED_INITIAL_SKIN, selected).commit();
    }
}
