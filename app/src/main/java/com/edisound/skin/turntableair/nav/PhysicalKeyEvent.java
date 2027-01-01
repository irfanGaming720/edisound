package com.edisound.skin.turntableair.nav;

/**
 * Event penekanan tombol fisik (Physical Keyboard Key Event).
 * Merepresentasikan tombol fisik pada BlackBerry Q10, keyboard USB/Bluetooth, dan emulator.
 * Kompatibel dengan Java 7 murni.
 */
public class PhysicalKeyEvent {

    public static final String KEY_BACKSPACE = "Backspace";
    public static final String KEY_ESCAPE = "Escape";
    public static final String KEY_SPACE = " ";
    public static final String KEY_ENTER = "Enter";
    public static final String KEY_N = "n";
    public static final String KEY_P = "p";
    public static final String KEY_M = "m";
    public static final String KEY_L = "l";
    public static final String KEY_S = "s";

    private final String keyName;
    private final char keyChar;
    private final boolean ctrlKey;
    private final boolean altKey;
    private final boolean metaKey;
    private final boolean shiftKey;

    public PhysicalKeyEvent(String keyName) {
        this(keyName, '\0', false, false, false, false);
    }

    public PhysicalKeyEvent(String keyName, char keyChar, boolean ctrlKey, boolean altKey, boolean metaKey, boolean shiftKey) {
        this.keyName = (keyName != null) ? keyName : "";
        this.keyChar = keyChar;
        this.ctrlKey = ctrlKey;
        this.altKey = altKey;
        this.metaKey = metaKey;
        this.shiftKey = shiftKey;
    }

    public String getKeyName() {
        return keyName;
    }

    public char getKeyChar() {
        return keyChar;
    }

    public boolean isCtrlKey() {
        return ctrlKey;
    }

    public boolean isAltKey() {
        return altKey;
    }

    public boolean isMetaKey() {
        return metaKey;
    }

    public boolean isShiftKey() {
        return shiftKey;
    }

    public boolean hasModifiers() {
        return ctrlKey || altKey || metaKey;
    }

    public boolean isKey(String expectedKey) {
        if (expectedKey == null) return false;
        return keyName.equalsIgnoreCase(expectedKey);
    }
}
