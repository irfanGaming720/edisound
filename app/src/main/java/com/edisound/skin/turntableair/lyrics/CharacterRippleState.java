package com.edisound.skin.turntableair.lyrics;

/**
 * State visual per-karakter hasil gelombang sweep & ripple lirik.
 * Menyimpan offset vertikal yOffset (±1.8px) dan warna RGB interpolasi kontras tinggi.
 * Kompatibel dengan Java 7 murni.
 */
public class CharacterRippleState {

    public static final int COLOR_ACTIVE_RGB = 0xFF0F172A; // #0F172A (Slate 900)
    public static final int COLOR_MUTED_RGB  = 0xFF94A3B8; // #94A3B8 (Slate 400)

    private final char character;
    private final int charIndex;
    private final double yOffset; // Max ±1.8px
    private final int red;
    private final int green;
    private final int blue;
    private final boolean fullyIlluminated;

    public CharacterRippleState(char character, int charIndex, double yOffset, int red, int green, int blue, boolean fullyIlluminated) {
        this.character = character;
        this.charIndex = charIndex;
        this.yOffset = yOffset;
        this.red = Math.max(0, Math.min(255, red));
        this.green = Math.max(0, Math.min(255, green));
        this.blue = Math.max(0, Math.min(255, blue));
        this.fullyIlluminated = fullyIlluminated;
    }

    public char getCharacter() {
        return character;
    }

    public int getCharIndex() {
        return charIndex;
    }

    public double getYOffset() {
        return yOffset;
    }

    public int getRed() {
        return red;
    }

    public int getGreen() {
        return green;
    }

    public int getBlue() {
        return blue;
    }

    public int getRgbHex() {
        return 0xFF000000 | (red << 16) | (green << 8) | blue;
    }

    public boolean isFullyIlluminated() {
        return fullyIlluminated;
    }

    @Override
    public String toString() {
        return "'" + character + "'[y=" + String.format("%.2f", yOffset) + "px, rgb(" + red + "," + green + "," + blue + ")]";
    }
}
