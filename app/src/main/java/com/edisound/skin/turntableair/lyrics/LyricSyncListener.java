package com.edisound.skin.turntableair.lyrics;

import com.edisound.skin.turntableair.model.LyricLine;

/**
 * Listener untuk memantau perubahan baris lirik aktif dan gelombang iluminasi progress.
 * Kompatibel dengan Java 7 murni.
 */
public interface LyricSyncListener {
    void onLineChanged(int lineIndex, LyricLine activeLine);
    void onProgressUpdate(int lineIndex, double progress, CharacterRippleState[] characterRipples);
}
