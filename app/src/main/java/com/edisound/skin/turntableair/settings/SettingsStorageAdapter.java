package com.edisound.skin.turntableair.settings;

/**
 * Antarmuka penyimpanan konfigurasi (Settings Storage Adapter).
 * Memisahkan logika pengaturan aplikasi dari framework target (misalnya SharedPreferences pada Android APK,
 * java.util.prefs.Preferences pada Desktop, atau Mock in-memory untuk unit testing).
 * Kompatibel dengan Java 7 murni.
 */
public interface SettingsStorageAdapter {

    String getString(String key, String defValue);

    void putString(String key, String value);

    int getInt(String key, int defValue);

    void putInt(String key, int value);

    float getFloat(String key, float defValue);

    void putFloat(String key, float value);

    boolean getBoolean(String key, boolean defValue);

    void putBoolean(String key, boolean value);

    float[] getFloatArray(String key, float[] defValue);

    void putFloatArray(String key, float[] values);

    boolean contains(String key);

    void remove(String key);

    void clear();

    /** Menyimpan perubahan (commit/apply ke disk) */
    void commit();
}
