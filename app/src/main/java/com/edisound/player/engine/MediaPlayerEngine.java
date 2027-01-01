package com.edisound.player.engine;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.PowerManager;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

/**
 * Standard MediaPlayer engine for formats natively supported in Android 4.3 (MP3, FLAC, WAV, AAC).
 */
public class MediaPlayerEngine implements AudioEngine,
        MediaPlayer.OnPreparedListener,
        MediaPlayer.OnCompletionListener,
        MediaPlayer.OnErrorListener {

    private final Context mContext;
    private MediaPlayer mMediaPlayer;
    private FileInputStream mCurrentFis;
    private Callback mCallback;
    private boolean mIsPrepared = false;
    private boolean mAutoPlay = false;
    private long mDuration = 0;
    private long mPendingSeekMs = -1;
    private float mRequestedVolume = 1.0f;
    private final SidecarPcmAnalyzer mSidecarAnalyzer = new SidecarPcmAnalyzer();
    private String mLoadedFilePath = null;

    public MediaPlayerEngine(Context context) {
        this.mContext = context;
        initPlayer();
    }

    private void initPlayer() {
        if (mMediaPlayer != null) {
            try {
                mMediaPlayer.setOnPreparedListener(null);
                mMediaPlayer.setOnCompletionListener(null);
                mMediaPlayer.setOnErrorListener(null);
                mMediaPlayer.reset();
                mMediaPlayer.release();
            } catch (Exception ignored) {}
            mMediaPlayer = null;
        }
        if (mCurrentFis != null) {
            try {
                mCurrentFis.close();
            } catch (Exception ignored) {}
            mCurrentFis = null;
        }
        try {
            mMediaPlayer = new MediaPlayer();
            mMediaPlayer.setWakeMode(mContext, PowerManager.PARTIAL_WAKE_LOCK);
            mMediaPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mMediaPlayer.setOnPreparedListener(this);
            mMediaPlayer.setOnCompletionListener(this);
            mMediaPlayer.setOnErrorListener(this);
        } catch (RuntimeException error) {
            Log.e(TAG, "Unable to initialize MediaPlayer", error);
            if (mMediaPlayer != null) {
                try { mMediaPlayer.release(); } catch (RuntimeException ignored) { }
            }
            mMediaPlayer = null;
        }
        mIsPrepared = false;
        mPendingSeekMs = -1;
    }

    private static final String TAG = "MediaPlayerEngine";

    @Override
    public void load(String filePath) throws IOException {
        File file = new File(filePath);
        if (!file.exists()) {
            throw new IOException("File does not exist: " + filePath);
        }

        initPlayer();
        if (mMediaPlayer == null) throw new IOException("MediaPlayer could not be initialized");
        mAutoPlay = false;
        mDuration = 0;

        Exception lastException = null;

        // Strategy 1: Direct absolute path (Fastest and standard on Android 4.3)
        try {
            mMediaPlayer.setDataSource(filePath);
            Log.d(TAG, "setDataSource(path) succeeded for: " + filePath);
        } catch (Exception e1) {
            lastException = e1;
            Log.w(TAG, "setDataSource(path) failed, trying Uri: " + e1.getMessage());

            // Strategy 2: Uri.fromFile(file)
            try {
                mMediaPlayer.reset();
                mMediaPlayer.setDataSource(mContext, Uri.fromFile(file));
                lastException = null;
                Log.d(TAG, "setDataSource(Uri) succeeded for: " + filePath);
            } catch (Exception e2) {
                lastException = e2;
                Log.w(TAG, "setDataSource(Uri) failed, trying FileInputStream FD: " + e2.getMessage());

                // Strategy 3: FileInputStream FileDescriptor
                try {
                    mMediaPlayer.reset();
                    mCurrentFis = new FileInputStream(file);
                    mMediaPlayer.setDataSource(mCurrentFis.getFD());
                    lastException = null;
                    Log.d(TAG, "setDataSource(FD) succeeded for: " + filePath);
                } catch (Exception e3) {
                    lastException = e3;
                    Log.e(TAG, "All data source strategies failed for: " + filePath, e3);
                }
            }
        }

        if (lastException != null) {
            release();
            throw new IOException("Cannot open media file: " + filePath + " (" + lastException.getMessage() + ")", lastException);
        }

        try {
            mMediaPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mMediaPlayer.setOnPreparedListener(this);
            mMediaPlayer.setOnCompletionListener(this);
            mMediaPlayer.setOnErrorListener(this);
            mLoadedFilePath = filePath;
            mSidecarAnalyzer.start(filePath, new SidecarPcmAnalyzer.PositionProvider() {
                @Override
                public long getPositionMs() {
                    return getCurrentPosition();
                }

                @Override
                public boolean isPlaying() {
                    return MediaPlayerEngine.this.isPlaying();
                }
            });
            mMediaPlayer.prepareAsync();
        } catch (RuntimeException error) {
            mIsPrepared = false;
            mAutoPlay = false;
            throw new IOException("MediaPlayer was not ready to prepare this track", error);
        }
    }

    @Override
    public void play() {
        mAutoPlay = true;
        if (mMediaPlayer != null && mIsPrepared) {
            try {
                mMediaPlayer.start();
            } catch (IllegalStateException ignored) {}
        }
    }

    @Override
    public void pause() {
        mAutoPlay = false;
        if (mMediaPlayer != null && mIsPrepared) {
            try {
                if (mMediaPlayer.isPlaying()) {
                    mMediaPlayer.pause();
                }
            } catch (IllegalStateException ignored) {}
        }
    }

    @Override
    public void seekTo(long positionMs) {
        mSidecarAnalyzer.notifySeek(positionMs);
        if (mMediaPlayer != null && mIsPrepared) {
            try {
                mMediaPlayer.seekTo((int) positionMs);
            } catch (IllegalStateException ignored) {}
        } else {
            mPendingSeekMs = positionMs;
        }
    }

    @Override
    public long getCurrentPosition() {
        if (mMediaPlayer != null && mIsPrepared) {
            try {
                return mMediaPlayer.getCurrentPosition();
            } catch (IllegalStateException ignored) {}
        }
        if (mPendingSeekMs >= 0) {
            return mPendingSeekMs;
        }
        return 0;
    }

    @Override
    public long getDuration() {
        if (mMediaPlayer != null && mIsPrepared) {
            try {
                return mMediaPlayer.getDuration();
            } catch (IllegalStateException ignored) {}
        }
        return mDuration;
    }

    @Override
    public boolean isPlaying() {
        if (mMediaPlayer != null && mIsPrepared) {
            try {
                return mMediaPlayer.isPlaying();
            } catch (IllegalStateException ignored) {}
        }
        return false;
    }

    @Override
    public void setVolume(float volume) {
        mRequestedVolume = Math.max(0.0f, Math.min(1.0f, volume));
        applyOutputVolume();
    }

    private void applyOutputVolume() {
        if (mMediaPlayer != null) {
            try {
                mMediaPlayer.setVolume(mRequestedVolume, mRequestedVolume);
            } catch (IllegalStateException ignored) {}
        }
    }

    @Override
    public int getAudioSessionId() {
        if (mMediaPlayer != null) {
            try {
                return mMediaPlayer.getAudioSessionId();
            } catch (Throwable ignored) {}
        }
        return 0;
    }

    @Override
    public boolean copyAudioSnapshot(float[] outWave128, float[] outBands64, float[] outMetrics4) {
        return mSidecarAnalyzer.copyAudioSnapshot(outWave128, outBands64, outMetrics4);
    }

    @Override
    public void release() {
        mSidecarAnalyzer.stop();
        mLoadedFilePath = null;
        if (mMediaPlayer != null) {
            try { mMediaPlayer.setOnPreparedListener(null); } catch (Exception ignored) {}
            try { mMediaPlayer.setOnCompletionListener(null); } catch (Exception ignored) {}
            try { mMediaPlayer.setOnErrorListener(null); } catch (Exception ignored) {}
            try { mMediaPlayer.stop(); } catch (Exception ignored) {}
            try { mMediaPlayer.reset(); } catch (Exception ignored) {}
            try { mMediaPlayer.release(); } catch (Exception ignored) {}
            mMediaPlayer = null;
        }
        if (mCurrentFis != null) {
            try {
                mCurrentFis.close();
            } catch (Exception ignored) {}
            mCurrentFis = null;
        }
        mIsPrepared = false;
        mAutoPlay = false;
        mPendingSeekMs = -1;
    }

    @Override
    public void setCallback(Callback callback) {
        this.mCallback = callback;
    }

    @Override
    public void onPrepared(MediaPlayer mp) {
        if (mp == null || mp != mMediaPlayer) return;
        mIsPrepared = true;
        try {
            mDuration = mp.getDuration();
        } catch (IllegalStateException ignored) {}

        if (mPendingSeekMs >= 0) {
            try {
                mp.seekTo((int) mPendingSeekMs);
            } catch (IllegalStateException ignored) {}
            mPendingSeekMs = -1;
        }

        if (mAutoPlay) {
            try {
                mp.start();
            } catch (IllegalStateException ignored) {}
        }

        if (mCallback != null) {
            mCallback.onPrepared(mDuration);
        }
    }

    @Override
    public void onCompletion(MediaPlayer mp) {
        if (mp == mMediaPlayer && mIsPrepared && mCallback != null) {
            mCallback.onTrackCompleted();
        }
    }

    @Override
    public boolean onError(MediaPlayer mp, int what, int extra) {
        if (mp != mMediaPlayer) return true;
        mIsPrepared = false;
        mAutoPlay = false;
        if (mCallback != null) {
            mCallback.onError("MediaPlayer error: what=" + what + ", extra=" + extra, null);
        }
        return true;
    }
}
