package com.edisound.player.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Small persistent user-playlist store for API 18 devices. */
public final class CustomPlaylistStore {
    private static final String PREFS = "edisound_custom_playlists";
    private static final String KEY_DATA = "playlists_v1";
    private final SharedPreferences preferences;

    public static final class Playlist {
        public final String id;
        public final String name;
        public final ArrayList<String> trackPaths;

        Playlist(String id, String name, ArrayList<String> paths) {
            this.id = id;
            this.name = name;
            this.trackPaths = paths;
        }
    }

    public CustomPlaylistStore(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public synchronized List<Playlist> getPlaylists() {
        ArrayList<Playlist> result = new ArrayList<Playlist>();
        JSONArray data = readArray();
        for (int i = 0; i < data.length(); i++) {
            JSONObject item = data.optJSONObject(i);
            if (item == null) continue;
            String id = item.optString("id", "");
            String name = item.optString("name", "").trim();
            if (id.length() == 0 || name.length() == 0) continue;
            JSONArray paths = item.optJSONArray("tracks");
            ArrayList<String> trackPaths = new ArrayList<String>();
            if (paths != null) {
                for (int p = 0; p < paths.length(); p++) {
                    String path = paths.optString(p, "");
                    if (path.length() > 0 && !trackPaths.contains(path)) trackPaths.add(path);
                }
            }
            result.add(new Playlist(id, name, trackPaths));
        }
        return result;
    }

    public synchronized Playlist createPlaylist(String name) {
        if (name == null || name.trim().length() == 0) return null;
        String cleanName = name.trim();
        JSONArray data = readArray();
        for (int i = 0; i < data.length(); i++) {
            JSONObject existing = data.optJSONObject(i);
            if (existing != null && cleanName.equalsIgnoreCase(existing.optString("name", ""))) return null;
        }
        String id = String.valueOf(System.currentTimeMillis()) + "_" + data.length();
        try {
            JSONObject item = new JSONObject();
            item.put("id", id);
            item.put("name", cleanName);
            item.put("tracks", new JSONArray());
            data.put(item);
            return persist(data) ? new Playlist(id, cleanName, new ArrayList<String>()) : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    public synchronized boolean addTrack(String playlistId, String path) {
        if (playlistId == null || path == null || path.length() == 0) return false;
        JSONArray data = readArray();
        for (int i = 0; i < data.length(); i++) {
            JSONObject item = data.optJSONObject(i);
            if (item == null || !playlistId.equals(item.optString("id", ""))) continue;
            JSONArray paths = item.optJSONArray("tracks");
            if (paths == null) paths = new JSONArray();
            for (int p = 0; p < paths.length(); p++) if (path.equals(paths.optString(p))) return false;
            paths.put(path);
            try {
                item.put("tracks", paths);
                data.put(i, item);
                return persist(data);
            } catch (Exception ignored) {
                return false;
            }
        }
        return false;
    }

    public synchronized boolean removeTrack(String playlistId, String path) {
        if (playlistId == null || path == null) return false;
        JSONArray data = readArray();
        for (int i = 0; i < data.length(); i++) {
            JSONObject item = data.optJSONObject(i);
            if (item == null || !playlistId.equals(item.optString("id", ""))) continue;
            JSONArray paths = item.optJSONArray("tracks");
            if (paths == null) return false;
            JSONArray kept = new JSONArray();
            boolean removed = false;
            for (int p = 0; p < paths.length(); p++) {
                String existing = paths.optString(p);
                if (path.equals(existing)) removed = true;
                else kept.put(existing);
            }
            if (!removed) return false;
            try {
                item.put("tracks", kept);
                data.put(i, item);
                return persist(data);
            } catch (Exception ignored) {
                return false;
            }
        }
        return false;
    }

    public synchronized boolean deletePlaylist(String playlistId) {
        if (playlistId == null) return false;
        JSONArray source = readArray();
        JSONArray kept = new JSONArray();
        boolean removed = false;
        for (int i = 0; i < source.length(); i++) {
            JSONObject item = source.optJSONObject(i);
            if (item == null) continue;
            if (playlistId.equals(item.optString("id", ""))) removed = true;
            else kept.put(item);
        }
        return removed && persist(kept);
    }

    private JSONArray readArray() {
        try {
            String raw = preferences.getString(KEY_DATA, "[]");
            return new JSONArray(raw == null ? "[]" : raw);
        } catch (Exception ignored) {
            return new JSONArray();
        }
    }

    private boolean persist(JSONArray data) {
        return preferences.edit().putString(KEY_DATA, data.toString()).commit();
    }
}
