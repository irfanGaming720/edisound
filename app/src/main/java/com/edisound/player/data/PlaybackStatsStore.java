package com.edisound.player.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.SQLException;
import android.util.Log;

import com.edisound.player.model.Track;

import java.util.ArrayList;
import java.util.List;

/** Small shared persistence layer for favorite state and play ranking. */
public final class PlaybackStatsStore extends SQLiteOpenHelper {
    private static final String DB_NAME = "edisound_playback.db";
    private static final int DB_VERSION = 2;
    public PlaybackStatsStore(Context context) { super(context.getApplicationContext(), DB_NAME, null, DB_VERSION); }

    @Override public void onCreate(SQLiteDatabase db) {
        ensureSchema(db);
    }
    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) { ensureSchema(db); }

    private void ensureSchema(SQLiteDatabase db) {
        try {
            db.execSQL("CREATE TABLE IF NOT EXISTS track_stats (path TEXT PRIMARY KEY, favorite INTEGER NOT NULL DEFAULT 0, play_count INTEGER NOT NULL DEFAULT 0, last_played INTEGER NOT NULL DEFAULT 0)");
            db.execSQL("CREATE TABLE IF NOT EXISTS favorites (song_id TEXT PRIMARY KEY, added_at INTEGER NOT NULL DEFAULT 0)");
            db.execSQL("CREATE INDEX IF NOT EXISTS track_stats_favorite_idx ON track_stats(favorite, last_played DESC)");
            db.execSQL("CREATE INDEX IF NOT EXISTS track_stats_play_count_idx ON track_stats(play_count DESC, last_played DESC)");
            db.execSQL("INSERT OR IGNORE INTO favorites(song_id, added_at) SELECT path, last_played FROM track_stats WHERE favorite=1");
        } catch (SQLException error) {
            Log.e("PlaybackStatsStore", "Could not initialize playback statistics schema", error);
        }
    }

    public synchronized boolean isFavorite(String path) {
        if (path == null) return false;
        Cursor c = null;
        try { c = getReadableDatabase().query("favorites", new String[]{"song_id"}, "song_id=?", new String[]{path}, null, null, null); return c.moveToFirst(); }
        catch (RuntimeException error) { Log.w("PlaybackStatsStore", "Favorite lookup unavailable", error); return false; }
        finally { if (c != null) c.close(); }
    }
    public synchronized boolean toggleFavorite(String path) {
        if (path == null) return false;
        try {
            SQLiteDatabase db = getWritableDatabase();
            boolean next = !isFavorite(path);
            if (next) {
                ContentValues favorite = new ContentValues(); favorite.put("song_id", path); favorite.put("added_at", System.currentTimeMillis());
                db.insertWithOnConflict("favorites", null, favorite, SQLiteDatabase.CONFLICT_REPLACE);
                ContentValues stats = new ContentValues(); stats.put("favorite", 1); stats.put("last_played", System.currentTimeMillis());
                db.insertWithOnConflict("track_stats", null, mergePath(stats, path), SQLiteDatabase.CONFLICT_IGNORE);
                db.update("track_stats", stats, "path=?", new String[]{path});
            } else {
                db.delete("favorites", "song_id=?", new String[]{path});
                ContentValues stats = new ContentValues(); stats.put("favorite", 0);
                db.update("track_stats", stats, "path=?", new String[]{path});
            }
            return next;
        } catch (RuntimeException error) { Log.e("PlaybackStatsStore", "Could not update favorite", error); return false; }
    }
    public synchronized void recordPlay(String path) {
        if (path == null) return;
        try {
            SQLiteDatabase db = getWritableDatabase();
            ContentValues values = new ContentValues(); values.put("path", path); values.put("play_count", 0); values.put("last_played", System.currentTimeMillis());
            db.insertWithOnConflict("track_stats", null, values, SQLiteDatabase.CONFLICT_IGNORE);
            db.execSQL("UPDATE track_stats SET play_count=play_count+1, last_played=? WHERE path=?", new Object[]{System.currentTimeMillis(), path});
        } catch (RuntimeException error) { Log.e("PlaybackStatsStore", "Could not record play", error); }
    }
    public synchronized List<Track> orderedTracks(List<Track> all, boolean favoritesOnly, int limit) {
        ArrayList<Track> result = new ArrayList<Track>();
        if (all == null || all.isEmpty()) return result;
        Cursor c = null;
        try {
            if (favoritesOnly) c = getReadableDatabase().query("favorites", new String[]{"song_id"}, null, null, null, null, "added_at DESC", limit > 0 ? String.valueOf(limit) : null);
            else c = getReadableDatabase().query("track_stats", new String[]{"path"}, "play_count>0", null, null, null, "play_count DESC, last_played DESC", limit > 0 ? String.valueOf(limit) : null);
            while (c.moveToNext()) {
                String path = c.getString(0);
                for (Track track : all) if (track != null && path.equals(track.getPath())) { result.add(track); break; }
            }
        } catch (RuntimeException error) { Log.w("PlaybackStatsStore", "Statistics unavailable", error); }
        finally { if (c != null) c.close(); }
        return result;
    }

    private ContentValues mergePath(ContentValues values, String path) { values.put("path", path); return values; }
}
