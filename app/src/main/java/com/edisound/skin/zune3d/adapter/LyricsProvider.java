package com.edisound.skin.zune3d.adapter;

import com.edisound.skin.zune3d.model.LyricLine;

import java.util.List;

/**
 * Adapter interface for loading synchronized lyrics (from ID3/FLAC tags or sidecar .lrc files).
 * Compatible with pure Java 7.
 */
public interface LyricsProvider {

    interface LyricsCallback {
        void onLyricsLoaded(List<LyricLine> lyrics);
        void onLyricsUnavailable();
    }

    List<LyricLine> getLyrics(String albumId, int trackId);

    void getLyricsAsync(String albumId, int trackId, LyricsCallback callback);
}
