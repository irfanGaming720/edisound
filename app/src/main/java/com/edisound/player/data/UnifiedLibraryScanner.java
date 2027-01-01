package com.edisound.player.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaMetadataRetriever;
import android.os.Process;

import com.edisound.player.engine.OpusDecoder;
import com.edisound.player.model.OpusMetadata;
import com.edisound.player.model.Track;
import com.edisound.player.utils.ZuneAlbumArtCache;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Single unified 10-track parallel library & uncompressed artwork scanner shared across
 * EdiSound Default Mode, Turntable Air, and Zune 3D.
 *
 * Indexes track metadata and writes raw uncompressed cover bytes into filesDir/album_art_cache/
 * simultaneously in parallel 10-track waves with zero artificial delays and album-hash deduplication.
 */
public final class UnifiedLibraryScanner {

    public static final String PREF_NAME = "edisound_prefs";
    public static final String KEY_MUSIC_FOLDER = "music_folder_path";
    public static final int BATCH_SIZE = 5;

    private static final ExecutorService sWorkerPool = Executors.newFixedThreadPool(
            Math.max(2, Runtime.getRuntime().availableProcessors()));

    private UnifiedLibraryScanner() {
    }

    /** Stateful, parallel 10-track wave scanner with album-hash artwork deduplication. */
    public static final class ScanSession {
        private final Context mContext;
        private final MusicLibraryDatabase mDatabase;
        private final List<File> mDirectories = new ArrayList<File>();
        private final Set<String> mVisitedDirectories = new HashSet<String>();
        private File[] mCurrentFiles;
        private int mCurrentIndex;
        private boolean mFinished;
        private final int mTotalAudioFiles;
        private int mScannedAudioFiles;
        private final ConcurrentHashMap<String, Object> mAlbumLocks = new ConcurrentHashMap<String, Object>();
        private final ConcurrentHashMap<String, String> mSessionResolvedArt = new ConcurrentHashMap<String, String>();
        private final ConcurrentHashMap<String, Boolean> mSessionNoArtHashes = new ConcurrentHashMap<String, Boolean>();

        public ScanSession(Context context, File root, MusicLibraryDatabase database) {
            mContext = context != null ? context.getApplicationContext() : null;
            mDatabase = database;
            if (root != null && root.exists() && root.isDirectory()) {
                mDirectories.add(root);
                mTotalAudioFiles = countAudioFilesFast(root);
            } else {
                mFinished = true;
                mTotalAudioFiles = 0;
            }
        }

        private static int countAudioFilesFast(File root) {
            if (root == null || !root.exists() || !root.isDirectory()) return 0;
            int total = 0;
            List<File> stack = new ArrayList<File>();
            Set<String> visited = new HashSet<String>();
            stack.add(root);
            while (!stack.isEmpty()) {
                File dir = stack.remove(stack.size() - 1);
                String abs = dir.getAbsolutePath();
                if (!visited.add(abs)) continue;
                File[] children = dir.listFiles();
                if (children == null) continue;
                for (int i = 0; i < children.length; i++) {
                    File f = children[i];
                    if (f.isDirectory()) {
                        String n = f.getName();
                        if (!n.startsWith(".") && !n.equalsIgnoreCase("Android")) {
                            stack.add(f);
                        }
                    } else if (f.isFile() && isAudioFile(f.getName())) {
                        total++;
                    }
                }
            }
            return total;
        }

        public synchronized boolean isFinished() {
            return mFinished;
        }

        public synchronized int getTotalAudioFiles() {
            return mTotalAudioFiles;
        }

        public synchronized int getScannedAudioFiles() {
            return mScannedAudioFiles;
        }

        public synchronized List<Track> readNextBatch(int limit, final int scanId, final AtomicInteger activeScanId) {
            int waveLimit = Math.max(1, limit);
            final List<File> waveFiles = new ArrayList<File>(waveLimit);

            while (!mFinished && waveFiles.size() < waveLimit) {
                if (activeScanId != null && scanId != activeScanId.get()) {
                    return new ArrayList<Track>();
                }
                if (mCurrentFiles == null || mCurrentIndex >= mCurrentFiles.length) {
                    mCurrentFiles = null;
                    mCurrentIndex = 0;
                    if (mDirectories.isEmpty()) {
                        mFinished = true;
                        break;
                    }
                    File directory = mDirectories.remove(mDirectories.size() - 1);
                    String directoryPath = directory.getAbsolutePath();
                    if (!mVisitedDirectories.add(directoryPath)) continue;
                    mCurrentFiles = directory.listFiles();
                    continue;
                }

                File file = mCurrentFiles[mCurrentIndex++];
                if (file.isDirectory()) {
                    String name = file.getName();
                    if (!name.startsWith(".") && !name.equalsIgnoreCase("Android")) {
                        mDirectories.add(file);
                    }
                } else if (file.isFile() && isAudioFile(file.getName())) {
                    mScannedAudioFiles++;
                    waveFiles.add(file);
                }
            }

            if (mCurrentFiles == null || mCurrentIndex >= (mCurrentFiles == null ? 0 : mCurrentFiles.length)) {
                if (mDirectories.isEmpty()) mFinished = true;
            }

            if (waveFiles.isEmpty()) {
                return new ArrayList<Track>();
            }

            final int waveSize = waveFiles.size();
            final Track[] waveTracks = new Track[waveSize];
            final CountDownLatch latch = new CountDownLatch(waveSize);

            for (int i = 0; i < waveSize; i++) {
                final int idx = i;
                final File audioFile = waveFiles.get(i);
                sWorkerPool.execute(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                        } catch (Throwable ignored) {}
                        try {
                            if (activeScanId != null && scanId != activeScanId.get()) return;
                            Track track = createTrackFromFile(audioFile, mDatabase);
                            if (track == null) return;

                            if (mContext != null && (activeScanId == null || scanId == activeScanId.get())) {
                                resolveOrExtractAlbumArt(track);
                            }
                            waveTracks[idx] = track;
                        } finally {
                            latch.countDown();
                        }
                    }
                });
            }

            try {
                latch.await();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }

            if (activeScanId != null && scanId != activeScanId.get()) {
                return new ArrayList<Track>();
            }

            List<Track> batch = new ArrayList<Track>(waveSize);
            for (int i = 0; i < waveSize; i++) {
                Track t = waveTracks[i];
                if (t == null) continue;
                if (mContext != null && (t.getArtworkCachePath() == null || t.getArtworkCachePath().isEmpty())) {
                    String hash = ZuneAlbumArtCache.computeAlbumHash(t);
                    if (hash != null) {
                        String resolved = mSessionResolvedArt.get(hash);
                        if (resolved != null) {
                            t.setArtworkCachePath(resolved);
                        }
                    }
                }
                batch.add(t);
            }
            return batch;
        }

        private void resolveOrExtractAlbumArt(Track track) {
            if (track == null || mContext == null) return;
            String existing = ZuneAlbumArtCache.resolveExistingCachedPath(mContext, track);
            if (existing != null) {
                String hash = ZuneAlbumArtCache.computeAlbumHash(track);
                if (hash != null) {
                    mSessionResolvedArt.putIfAbsent(hash, existing);
                }
                return;
            }
            String hash = ZuneAlbumArtCache.computeAlbumHash(track);
            if (hash == null || hash.isEmpty()) return;

            String fastHit = mSessionResolvedArt.get(hash);
            if (fastHit != null) {
                track.setArtworkCachePath(fastHit);
                return;
            }
            if (Boolean.TRUE.equals(mSessionNoArtHashes.get(hash))) {
                return;
            }

            Object newLock = new Object();
            Object lock = mAlbumLocks.putIfAbsent(hash, newLock);
            if (lock == null) lock = newLock;

            synchronized (lock) {
                String resolved = mSessionResolvedArt.get(hash);
                if (resolved != null) {
                    track.setArtworkCachePath(resolved);
                    return;
                }
                if (Boolean.TRUE.equals(mSessionNoArtHashes.get(hash))) {
                    return;
                }
                resolved = ZuneAlbumArtCache.extractAndCacheDuringSync(mContext, track);
                if (resolved != null) {
                    mSessionResolvedArt.put(hash, resolved);
                    track.setArtworkCachePath(resolved);
                } else {
                    mSessionNoArtHashes.put(hash, Boolean.TRUE);
                }
            }
        }
    }

    public static String getSavedMusicFolder(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sp.getString(KEY_MUSIC_FOLDER, null);
    }

    public static void saveMusicFolder(Context context, String path) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        sp.edit().putString(KEY_MUSIC_FOLDER, path).commit();
    }

    public static boolean isAudioFile(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase();
        return lower.endsWith(".mp3") || lower.endsWith(".opus") || lower.endsWith(".flac")
                || lower.endsWith(".wav") || lower.endsWith(".m4a") || lower.endsWith(".ogg");
    }

    private static Track createTrackFromFile(File file, MusicLibraryDatabase database) {
        if (database != null) {
            Track cached = database.getUnchangedTrack(file);
            if (cached != null) return cached;
        }
        String absPath = file.getAbsolutePath();
        String title = null;
        String artist = null;
        String album = null;
        long duration = 0;

        boolean isOpus = absPath.toLowerCase().endsWith(".opus");
        if (isOpus) {
            OpusMetadata meta = OpusDecoder.extractFastMetadata(file);
            if (meta != null) {
                title = meta.title;
                artist = meta.artist;
                album = meta.album;
                duration = meta.durationMs;
            }
        } else {
            MediaMetadataRetriever mmr = null;
            try {
                mmr = new MediaMetadataRetriever();
                mmr.setDataSource(absPath);
                title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);
                artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
                album = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM);
                String durStr = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                if (durStr != null) {
                    try {
                        duration = Long.parseLong(durStr);
                    } catch (NumberFormatException ignored) {}
                }
            } catch (Throwable ignored) {
            } finally {
                if (mmr != null) {
                    try {
                        mmr.release();
                    } catch (Throwable ignored) {}
                }
            }
        }

        String[] filenameMetadata = FilenameMetadataParser.cleanArtistAndTitle(file.getName());
        if (title == null || title.trim().isEmpty()) title = filenameMetadata[1];
        if (artist == null || artist.trim().isEmpty()) {
            artist = filenameMetadata[0].length() == 0 ? "Unknown Artist" : filenameMetadata[0];
        }
        if (album == null || album.trim().isEmpty()) {
            album = "Unknown Album";
        }

        return new Track(
                MusicLibraryDatabase.stableIdForPath(absPath),
                title,
                artist,
                album,
                duration,
                absPath,
                0
        );
    }
}
