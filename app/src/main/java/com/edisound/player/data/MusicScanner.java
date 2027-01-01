package com.edisound.player.data;

import android.content.Context;

/**
 * Compatibility delegate preserving shared constants and utility calls while routing
 * all library & artwork scanning through UnifiedLibraryScanner.
 */
public class MusicScanner {
    public static final String PREF_NAME = UnifiedLibraryScanner.PREF_NAME;
    public static final String KEY_MUSIC_FOLDER = UnifiedLibraryScanner.KEY_MUSIC_FOLDER;
    public static final int BATCH_SIZE = UnifiedLibraryScanner.BATCH_SIZE;

    public static String getSavedMusicFolder(Context context) {
        return UnifiedLibraryScanner.getSavedMusicFolder(context);
    }

    public static void saveMusicFolder(Context context, String path) {
        UnifiedLibraryScanner.saveMusicFolder(context, path);
    }

    public static boolean isAudioFile(String name) {
        return UnifiedLibraryScanner.isAudioFile(name);
    }
}
