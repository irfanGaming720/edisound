package com.edisound.player.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.edisound.player.model.Track;

import java.io.File;
import java.util.List;

/** Persistent metadata index used to avoid rereading unchanged audio tags. */
public final class MusicLibraryDatabase extends SQLiteOpenHelper {
    private static final String DB_NAME = "edisound_library.db";
    private static final int DB_VERSION = 2;
    private static final String TABLE = "tracks";

    public MusicLibraryDatabase(Context context) { super(context.getApplicationContext(), DB_NAME, null, DB_VERSION); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE tracks (path TEXT PRIMARY KEY, song_id INTEGER NOT NULL, title TEXT, artist TEXT, album TEXT, duration INTEGER NOT NULL DEFAULT 0, album_id INTEGER NOT NULL DEFAULT 0, last_modified INTEGER NOT NULL, file_size INTEGER NOT NULL, artwork_cache_path TEXT)");
        db.execSQL("CREATE INDEX tracks_song_id_idx ON tracks(song_id)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE tracks ADD COLUMN artwork_cache_path TEXT");
            } catch (Throwable ignored) {}
        }
    }

    public synchronized void clearArtworkCachePaths() {
        try {
            SQLiteDatabase db = getWritableDatabase();
            ContentValues values = new ContentValues();
            values.putNull("artwork_cache_path");
            db.update(TABLE, values, null, null);
        } catch (Throwable ignored) {}
    }

    /** Returns cached text metadata only when both file identity fields still match. */
    public synchronized Track getUnchangedTrack(File file) {
        if (file == null) return null;
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(TABLE, new String[]{"song_id", "title", "artist", "album", "duration", "album_id", "last_modified", "file_size", "artwork_cache_path"}, "path=?", new String[]{file.getAbsolutePath()}, null, null, null, "1");
        try {
            if (!c.moveToFirst() || c.getLong(6) != file.lastModified() || c.getLong(7) != file.length()) return null;
            Track t = new Track(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4), file.getAbsolutePath(), c.getLong(5));
            String cachedArt = c.getString(8);
            if (cachedArt != null && !cachedArt.isEmpty()) {
                File f = new File(cachedArt);
                if (f.isFile() && f.length() > 0) {
                    t.setArtworkCachePath(cachedArt);
                }
            }
            return t;
        } finally { c.close(); }
    }

    /** Batch transaction keeps the progressive scanner's database overhead low. */
    public synchronized void upsertTracks(List<Track> tracks) {
        if (tracks == null || tracks.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (Track track : tracks) {
                if (track == null || track.getPath() == null) continue;
                File file = new File(track.getPath());
                ContentValues values = new ContentValues();
                values.put("path", track.getPath());
                values.put("song_id", track.getId());
                values.put("title", track.getTitle());
                values.put("artist", track.getArtist());
                values.put("album", track.getAlbum());
                values.put("duration", track.getDuration());
                values.put("album_id", track.getAlbumId());
                values.put("last_modified", file.lastModified());
                values.put("file_size", file.length());
                if (track.getArtworkCachePath() != null) {
                    values.put("artwork_cache_path", track.getArtworkCachePath());
                } else {
                    values.putNull("artwork_cache_path");
                }
                db.insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE);
            }
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    /** Stable 64-bit path key for new entries, avoiding the old 32-bit hash collisions. */
    public static long stableIdForPath(String path) {
        long hash = 0xcbf29ce484222325L;
        if (path != null) {
            for (int i = 0; i < path.length(); i++) {
                hash ^= Character.toLowerCase(path.charAt(i));
                hash *= 0x100000001b3L;
            }
        }
        return hash;
    }
}
