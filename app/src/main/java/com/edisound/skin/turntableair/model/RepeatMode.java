package com.edisound.skin.turntableair.model;

/**
 * Mode pengulangan pemutaran audio (Loop).
 * Kompatibel dengan Java 7 murni.
 */
public enum RepeatMode {
    OFF,
    ALL,
    ONE;

    public RepeatMode next() {
        switch (this) {
            case OFF: return ALL;
            case ALL: return ONE;
            case ONE: return OFF;
            default: return OFF;
        }
    }
}
