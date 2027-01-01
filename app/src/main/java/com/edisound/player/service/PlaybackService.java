package com.edisound.player.service;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.media.MediaMetadataRetriever;
import android.media.RemoteControlClient;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.support.v4.app.NotificationCompat;
import android.util.Log;
import android.widget.Toast;

import com.edisound.player.R;
import com.edisound.player.data.MusicScanner;
import com.edisound.player.data.PlaybackStatsStore;
import com.edisound.player.engine.AudioEngine;
import com.edisound.player.engine.MediaPlayerEngine;
import com.edisound.player.engine.OpusAudioTrackEngine;
import com.edisound.player.engine.OpusDecoder;
import com.edisound.player.model.Track;
import com.edisound.player.service.PlayQueueManager;
import com.edisound.player.ui.MainActivity;
import com.edisound.player.utils.AlbumArtHelper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

/**
 * Foreground Audio Playback Service for Android 4.3 (API 18) and BlackBerry Q10.
 * Handles background audio execution, audio focus, notification controls, and queue management.
 */
public class PlaybackService extends Service implements
        AudioEngine.Callback,
        AudioManager.OnAudioFocusChangeListener {

    private static final String TAG = "PlaybackService";
    private static final int NOTIFICATION_ID = 1001;

    // Preference keys for persistent state restoration
    public static final String PREF_LAST_TRACK_PATH = "last_played_track_path";
    public static final String PREF_LAST_POSITION_MS = "last_played_position_ms";

    // Intents Actions
    public static final String ACTION_TOGGLE_PLAY = "com.edisound.player.ACTION_TOGGLE_PLAY";
    public static final String ACTION_PLAY = "com.edisound.player.ACTION_PLAY";
    public static final String ACTION_PAUSE = "com.edisound.player.ACTION_PAUSE";
    public static final String ACTION_NEXT = "com.edisound.player.ACTION_NEXT";
    public static final String ACTION_PREV = "com.edisound.player.ACTION_PREV";
    public static final String ACTION_STOP = "com.edisound.player.ACTION_STOP";

    // Broadcast Actions for UI
    public static final String BROADCAST_TRACK_CHANGED = "com.edisound.player.TRACK_CHANGED";
    public static final String BROADCAST_STATE_CHANGED = "com.edisound.player.STATE_CHANGED";
    public static final String BROADCAST_STATS_CHANGED = "com.edisound.player.STATS_CHANGED";

    public enum RepeatMode {
        OFF, ALL, ONE
    }

    private final IBinder mBinder = new LocalBinder();
    private AudioManager mAudioManager;
    private ComponentName mMediaButtonReceiverComponent;
    private RemoteControlClient mRemoteControlClient;

    private AudioEngine mCurrentEngine;
    private MediaPlayerEngine mMediaPlayerEngine;
    private OpusAudioTrackEngine mOpusEngine;

    private final PlayQueueManager mQueueManager = new PlayQueueManager();
    private final Map<Long, Track> mTrackLookup = new HashMap<Long, Track>();

    private boolean mIsShuffle = false;
    private RepeatMode mRepeatMode = RepeatMode.OFF;
    private boolean mIsPlaying = false;
    private boolean mHasAudioFocus = false;
    private PlaybackStatsStore mStatsStore;
    private long mLastSkipAtMs;
    private String mCountedTrackPath;
    private final Handler mPlayCountHandler = new Handler(Looper.getMainLooper());
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private final Runnable mAutoAdvanceRunnable = new Runnable() {
        @Override public void run() {
            onTrackCompleted();
        }
    };
    private final Runnable mPlayCountRunnable = new Runnable() {
        @Override public void run() {
            Track track = getCurrentTrack();
            if (track != null && mIsPlaying && mCurrentEngine != null && mCurrentEngine.getCurrentPosition() >= 30000L) countCurrentTrackOnce(track);
            if (mIsPlaying) mPlayCountHandler.postDelayed(this, 2000L);
        }
    };

    // Sleep Timer fields
    private final Handler mSleepTimerHandler = new Handler(Looper.getMainLooper());
    private Runnable mSleepTimerRunnable = null;
    private long mSleepTimerEndTimeMs = 0;
    private int mSleepSongsRemaining = -1;

    // Headphone disconnect receiver
    private final BroadcastReceiver mNoisyReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) {
                pause();
            }
        }
    };

    public class LocalBinder extends Binder {
        public PlaybackService getService() {
            return PlaybackService.this;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        mStatsStore = new PlaybackStatsStore(getApplicationContext());
        mAudioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        mMediaPlayerEngine = new MediaPlayerEngine(this);
        mMediaPlayerEngine.setCallback(this);

        mOpusEngine = new OpusAudioTrackEngine();
        mOpusEngine.setCallback(this);

        // Register noisy receiver
        registerReceiver(mNoisyReceiver, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));

        setupRemoteControlClient();
    }

    private void setupRemoteControlClient() {
        try {
            mMediaButtonReceiverComponent = new ComponentName(getPackageName(), MediaButtonReceiver.class.getName());
            mAudioManager.registerMediaButtonEventReceiver(mMediaButtonReceiverComponent);

            Intent mediaButtonIntent = new Intent(Intent.ACTION_MEDIA_BUTTON);
            mediaButtonIntent.setComponent(mMediaButtonReceiverComponent);
            PendingIntent mediaPendingIntent = PendingIntent.getBroadcast(getApplicationContext(), 0, mediaButtonIntent, 0);

            mRemoteControlClient = new RemoteControlClient(mediaPendingIntent);
            mRemoteControlClient.setTransportControlFlags(
                    RemoteControlClient.FLAG_KEY_MEDIA_PLAY |
                    RemoteControlClient.FLAG_KEY_MEDIA_PAUSE |
                    RemoteControlClient.FLAG_KEY_MEDIA_NEXT |
                    RemoteControlClient.FLAG_KEY_MEDIA_PREVIOUS |
                    RemoteControlClient.FLAG_KEY_MEDIA_PLAY_PAUSE);

            mAudioManager.registerRemoteControlClient(mRemoteControlClient);
        } catch (Exception e) {
            Log.w(TAG, "RemoteControlClient setup failed: " + e.getMessage());
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getAction() != null) {
            String action = intent.getAction();
            if (ACTION_TOGGLE_PLAY.equals(action)) {
                togglePlayPause();
            } else if (ACTION_PLAY.equals(action)) {
                play();
            } else if (ACTION_PAUSE.equals(action)) {
                pause();
            } else if (ACTION_NEXT.equals(action)) {
                playNext();
            } else if (ACTION_PREV.equals(action)) {
                playPrevious();
            } else if (ACTION_STOP.equals(action)) {
                stopPlayback();
            }
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        cancelSleepTimer();
        stopPlaybackAndKill();
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return mBinder;
    }

    public void setPlaylist(List<Track> tracks, int startIndex) {
        setPlaylist(tracks, startIndex, true, 0);
    }

    public void setPlaylist(List<Track> tracks, int startIndex, boolean autoPlay, long startPositionMs) {
        synchronized (mQueueManager) {
            mTrackLookup.clear();
            List<Long> ids = new ArrayList<Long>();
            if (tracks != null) {
                for (Track track : tracks) {
                    if (track == null) continue;
                    ids.add(track.getId());
                    mTrackLookup.put(track.getId(), track);
                }
            }
            mQueueManager.setPlaylist(ids, startIndex);
            if (startIndex >= 0 && startIndex < mQueueManager.size()) {
                if (autoPlay) {
                    playTrack(getTrackAt(mQueueManager.getCurrentIndex()));
                    if (startPositionMs > 0) {
                        seekTo(startPositionMs);
                    }
                } else {
                    prepareTrack(getTrackAt(mQueueManager.getCurrentIndex()), startPositionMs);
                }
            }
        }
    }

    private Track getTrackAt(int index) {
        return mTrackLookup.get(mQueueManager.getSongId(index));
    }

    public void prepareTrack(Track track, long startPositionMs) {
        if (track == null) return;

        synchronized (mQueueManager) {
            if (mQueueManager.isEmpty()) {
                mTrackLookup.put(track.getId(), track);
                mQueueManager.add(track.getId());
                mQueueManager.setCurrentIndex(0);
            }
        }

        // Stop and release old engine before switching/loading the next stream
        if (mCurrentEngine != null) {
            try { mCurrentEngine.pause(); } catch (RuntimeException ignored) {}
            try { mCurrentEngine.release(); } catch (RuntimeException ignored) {}
            mCurrentEngine = null;
        }

        // Choose appropriate engine: OpusAudioTrackEngine for OPUS, MediaPlayerEngine for others
        if (track.isOpus() && OpusDecoder.isNativeLoaded()) {
            mCurrentEngine = mOpusEngine;
        } else {
            mCurrentEngine = mMediaPlayerEngine;
        }

        try {
            mCurrentEngine.load(track.getPath());
            mIsPlaying = false;
            if (startPositionMs > 0) {
                mCurrentEngine.seekTo(startPositionMs);
            }
            long engineDuration = mCurrentEngine.getDuration();
            if (engineDuration > 0 && track.getDuration() <= 0) {
                track.setDuration(engineDuration);
            }
            updateNotification();
            updateRemoteControlClient(track);
            notifyTrackChanged(track);
            notifyStateChanged();
        } catch (Exception e) {
            Log.e(TAG, "Error preparing track: " + e.getMessage(), e);
            mIsPlaying = false;
            updateNotification();
            notifyStateChanged();
        }
    }

    public void playTrack(Track track) {
        if (track == null) return;

        mPlayCountHandler.removeCallbacks(mPlayCountRunnable);
        mCountedTrackPath = null;
        requestAudioFocus();

        // Stop and release decoder output and pending buffers before initializing the next track.
        if (mCurrentEngine != null) {
            try { mCurrentEngine.pause(); } catch (RuntimeException ignored) { }
            try { mCurrentEngine.release(); } catch (RuntimeException ignored) { }
            mCurrentEngine = null;
        }

        // Choose appropriate engine: OpusAudioTrackEngine for OPUS, MediaPlayerEngine for others
        if (track.isOpus() && OpusDecoder.isNativeLoaded()) {
            mCurrentEngine = mOpusEngine;
        } else {
            mCurrentEngine = mMediaPlayerEngine;
        }

        try {
            mCurrentEngine.load(track.getPath());
            startService(new Intent(this, PlaybackService.class));
            mCurrentEngine.play();
            mIsPlaying = true;
            mPlayCountHandler.postDelayed(mPlayCountRunnable, 2000L);
            long engineDuration = mCurrentEngine.getDuration();
            if (engineDuration > 0 && track.getDuration() <= 0) {
                track.setDuration(engineDuration);
            }
            saveLastPlayedState(0);
            updateNotification();
            updateRemoteControlClient(track);
            notifyTrackChanged(track);
            notifyStateChanged();
        } catch (Exception e) {
            Log.e(TAG, "Error loading track: " + e.getMessage(), e);
            mIsPlaying = false;
            updateNotification();
            notifyStateChanged();
        }
    }

    public void play() {
        if (!mHasAudioFocus) {
            requestAudioFocus();
        }
        if (mCurrentEngine != null) {
            startService(new Intent(this, PlaybackService.class));
            mCurrentEngine.play();
            mIsPlaying = true;
            updateNotification();
            notifyStateChanged();
        } else if (!mQueueManager.isEmpty()) {
            if (mQueueManager.getCurrentIndex() < 0 || mQueueManager.getCurrentIndex() >= mQueueManager.size()) {
                mQueueManager.setCurrentIndex(0);
            }
            playTrack(getTrackAt(mQueueManager.getCurrentIndex()));
        }
    }

    public void pause() {
        if (mCurrentEngine != null) {
            mCurrentEngine.pause();
            mIsPlaying = false;
            saveLastPlayedState();
            updateNotification();
            notifyStateChanged();
        }
    }

    public void togglePlayPause() {
        if (mIsPlaying) {
            pause();
        } else {
            play();
        }
    }

    public void playNext() {
        playNextTrack(false);
    }

    public void playNextTrack(boolean auto) {
        if (!auto && !acceptSkip()) return;
        synchronized (mQueueManager) {
            if (mQueueManager.isEmpty()) return;

            int currentIndex = mQueueManager.getCurrentIndex();
            if (auto && mRepeatMode == RepeatMode.ONE && currentIndex >= 0) {
                playTrack(getTrackAt(currentIndex));
                return;
            }

            int nextIndex = mQueueManager.nextIndex(true);
            if (nextIndex < 0) {
                nextIndex = 0;
            }
            mQueueManager.setCurrentIndex(nextIndex);
            playTrack(getTrackAt(nextIndex));
        }
    }

    public void playPrevious() {
        playPreviousTrack(false);
    }

    public void playPreviousTrack(boolean forcePrevious) {
        if (!acceptSkip()) return;
        synchronized (mQueueManager) {
            if (mQueueManager.isEmpty()) return;

            // If more than 3 seconds in (and not explicit skip override), restart current track
            if (!forcePrevious && getCurrentPosition() > 3000) {
                seekTo(0);
                return;
            }

            int previousIndex = mQueueManager.previousIndex(true);
            if (previousIndex < 0) {
                previousIndex = mQueueManager.size() - 1;
            }
            mQueueManager.setCurrentIndex(previousIndex);
            playTrack(getTrackAt(previousIndex));
        }
    }

    private synchronized boolean acceptSkip() {
        long now = android.os.SystemClock.elapsedRealtime();
        if (mLastSkipAtMs != 0L && now - mLastSkipAtMs < 280L) return false;
        mLastSkipAtMs = now;
        return true;
    }

    private void countCurrentTrackOnce(Track track) {
        if (track == null || track.getPath() == null || track.getPath().equals(mCountedTrackPath)) return;
        mCountedTrackPath = track.getPath();
        mStatsStore.recordPlay(track.getPath());
        sendBroadcast(new Intent(BROADCAST_STATS_CHANGED));
    }

    public void seekTo(long positionMs) {
        if (mCurrentEngine != null) {
            mCurrentEngine.seekTo(positionMs);
            saveLastPlayedState(positionMs);
        }
    }

    public long getCurrentPosition() {
        return (mCurrentEngine != null) ? mCurrentEngine.getCurrentPosition() : 0;
    }

    public long getDuration() {
        return (mCurrentEngine != null) ? mCurrentEngine.getDuration() : 0;
    }

    public int getAudioSessionId() {
        return (mCurrentEngine != null) ? mCurrentEngine.getAudioSessionId() : 0;
    }

    public boolean copyAudioSnapshot(float[] outWave128, float[] outBands64, float[] outMetrics4) {
        return mCurrentEngine != null && mCurrentEngine.copyAudioSnapshot(outWave128, outBands64, outMetrics4);
    }

    public boolean isPlaying() {
        return mIsPlaying;
    }

    public Track getCurrentTrack() {
        return getTrackAt(mQueueManager.getCurrentIndex());
    }

    public List<Track> getPlaylist() {
        synchronized (mQueueManager) {
            List<Long> ids = mQueueManager.snapshotIds();
            List<Track> tracks = new ArrayList<Track>(ids.size());
            for (Long id : ids) {
                Track track = mTrackLookup.get(id);
                if (track != null) tracks.add(track);
            }
            return tracks;
        }
    }

    public int getCurrentIndex() {
        return mQueueManager.getCurrentIndex();
    }

    public void toggleShuffle() {
        mIsShuffle = mQueueManager.toggleShuffle();
        notifyStateChanged();
    }

    public boolean isShuffle() {
        return mIsShuffle;
    }

    public void cycleRepeatMode() {
        if (mRepeatMode == RepeatMode.OFF) {
            mRepeatMode = RepeatMode.ALL;
        } else if (mRepeatMode == RepeatMode.ALL) {
            mRepeatMode = RepeatMode.ONE;
        } else {
            mRepeatMode = RepeatMode.OFF;
        }
        notifyStateChanged();
    }

    public RepeatMode getRepeatMode() {
        return mRepeatMode;
    }

    // ==========================================
    // Sleep Timer Methods
    // ==========================================

    public void setSleepTimerMinutes(int minutes) {
        cancelSleepTimer();
        if (minutes <= 0) return;
        mSleepTimerEndTimeMs = System.currentTimeMillis() + (minutes * 60 * 1000L);
        mSleepTimerRunnable = new Runnable() {
            @Override
            public void run() {
                pause();
                cancelSleepTimer();
                Toast.makeText(PlaybackService.this, "Sleep timer: stopped playback", Toast.LENGTH_SHORT).show();
            }
        };
        mSleepTimerHandler.postDelayed(mSleepTimerRunnable, minutes * 60 * 1000L);
    }

    public void setSleepTimerSongs(int songCount) {
        cancelSleepTimer();
        if (songCount <= 0) return;
        mSleepSongsRemaining = songCount;
    }

    public void cancelSleepTimer() {
        if (mSleepTimerRunnable != null) {
            mSleepTimerHandler.removeCallbacks(mSleepTimerRunnable);
            mSleepTimerRunnable = null;
        }
        mSleepTimerEndTimeMs = 0;
        mSleepSongsRemaining = -1;
    }

    public boolean isSleepTimerActive() {
        return (mSleepTimerRunnable != null && System.currentTimeMillis() < mSleepTimerEndTimeMs)
                || mSleepSongsRemaining > 0;
    }

    public long getSleepTimerRemainingTimeMs() {
        if (mSleepTimerEndTimeMs > 0) {
            long rem = mSleepTimerEndTimeMs - System.currentTimeMillis();
            return rem > 0 ? rem : 0;
        }
        return 0;
    }

    public int getSleepTimerSongsRemaining() {
        return mSleepSongsRemaining;
    }

    public void clearPlaylistAndStop() {
        mPlayCountHandler.removeCallbacks(mPlayCountRunnable);
        mIsPlaying = false;
        mCountedTrackPath = null;
        if (mCurrentEngine != null) {
            try {
                mCurrentEngine.pause();
            } catch (Exception ignored) {}
        }
        synchronized (mQueueManager) {
            mTrackLookup.clear();
            mQueueManager.setPlaylist(Collections.<Long>emptyList(), -1);
        }
        if (mAudioManager != null) {
            try {
                mAudioManager.abandonAudioFocus(this);
                mHasAudioFocus = false;
            } catch (Exception ignored) {}
        }
        try {
            stopForeground(true);
        } catch (Exception ignored) {}
        try {
            if (mRemoteControlClient != null) {
                mRemoteControlClient.setPlaybackState(RemoteControlClient.PLAYSTATE_STOPPED);
            }
        } catch (Exception ignored) {}
        notifyTrackChanged(null);
        notifyStateChanged();
    }

    public void stopPlaybackAndKill() {
        try {
            saveLastPlayedState();
            mIsPlaying = false;
            if (mCurrentEngine != null) {
                mCurrentEngine.pause();
                mCurrentEngine.release();
                mCurrentEngine = null;
            }
            if (mAudioManager != null) {
                mAudioManager.abandonAudioFocus(this);
                mHasAudioFocus = false;
            }
            stopForeground(true);
            try {
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) nm.cancel(NOTIFICATION_ID);
            } catch (Exception ignored) {}
            stopSelf();
        } catch (Exception ignored) {}
    }

    private void stopPlayback() {
        saveLastPlayedState();
        pause();
        stopForeground(true);
        stopSelf();
    }

    private void updateNotification() {
        Track track = getCurrentTrack();
        if (track == null) return;

        Intent contentIntent = new Intent(this, MainActivity.class);
        contentIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pContentIntent = PendingIntent.getActivity(this, 0, contentIntent, PendingIntent.FLAG_UPDATE_CURRENT);

        // Previous Action
        Intent prevIntent = new Intent(this, PlaybackService.class).setAction(ACTION_PREV);
        PendingIntent pPrevIntent = PendingIntent.getService(this, 1, prevIntent, PendingIntent.FLAG_UPDATE_CURRENT);

        // Play / Pause Action
        Intent playIntent = new Intent(this, PlaybackService.class).setAction(ACTION_TOGGLE_PLAY);
        PendingIntent pPlayIntent = PendingIntent.getService(this, 2, playIntent, PendingIntent.FLAG_UPDATE_CURRENT);

        // Next Action
        Intent nextIntent = new Intent(this, PlaybackService.class).setAction(ACTION_NEXT);
        PendingIntent pNextIntent = PendingIntent.getService(this, 3, nextIntent, PendingIntent.FLAG_UPDATE_CURRENT);

        // Use Support-v4 NotificationCompat (strictly compatible with API 18 and support 21.0.3)
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this)
                .setSmallIcon(R.drawable.ic_launcher_placeholder)
                .setContentTitle(track.getTitle())
                .setContentText(track.getArtist() + " • " + track.getFormat())
                .setContentIntent(pContentIntent)
                .setOngoing(mIsPlaying)
                .addAction(R.drawable.ic_prev, "Prev", pPrevIntent)
                .addAction(mIsPlaying ? R.drawable.ic_pause_white : R.drawable.ic_play_white,
                           mIsPlaying ? "Pause" : "Play", pPlayIntent)
                .addAction(R.drawable.ic_next, "Next", pNextIntent);

        // Load thumbnail for notification
        Bitmap art = AlbumArtHelper.getInstance(this).loadArt(track.getPath(), 64);
        if (art != null) {
            builder.setLargeIcon(art);
        }

        Notification notification = builder.build();
        startForeground(NOTIFICATION_ID, notification);
    }

    private void updateRemoteControlClient(Track track) {
        if (mRemoteControlClient == null || track == null) return;
        try {
            RemoteControlClient.MetadataEditor editor = mRemoteControlClient.editMetadata(true);
            editor.putString(MediaMetadataRetriever.METADATA_KEY_TITLE, track.getTitle());
            editor.putString(MediaMetadataRetriever.METADATA_KEY_ARTIST, track.getArtist());
            editor.putString(MediaMetadataRetriever.METADATA_KEY_ALBUM, track.getAlbum());
            editor.putLong(MediaMetadataRetriever.METADATA_KEY_DURATION, track.getDuration());

            Bitmap art = AlbumArtHelper.getInstance(this).loadArt(track.getPath(), 128);
            if (art != null) {
                editor.putBitmap(RemoteControlClient.MetadataEditor.BITMAP_KEY_ARTWORK, art);
            }
            editor.apply();

            mRemoteControlClient.setPlaybackState(
                    mIsPlaying ? RemoteControlClient.PLAYSTATE_PLAYING : RemoteControlClient.PLAYSTATE_PAUSED);
        } catch (Exception ignored) {}
    }

    private void requestAudioFocus() {
        if (!mHasAudioFocus && mAudioManager != null) {
            int res = mAudioManager.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            mHasAudioFocus = (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED);
        }
    }

    @Override
    public void onAudioFocusChange(int focusChange) {
        switch (focusChange) {
            case AudioManager.AUDIOFOCUS_LOSS:
                pause();
                mHasAudioFocus = false;
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                pause();
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                if (mCurrentEngine != null) {
                    mCurrentEngine.setVolume(0.2f);
                }
                break;
            case AudioManager.AUDIOFOCUS_GAIN:
                mHasAudioFocus = true;
                if (mCurrentEngine != null) {
                    mCurrentEngine.setVolume(1.0f);
                    play();
                }
                break;
        }
    }

    @Override
    public void onPrepared(long durationMs) {
        if (mCurrentEngine != null) {
            mIsPlaying = mCurrentEngine.isPlaying();
        }
        Track current = getCurrentTrack();
        if (current != null && durationMs > 0 && current.getDuration() <= 0) {
            current.setDuration(durationMs);
            updateRemoteControlClient(current);
            notifyTrackChanged(current);
        }
        updateNotification();
        notifyStateChanged();
    }

    @Override
    public void onTrackCompleted() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mMainHandler.removeCallbacks(mAutoAdvanceRunnable);
            mMainHandler.post(mAutoAdvanceRunnable);
            return;
        }
        countCurrentTrackOnce(getCurrentTrack());
        mPlayCountHandler.removeCallbacks(mPlayCountRunnable);
        if (mSleepSongsRemaining > 0) {
            mSleepSongsRemaining--;
            if (mSleepSongsRemaining == 0) {
                pause();
                cancelSleepTimer();
                Toast.makeText(this, "Sleep timer: stopped playback", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        playNextTrack(true);
    }

    @Override
    public void onError(String message, Throwable t) {
        Log.e(TAG, "AudioEngine error: " + message, t);
        mIsPlaying = false;
        updateNotification();
        notifyStateChanged();
    }

    private void notifyTrackChanged(Track track) {
        Intent intent = new Intent(BROADCAST_TRACK_CHANGED);
        intent.putExtra("track", track);
        sendBroadcast(intent);
    }

    private void notifyStateChanged() {
        Intent intent = new Intent(BROADCAST_STATE_CHANGED);
        intent.putExtra("isPlaying", mIsPlaying);
        sendBroadcast(intent);
    }

    @Override
    public void onDestroy() {
        mPlayCountHandler.removeCallbacksAndMessages(null);
        try { mStatsStore.close(); } catch (Exception ignored) { }
        super.onDestroy();
        cancelSleepTimer();
        saveLastPlayedState();
        try {
            unregisterReceiver(mNoisyReceiver);
            if (mRemoteControlClient != null) {
                mAudioManager.unregisterRemoteControlClient(mRemoteControlClient);
            }
            if (mMediaButtonReceiverComponent != null) {
                mAudioManager.unregisterMediaButtonEventReceiver(mMediaButtonReceiverComponent);
            }
        } catch (Exception ignored) {}

        if (mMediaPlayerEngine != null) mMediaPlayerEngine.release();
        if (mOpusEngine != null) mOpusEngine.release();
    }

    public void saveLastPlayedState() {
        saveLastPlayedState(getCurrentPosition());
    }

    public void saveLastPlayedState(long explicitPositionMs) {
        Track current = getCurrentTrack();
        if (current != null && current.getPath() != null) {
            try {
                SharedPreferences sp = getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE);
                sp.edit()
                        .putString(PREF_LAST_TRACK_PATH, current.getPath())
                        .putLong(PREF_LAST_POSITION_MS, explicitPositionMs)
                        .commit();
            } catch (Exception ignored) {}
        }
    }

    public static String getLastPlayedTrackPath(Context context) {
        if (context == null) return null;
        try {
            SharedPreferences sp = context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE);
            return sp.getString(PREF_LAST_TRACK_PATH, null);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static long getLastPlayedPosition(Context context) {
        if (context == null) return 0;
        try {
            SharedPreferences sp = context.getSharedPreferences(MusicScanner.PREF_NAME, Context.MODE_PRIVATE);
            return sp.getLong(PREF_LAST_POSITION_MS, 0);
        } catch (Exception ignored) {
            return 0;
        }
    }
}
