package com.edisound.skin.turntableair.bridge;

import com.edisound.skin.turntableair.model.Playlist;
import com.edisound.skin.turntableair.model.RepeatMode;
import com.edisound.skin.turntableair.model.SkinMode;
import com.edisound.skin.turntableair.model.SupportProjectInfo;
import com.edisound.skin.turntableair.model.Track;
import com.edisound.skin.turntableair.nav.BackspaceLifoStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Implementasi referensi EdiSoundSkinBridge berbasis in-memory.
 * Mengelola state pemutar lagu, antrean, repeat/shuffle, playlist, lagu favorit,
 * serta delegasi metadata Support Project dan perpindahan antar skin modular.
 * Kompatibel dengan Java 7 murni.
 */
public class SimpleSkinBridge implements EdiSoundSkinBridge {

    private SkinMode currentSkin = SkinMode.TURNTABLE_AIR;
    private final AudioEngineAdapter audioEngine;

    private final List<Track> library = new ArrayList<Track>();
    private final List<Track> queue = new ArrayList<Track>();
    private int currentTrackIndex = -1;

    private RepeatMode repeatMode = RepeatMode.OFF;
    private boolean isShuffle = false;

    private final Set<String> likedTrackIds = new HashSet<String>();
    private final List<Playlist> playlists = new ArrayList<Playlist>();

    private int brightness = 100;
    private final Random random = new Random();
    private final BackspaceLifoStack lifoStack = new BackspaceLifoStack();

    private final List<SkinChangeListener> skinChangeListeners = new ArrayList<SkinChangeListener>();
    private final List<SkinStateListener> stateListeners = new ArrayList<SkinStateListener>();

    public SimpleSkinBridge() {
        this(new SimpleAudioEngineAdapter());
    }

    public SimpleSkinBridge(AudioEngineAdapter adapter) {
        this.audioEngine = (adapter != null) ? adapter : new SimpleAudioEngineAdapter();

        // Hubungkan event track ended dari audio engine ke siklus playlist berikutnya
        this.audioEngine.addListener(new AudioEventListener() {
            @Override
            public void onPlay() {
                notifyPlaybackStateChanged(true);
            }

            @Override
            public void onPause() {
                notifyPlaybackStateChanged(false);
            }

            @Override
            public void onTimeUpdate(double currentTime, double duration) {
                // Event berkala waktu pemutaran
            }

            @Override
            public void onTrackEnded() {
                handleTrackEnded();
            }

            @Override
            public void onError(String errorMessage) {
                // Tangani error pemutaran
            }

            @Override
            public void onVolumeChanged(float volume) {
                // Tangani perubahan volume
            }

            @Override
            public void onEqualizerChanged(float[] gains, com.edisound.skin.turntableair.model.EqPreset preset) {
                // Tangani perubahan equalizer
            }
        });
    }

    // --- 1. Skin Mode Management ---
    @Override
    public SkinMode getCurrentSkin() {
        return currentSkin;
    }

    @Override
    public void switchSkin(SkinMode skinMode) {
        if (skinMode == null || this.currentSkin == skinMode) return;
        this.currentSkin = skinMode;
        for (SkinChangeListener l : new ArrayList<SkinChangeListener>(skinChangeListeners)) {
            l.onSkinChanged(skinMode);
        }
    }

    @Override
    public void addSkinChangeListener(SkinChangeListener listener) {
        if (listener != null && !skinChangeListeners.contains(listener)) {
            skinChangeListeners.add(listener);
        }
    }

    @Override
    public void removeSkinChangeListener(SkinChangeListener listener) {
        if (listener != null) {
            skinChangeListeners.remove(listener);
        }
    }

    // --- 2. Low-Level Audio Engine ---
    @Override
    public AudioEngineAdapter getAudioEngine() {
        return audioEngine;
    }

    // --- 3. Playback Controls & Queue Navigation ---
    @Override
    public Track getCurrentTrack() {
        if (currentTrackIndex >= 0 && currentTrackIndex < queue.size()) {
            return queue.get(currentTrackIndex);
        }
        return null;
    }

    @Override
    public int getCurrentTrackIndex() {
        return currentTrackIndex;
    }

    @Override
    public List<Track> getQueue() {
        return Collections.unmodifiableList(queue);
    }

    @Override
    public void setQueueAndPlay(List<Track> tracks, int startIndex) {
        queue.clear();
        if (tracks != null) {
            queue.addAll(tracks);
        }
        notifyQueueChanged();

        if (!queue.isEmpty()) {
            int targetIdx = Math.max(0, Math.min(startIndex, queue.size() - 1));
            playQueueIndex(targetIdx);
        } else {
            currentTrackIndex = -1;
            audioEngine.stop();
            notifyTrackChanged(null, -1);
        }
    }

    @Override
    public void playTrack(Track track) {
        if (track == null) return;
        int idx = queue.indexOf(track);
        if (idx >= 0) {
            playQueueIndex(idx);
        } else {
            queue.add(track);
            notifyQueueChanged();
            playQueueIndex(queue.size() - 1);
        }
    }

    @Override
    public void playQueueIndex(int index) {
        if (index < 0 || index >= queue.size()) return;
        this.currentTrackIndex = index;
        Track target = queue.get(index);
        audioEngine.loadTrack(target);
        audioEngine.play();
        notifyTrackChanged(target, index);
    }

    @Override
    public void play() {
        if (currentTrackIndex < 0 && !queue.isEmpty()) {
            playQueueIndex(0);
        } else {
            audioEngine.play();
        }
    }

    @Override
    public void pause() {
        audioEngine.pause();
    }

    @Override
    public void togglePlayPause() {
        if (audioEngine.isPlaying()) {
            pause();
        } else {
            play();
        }
    }

    @Override
    public void nextTrack() {
        if (queue.isEmpty()) return;

        if (repeatMode == RepeatMode.ONE) {
            audioEngine.seekTo(0.0);
            audioEngine.play();
            return;
        }

        if (isShuffle && queue.size() > 1) {
            int nextIdx = random.nextInt(queue.size());
            if (nextIdx == currentTrackIndex) {
                nextIdx = (nextIdx + 1) % queue.size();
            }
            playQueueIndex(nextIdx);
            return;
        }

        int nextIdx = currentTrackIndex + 1;
        if (nextIdx < queue.size()) {
            playQueueIndex(nextIdx);
        } else if (repeatMode == RepeatMode.ALL) {
            playQueueIndex(0);
        } else {
            // Repeat OFF & antrean selesai -> berhenti
            audioEngine.stop();
            audioEngine.seekTo(0.0);
            notifyPlaybackStateChanged(false);
        }
    }

    @Override
    public void prevTrack() {
        if (queue.isEmpty()) return;

        // Jika lagu sudah berjalan lebih dari 3 detik, rewind ke awal lagu
        if (audioEngine.getCurrentTime() > 3.0) {
            audioEngine.seekTo(0.0);
            return;
        }

        int prevIdx = currentTrackIndex - 1;
        if (prevIdx >= 0) {
            playQueueIndex(prevIdx);
        } else if (repeatMode == RepeatMode.ALL) {
            playQueueIndex(queue.size() - 1);
        } else {
            audioEngine.seekTo(0.0);
        }
    }

    private void handleTrackEnded() {
        if (repeatMode == RepeatMode.ONE) {
            audioEngine.seekTo(0.0);
            audioEngine.play();
        } else {
            nextTrack();
        }
    }

    @Override
    public boolean isPlaying() {
        return audioEngine.isPlaying();
    }

    @Override
    public RepeatMode getRepeatMode() {
        return repeatMode;
    }

    @Override
    public void cycleRepeatMode() {
        this.repeatMode = this.repeatMode.next();
        for (SkinStateListener l : new ArrayList<SkinStateListener>(stateListeners)) {
            l.onRepeatModeChanged(this.repeatMode);
        }
    }

    @Override
    public void setRepeatMode(RepeatMode mode) {
        if (mode == null) return;
        this.repeatMode = mode;
        for (SkinStateListener l : new ArrayList<SkinStateListener>(stateListeners)) {
            l.onRepeatModeChanged(this.repeatMode);
        }
    }

    @Override
    public boolean isShuffle() {
        return isShuffle;
    }

    @Override
    public void toggleShuffle() {
        setShuffle(!this.isShuffle);
    }

    @Override
    public void setShuffle(boolean shuffle) {
        this.isShuffle = shuffle;
        for (SkinStateListener l : new ArrayList<SkinStateListener>(stateListeners)) {
            l.onShuffleChanged(this.isShuffle);
        }
    }

    // --- 4. Library & Pencarian Lagu ---
    public void addTrackToLibrary(Track track) {
        if (track != null && !library.contains(track)) {
            library.add(track);
        }
    }

    public void setLibrary(List<Track> tracks) {
        library.clear();
        if (tracks != null) {
            library.addAll(tracks);
        }
    }

    @Override
    public List<Track> getAllTracks() {
        return Collections.unmodifiableList(library);
    }

    @Override
    public List<Track> searchTracks(String query) {
        if (query == null || query.trim().isEmpty()) {
            return getAllTracks();
        }
        String q = query.trim().toLowerCase();
        List<Track> results = new ArrayList<Track>();
        for (Track t : library) {
            if (t.getTitle().toLowerCase().contains(q) ||
                t.getArtist().toLowerCase().contains(q) ||
                t.getAlbum().toLowerCase().contains(q)) {
                results.add(t);
            }
        }
        return results;
    }

    // --- 5. Playlist & Favorit (Liked Music) ---
    @Override
    public List<Playlist> getAllPlaylists() {
        return Collections.unmodifiableList(playlists);
    }

    @Override
    public Playlist getPlaylist(String playlistId) {
        if (playlistId == null) return null;
        for (Playlist p : playlists) {
            if (p.getId().equals(playlistId)) {
                return p;
            }
        }
        return null;
    }

    @Override
    public Playlist createPlaylist(String name) {
        String id = "pl_" + System.currentTimeMillis() + "_" + (playlists.size() + 1);
        Playlist pl = new Playlist(id, name, System.currentTimeMillis(), new ArrayList<String>());
        playlists.add(pl);
        return pl;
    }

    @Override
    public boolean deletePlaylist(String playlistId) {
        if (playlistId == null) return false;
        Playlist target = getPlaylist(playlistId);
        if (target != null) {
            return playlists.remove(target);
        }
        return false;
    }

    @Override
    public boolean addTrackToPlaylist(String playlistId, String trackId) {
        Playlist target = getPlaylist(playlistId);
        if (target != null) {
            return target.addTrack(trackId);
        }
        return false;
    }

    @Override
    public boolean removeTrackFromPlaylist(String playlistId, String trackId) {
        Playlist target = getPlaylist(playlistId);
        if (target != null) {
            return target.removeTrack(trackId);
        }
        return false;
    }

    @Override
    public boolean isTrackLiked(String trackId) {
        if (trackId == null) return false;
        return likedTrackIds.contains(trackId);
    }

    @Override
    public void toggleLikeTrack(String trackId) {
        if (trackId == null || trackId.isEmpty()) return;
        if (likedTrackIds.contains(trackId)) {
            likedTrackIds.remove(trackId);
        } else {
            likedTrackIds.add(trackId);
        }
        for (SkinStateListener l : new ArrayList<SkinStateListener>(stateListeners)) {
            l.onLikedTracksChanged();
        }
    }

    @Override
    public List<Track> getLikedTracks() {
        List<Track> liked = new ArrayList<Track>();
        for (Track t : library) {
            if (likedTrackIds.contains(t.getId())) {
                liked.add(t);
            }
        }
        return liked;
    }

    // --- 6. Support Project & Donasi ---
    @Override
    public String getSupportTitle() {
        return SupportProjectInfo.TITLE;
    }

    @Override
    public String getSupportSubtitle() {
        return SupportProjectInfo.SUBTITLE;
    }

    @Override
    public String getSupportDescription() {
        return SupportProjectInfo.DESCRIPTION;
    }

    @Override
    public String getQrisStoreName() {
        return SupportProjectInfo.QRIS_STORE_NAME;
    }

    @Override
    public String getQrisNmid() {
        return SupportProjectInfo.QRIS_NMID;
    }

    @Override
    public String getQrisImageUri() {
        return SupportProjectInfo.QRIS_IMAGE_ASSET;
    }

    @Override
    public String getSociaBuzzUrl() {
        return SupportProjectInfo.SOCIABUZZ_URL;
    }

    @Override
    public void openSociaBuzzUrl() {
        // Pada runtime Java 7 desktop / Android Intent:
        // Di Android APK, digantikan dengan Intent(Intent.ACTION_VIEW, Uri.parse(SOCIABUZZ_URL))
        System.out.println("[SimpleSkinBridge] Opening SociaBuzz URL: " + SupportProjectInfo.SOCIABUZZ_URL);
    }

    // --- 7. Pengaturan Sistem & Navigasi ---
    @Override
    public int getBrightness() {
        return brightness;
    }

    @Override
    public void setBrightness(int percent) {
        this.brightness = Math.max(0, Math.min(100, percent));
    }

    public BackspaceLifoStack getLifoStack() {
        return lifoStack;
    }

    @Override
    public boolean handleBackPressed() {
        if (lifoStack.hasHandlers()) {
            return lifoStack.pop();
        }
        return false;
    }

    // --- 8. Event State Listeners ---
    @Override
    public void addStateListener(SkinStateListener listener) {
        if (listener != null && !stateListeners.contains(listener)) {
            stateListeners.add(listener);
        }
    }

    @Override
    public void removeStateListener(SkinStateListener listener) {
        if (listener != null) {
            stateListeners.remove(listener);
        }
    }

    private void notifyTrackChanged(Track track, int index) {
        for (SkinStateListener l : new ArrayList<SkinStateListener>(stateListeners)) {
            l.onTrackChanged(track, index);
        }
    }

    private void notifyPlaybackStateChanged(boolean playing) {
        for (SkinStateListener l : new ArrayList<SkinStateListener>(stateListeners)) {
            l.onPlaybackStateChanged(playing);
        }
    }

    private void notifyQueueChanged() {
        List<Track> copy = getQueue();
        for (SkinStateListener l : new ArrayList<SkinStateListener>(stateListeners)) {
            l.onQueueChanged(copy);
        }
    }
}
