package com.edisound.skin.turntableair.settings;

/**
 * Model data representasi pintasan keyboard fisik (BlackBerry Q10 / Desktop).
 * Kompatibel dengan Java 7 murni.
 */
public class KeyboardShortcut {

    private final String key;
    private final String action;
    private final String description;

    public KeyboardShortcut(String key, String action, String description) {
        this.key = key;
        this.action = action;
        this.description = description;
    }

    public String getKey() {
        return key;
    }

    public String getAction() {
        return action;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return "[" + key + "] " + action + " - " + description;
    }
}
