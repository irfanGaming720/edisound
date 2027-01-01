package com.edisound.skin.turntableair.settings;

import java.util.HashMap;
import java.util.Map;

/**
 * Implementasi in-memory default dari SettingsStorageAdapter.
 * Cocok untuk pengujian unit, desktop fallback, atau sebagai wrapper sebelum diinjeksikan
 * ke Android SharedPreferences pada saat penyatuan APK.
 * Kompatibel dengan Java 7 murni.
 */
public class InMemorySettingsStorage implements SettingsStorageAdapter {

    private final Map<String, Object> storage = new HashMap<String, Object>();

    @Override
    public synchronized String getString(String key, String defValue) {
        Object val = storage.get(key);
        if (val instanceof String) {
            return (String) val;
        }
        return defValue;
    }

    @Override
    public synchronized void putString(String key, String value) {
        if (value == null) {
            storage.remove(key);
        } else {
            storage.put(key, value);
        }
    }

    @Override
    public synchronized int getInt(String key, int defValue) {
        Object val = storage.get(key);
        if (val instanceof Number) {
            return ((Number) val).intValue();
        } else if (val instanceof String) {
            try {
                return Integer.parseInt((String) val);
            } catch (NumberFormatException ignored) {}
        }
        return defValue;
    }

    @Override
    public synchronized void putInt(String key, int value) {
        storage.put(key, Integer.valueOf(value));
    }

    @Override
    public synchronized float getFloat(String key, float defValue) {
        Object val = storage.get(key);
        if (val instanceof Number) {
            return ((Number) val).floatValue();
        } else if (val instanceof String) {
            try {
                return Float.parseFloat((String) val);
            } catch (NumberFormatException ignored) {}
        }
        return defValue;
    }

    @Override
    public synchronized void putFloat(String key, float value) {
        storage.put(key, Float.valueOf(value));
    }

    @Override
    public synchronized boolean getBoolean(String key, boolean defValue) {
        Object val = storage.get(key);
        if (val instanceof Boolean) {
            return ((Boolean) val).booleanValue();
        } else if (val instanceof String) {
            return Boolean.parseBoolean((String) val);
        }
        return defValue;
    }

    @Override
    public synchronized void putBoolean(String key, boolean value) {
        storage.put(key, Boolean.valueOf(value));
    }

    @Override
    public synchronized float[] getFloatArray(String key, float[] defValue) {
        Object val = storage.get(key);
        if (val instanceof float[]) {
            float[] src = (float[]) val;
            float[] copy = new float[src.length];
            System.arraycopy(src, 0, copy, 0, src.length);
            return copy;
        } else if (val instanceof String) {
            // Parse JSON/CSV format: "[ -1.0, 0.0, 4.5, 5.0, 2.0 ]"
            String s = ((String) val).trim();
            if (s.startsWith("[") && s.endsWith("]")) {
                s = s.substring(1, s.length() - 1);
            }
            if (s.trim().isEmpty()) {
                return defValue;
            }
            String[] parts = s.split(",");
            float[] res = new float[parts.length];
            try {
                for (int i = 0; i < parts.length; i++) {
                    res[i] = Float.parseFloat(parts[i].trim());
                }
                return res;
            } catch (NumberFormatException ignored) {}
        }
        return defValue;
    }

    @Override
    public synchronized void putFloatArray(String key, float[] values) {
        if (values == null) {
            storage.remove(key);
        } else {
            float[] copy = new float[values.length];
            System.arraycopy(values, 0, copy, 0, values.length);
            storage.put(key, copy);
        }
    }

    @Override
    public synchronized boolean contains(String key) {
        return storage.containsKey(key);
    }

    @Override
    public synchronized void remove(String key) {
        storage.remove(key);
    }

    @Override
    public synchronized void clear() {
        storage.clear();
    }

    @Override
    public void commit() {
        // No-op untuk in-memory storage
    }
}
