package com.edisound.skin.turntableair.visualizer;

/**
 * Helper pemetaan frekuensi Hertz (Hz) ke nama pita spektrum audio (Bass, Mid Range, Upper Mid, Treble).
 * Diporting langsung dari getBand() & getBandName() di MarketVisualizer.tsx.
 * Kompatibel dengan Java 7 murni.
 */
public final class FrequencyBandHelper {

    private FrequencyBandHelper() {
        // Utility non-instantiable
    }

    public static String getBandName(float hz) {
        if (hz < 250.0f) {
            return "Bass";
        }
        if (hz < 2000.0f) {
            return "Mid Range";
        }
        if (hz < 6000.0f) {
            return "Upper Mid";
        }
        return "Treble";
    }
}
