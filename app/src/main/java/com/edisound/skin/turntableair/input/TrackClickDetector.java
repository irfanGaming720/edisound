package com.edisound.skin.turntableair.input;

import com.edisound.skin.turntableair.bridge.EdiSoundSkinBridge;
import com.edisound.skin.turntableair.model.Track;
import com.edisound.skin.turntableair.nav.NavigationState;

import java.util.Timer;
import java.util.TimerTask;

/**
 * Detektor interaksi klik / sentuhan pada item track lagu (MenuLayoutList & MenuLayoutCards).
 * Mengimplementasikan pemisahan aksi:
 * - Single-tap pada lagu baru -> memulai pemutaran audio di background tanpa membuka layar penuh.
 * - Double-tap dalam jendela waktu < 450ms pada lagu yang sama -> membuka layar penuh Now Playing / Turntable Vinyl.
 * - Tap pada lagu yang memang sedang aktif (wasAlreadyCurrent) -> langsung membuka layar penuh Now Playing.
 * - Tap cepat pada dua ID lagu yang berbeda -> mereset jendela double-tap untuk mencegah false trigger.
 * - Pembersihan timer / pending callback saat unmount / reset / dispose.
 * 
 * Kompatibel dengan Java 7 murni.
 */
public class TrackClickDetector {

    public static final long DEFAULT_DOUBLE_TAP_THRESHOLD_MS = 450;

    private long doubleTapThresholdMs = DEFAULT_DOUBLE_TAP_THRESHOLD_MS;
    private String lastTrackId = null;
    private long lastClickTime = 0;
    private int lastIndex = -1;

    private String currentPlayingTrackId = null;

    private final EdiSoundSkinBridge bridge;
    private final NavigationState navState;
    private TrackClickListener listener;

    // Timer opsional untuk mode debounced single-tap
    private Timer debounceTimer;
    private TimerTask pendingDebounceTask;
    private boolean debouncedMode = false;

    public TrackClickDetector() {
        this(null, null, null);
    }

    public TrackClickDetector(EdiSoundSkinBridge bridge, NavigationState navState) {
        this(bridge, navState, null);
    }

    public TrackClickDetector(EdiSoundSkinBridge bridge, NavigationState navState, TrackClickListener listener) {
        this.bridge = bridge;
        this.navState = navState;
        this.listener = listener;
    }

    public void setListener(TrackClickListener listener) {
        this.listener = listener;
    }

    public long getDoubleTapThresholdMs() {
        return doubleTapThresholdMs;
    }

    public void setDoubleTapThresholdMs(long thresholdMs) {
        this.doubleTapThresholdMs = Math.max(100, thresholdMs);
    }

    public boolean isDebouncedMode() {
        return debouncedMode;
    }

    public void setDebouncedMode(boolean debounced) {
        this.debouncedMode = debounced;
        if (debounced && debounceTimer == null) {
            debounceTimer = new Timer("TrackClickDetector-Timer", true);
        } else if (!debounced) {
            cancelPending();
        }
    }

    public String getCurrentPlayingTrackId() {
        if (bridge != null && bridge.getCurrentTrack() != null) {
            return bridge.getCurrentTrack().getId();
        }
        return currentPlayingTrackId;
    }

    public void setCurrentPlayingTrackId(String trackId) {
        this.currentPlayingTrackId = trackId;
    }

    /**
     * Memproses event klik / tap pada track dengan timestamp saat ini (System.currentTimeMillis()).
     */
    public TrackClickResult onTrackClick(Track track, int index) {
        return onTrackClick(track, index, System.currentTimeMillis());
    }

    /**
     * Memproses event klik / tap pada track dengan custom timestamp (untuk pengujian & determinisme).
     */
    public synchronized TrackClickResult onTrackClick(final Track track, final int index, long now) {
        if (track == null) return null;

        // Batalkan tugas debounce yang tertunda jika ada klik baru masuk
        cancelPending();

        final String trackId = track.getId();
        final boolean isSameTrackAsLastClick = (lastTrackId != null && lastTrackId.equals(trackId));
        final long elapsed = now - lastClickTime;
        final boolean isDoubleTap = isSameTrackAsLastClick && (elapsed < doubleTapThresholdMs);

        final String activeCurrentId = getCurrentPlayingTrackId();
        final boolean wasAlreadyCurrent = (activeCurrentId != null && activeCurrentId.equals(trackId));

        // Perbarui riwayat klik terakhir
        this.lastTrackId = trackId;
        this.lastClickTime = now;
        this.lastIndex = index;

        boolean startedPlayback = false;
        boolean openedNowPlaying = false;

        // 1. Jika lagu belum menjadi track aktif, mulai pemutaran di background
        if (!wasAlreadyCurrent) {
            startedPlayback = true;
            this.currentPlayingTrackId = trackId;

            if (bridge != null) {
                bridge.playTrack(track);
            }
            if (listener != null) {
                listener.onTrackPlay(track, index);
            }
        }

        // 2. Jika merupakan double-tap (< 450ms) ATAU lagu tersebut memang sudah berputar sebelumnya
        if (isDoubleTap || wasAlreadyCurrent) {
            openedNowPlaying = true;

            if (navState != null) {
                navState.setPlayerDisplayMode("turntable");
                navState.setActiveView("player");
                navState.setIsPlayerOpen(true);
            }
            if (listener != null) {
                listener.onOpenNowPlaying(track, index);
            }
        }

        if (listener != null) {
            listener.onTrackSelected(track, index);
        }

        // 3. Jika mode debounced aktif dan bukan double tap / bukan already current,
        // jadwalkan timer fallback
        if (debouncedMode && !isDoubleTap && !wasAlreadyCurrent && debounceTimer != null) {
            scheduleDebouncedTask(track, index);
        }

        return new TrackClickResult(track, index, isDoubleTap, wasAlreadyCurrent,
                openedNowPlaying, startedPlayback, now);
    }

    /**
     * Menangani event eksplisit double-click (misal dari desktop mouse atau gesture detector).
     */
    public synchronized TrackClickResult onTrackDoubleClick(Track track, int index) {
        if (track == null) return null;
        cancelPending();

        long now = System.currentTimeMillis();
        String trackId = track.getId();
        String activeCurrentId = getCurrentPlayingTrackId();
        boolean wasAlreadyCurrent = (activeCurrentId != null && activeCurrentId.equals(trackId));

        boolean startedPlayback = false;
        if (!wasAlreadyCurrent) {
            startedPlayback = true;
            this.currentPlayingTrackId = trackId;
            if (bridge != null) {
                bridge.playTrack(track);
            }
            if (listener != null) {
                listener.onTrackPlay(track, index);
            }
        }

        if (navState != null) {
            navState.setPlayerDisplayMode("turntable");
            navState.setActiveView("player");
            navState.setIsPlayerOpen(true);
        }
        if (listener != null) {
            listener.onOpenNowPlaying(track, index);
            listener.onTrackSelected(track, index);
        }

        this.lastTrackId = trackId;
        this.lastClickTime = now;
        this.lastIndex = index;

        return new TrackClickResult(track, index, true, wasAlreadyCurrent, true, startedPlayback, now);
    }

    private void scheduleDebouncedTask(final Track track, final int index) {
        pendingDebounceTask = new TimerTask() {
            @Override
            public void run() {
                synchronized (TrackClickDetector.this) {
                    pendingDebounceTask = null;
                }
            }
        };
        try {
            debounceTimer.schedule(pendingDebounceTask, doubleTapThresholdMs);
        } catch (Exception ignored) {}
    }

    /**
     * Membatalkan pending timer debounce jika ada.
     */
    public synchronized void cancelPending() {
        if (pendingDebounceTask != null) {
            pendingDebounceTask.cancel();
            pendingDebounceTask = null;
        }
    }

    /**
     * Mereset riwayat klik (misal saat berganti halaman menu atau saat pencarian baru).
     */
    public synchronized void reset() {
        cancelPending();
        this.lastTrackId = null;
        this.lastClickTime = 0;
        this.lastIndex = -1;
    }

    /**
     * Membersihkan seluruh sumber daya saat unmount / penghancuran fragment view.
     */
    public synchronized void dispose() {
        reset();
        if (debounceTimer != null) {
            debounceTimer.cancel();
            debounceTimer.purge();
            debounceTimer = null;
        }
        this.listener = null;
    }
}
