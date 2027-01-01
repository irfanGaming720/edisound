package com.edisound.skin.turntableair.input;

import com.edisound.skin.turntableair.model.Track;

/**
 * Listener callback yang dipicu oleh TrackClickDetector saat pengguna
 * melakukan tap tunggal (single-tap) atau tap ganda (double-tap < 450ms).
 * Kompatibel dengan Java 7 murni.
 */
public interface TrackClickListener {

    /** Dipicu ketika track harus diputar di background */
    void onTrackPlay(Track track, int index);

    /** Dipicu ketika layar penuh Now Playing / Turntable Vinyl harus dibuka */
    void onOpenNowPlaying(Track track, int index);

    /** Dipicu ketika item track terpilih (selection / highlight bar) */
    void onTrackSelected(Track track, int index);
}
