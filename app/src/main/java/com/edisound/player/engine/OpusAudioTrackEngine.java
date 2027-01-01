package com.edisound.player.engine;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.ParcelFileDescriptor;
import android.os.Process;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

/**
 * High-performance Audio Engine for Ogg Opus decoding and playback using AudioTrack.
 * Utilizes FileDescriptor streaming via libopusfile custom callbacks for BlackBerry 10
 * sandbox isolation bypass.
 */
public class OpusAudioTrackEngine implements AudioEngine {
    private static final String TAG = "OpusAudioTrackEngine";

    // 4096 shorts = 2048 stereo 16-bit PCM frames
    private static final int BUFFER_SAMPLES = 4096;

    // Reusable PCM buffer allocated ONCE to eliminate Dalvik GC churn
    private final short[] mPcmBuffer = new short[BUFFER_SAMPLES];

    private final OpusDecoder mDecoder;
    private AudioTrack mAudioTrack;
    private Thread mPlaybackThread;
    private Callback mCallback;

    private ParcelFileDescriptor mPfd = null;
    private FileInputStream mFis = null;

    private final Object mLock = new Object();
    private volatile boolean mIsPlaying = false;
    private volatile boolean mIsRunning = false;
    private volatile boolean mIsSeeking = false;
    private volatile long mSeekTargetSample = -1;

    private long mCurrentSamplePosition = 0;
    private int mSampleRate = 48000;
    private int mChannels = 2;
    private long mDurationMs = 0;
    private float mVolume = 1.0f;

    // Zero-allocation real-time 1024-pt Radix-2 FFT telemetry for Market Visualizer (512 true bins)
    private static final int FFT_N = 1024;
    private static final int VIZ_WAVE_LEN = 2048;
    private static final int VIZ_BANDS_LEN = 512;
    private final float[] mVizWave = new float[VIZ_WAVE_LEN];
    private final float[] mVizBands = new float[VIZ_BANDS_LEN];
    private final float[] mVizMetrics = new float[4]; // [rms, bass, mid, high]
    private int mVizRingWritePos = 0;
    private final float[] mFftRe = new float[FFT_N];
    private final float[] mFftIm = new float[FFT_N];
    private final float[] mHannWindow = new float[FFT_N];
    private final float[] mTwiddleCos = new float[FFT_N / 2];
    private final float[] mTwiddleSin = new float[FFT_N / 2];
    private final int[] mBitRev = new int[FFT_N];
    private final Object mVizLock = new Object();
    private float mLpBass = 0f;
    private float mLpMid = 0f;

    public OpusAudioTrackEngine() {
        mDecoder = new OpusDecoder();
        for (int n = 0; n < FFT_N; n++) {
            mHannWindow[n] = (float) (0.5 * (1.0 - Math.cos((2.0 * Math.PI * n) / (FFT_N - 1))));
            int rev = 0;
            int x = n;
            for (int b = 0; b < 10; b++) { // log2(1024) = 10
                rev = (rev << 1) | (x & 1);
                x >>= 1;
            }
            mBitRev[n] = rev;
        }
        for (int k = 0; k < FFT_N / 2; k++) {
            double angle = -2.0 * Math.PI * k / FFT_N;
            mTwiddleCos[k] = (float) Math.cos(angle);
            mTwiddleSin[k] = (float) Math.sin(angle);
        }
    }

    public boolean canDecode(String filePath) {
        if (!OpusDecoder.isNativeLoaded()) return false;
        File f = new File(filePath);
        return f.exists();
    }

    @Override
    public void load(String filePath) throws IOException {
        release();
        closeDescriptors();

        File file = new File(filePath);
        if (!file.exists()) {
            throw new IOException("Opus file does not exist: " + filePath);
        }

        if (!OpusDecoder.isNativeLoaded()) {
            throw new IOException("Native libopus_edisound is not available to decode OPUS.");
        }

        boolean opened = false;
        Exception fdException = null;

        // Primary: Open via ParcelFileDescriptor for BlackBerry 10 sandbox bypass
        try {
            mFis = new FileInputStream(file);
            mPfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
            int rawFd = mPfd.getFd();
            long fileLength = file.length();
            Log.i(TAG, "Opening Opus file via FileDescriptor (rawFd=" + rawFd + ", len=" + fileLength + "): " + filePath);
            opened = mDecoder.openFd(rawFd, 0, fileLength);
        } catch (Exception e) {
            fdException = e;
            Log.w(TAG, "Failed opening via ParcelFileDescriptor: " + e.getMessage());
        }

        // Secondary fallback: Direct path
        if (!opened) {
            Log.w(TAG, "openFd failed or threw exception, attempting fallback nativeOpen(path): " + filePath);
            opened = mDecoder.open(filePath);
        }

        if (!opened) {
            closeDescriptors();
            String errDetail = (fdException != null) ? " (FD error: " + fdException.getMessage() + ")" : "";
            throw new IOException("Failed to open and decode Opus stream via JNI: " + filePath + errDetail);
        }

        mSampleRate = mDecoder.getSampleRate();
        mChannels = mDecoder.getChannels();
        mDurationMs = mDecoder.getDurationMs();
        mCurrentSamplePosition = 0;

        int channelConfig = (mChannels == 1)
                ? AudioFormat.CHANNEL_OUT_MONO
                : AudioFormat.CHANNEL_OUT_STEREO;

        try {
            int minBufferSize = AudioTrack.getMinBufferSize(
                    mSampleRate,
                    channelConfig,
                    AudioFormat.ENCODING_PCM_16BIT);
            if (minBufferSize <= 0) throw new IOException("AudioTrack returned an invalid buffer size: " + minBufferSize);
            int bufferSize = Math.max(minBufferSize * 2, BUFFER_SAMPLES * 4);
            mAudioTrack = new AudioTrack(
                    AudioManager.STREAM_MUSIC,
                    mSampleRate,
                    channelConfig,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                    AudioTrack.MODE_STREAM);
            if (mAudioTrack.getState() != AudioTrack.STATE_INITIALIZED) {
                release();
                throw new IOException("AudioTrack failed to initialize");
            }
        } catch (IllegalStateException error) {
            release();
            throw new IOException("AudioTrack is not ready for playback", error);
        } catch (IllegalArgumentException error) {
            release();
            throw new IOException("Unsupported AudioTrack format", error);
        }

        setVolume(mVolume);

        if (mCallback != null) {
            mCallback.onPrepared(mDurationMs);
        }

        startPlaybackThread();
    }

    private void startPlaybackThread() {
        mIsRunning = true;
        mPlaybackThread = new Thread(new Runnable() {
            @Override
            public void run() {
                Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO);
                int zeroReadCount = 0;
                long totalShortsPlayed = 0;

                while (mIsRunning) {
                    synchronized (mLock) {
                        while (!mIsPlaying && mIsRunning) {
                            try {
                                mLock.wait();
                            } catch (InterruptedException e) {
                                if (!mIsRunning) return;
                            }
                        }
                    }

                    if (!mIsRunning) break;

                    if (mIsSeeking) {
                        try {
                            synchronized (mLock) {
                                if (mSeekTargetSample >= 0) {
                                    mDecoder.seek(mSeekTargetSample);
                                    mCurrentSamplePosition = mSeekTargetSample;
                                    mSeekTargetSample = -1;
                                }
                                if (mAudioTrack != null && mAudioTrack.getState() == AudioTrack.STATE_INITIALIZED) {
                                    mAudioTrack.flush();
                                }

                                mIsSeeking = false;
                            }
                        } catch (RuntimeException error) {
                            reportAudioTrackFailure(error);
                            break;
                        }
                    }

                    // Ensure AudioTrack is actively playing before feeding PCM data
                    try {
                        if (mAudioTrack != null && mAudioTrack.getState() == AudioTrack.STATE_INITIALIZED) {
                            if (mAudioTrack.getPlayState() != AudioTrack.PLAYSTATE_PLAYING) {
                                mAudioTrack.play();
                            }
                        }
                    } catch (IllegalStateException error) {
                        reportAudioTrackFailure(error);
                        break;
                    }

                    int shortsRead = mDecoder.read(mPcmBuffer, BUFFER_SAMPLES);
                    if (shortsRead > 0) {
                        zeroReadCount = 0;
                        analyzePcmFrame(mPcmBuffer, shortsRead);
                        try {
                            if (mAudioTrack != null && mAudioTrack.getState() == AudioTrack.STATE_INITIALIZED) {
                                int written = mAudioTrack.write(mPcmBuffer, 0, shortsRead);
                                if (written > 0) {
                                    totalShortsPlayed += written;
                                    mCurrentSamplePosition += (written / mChannels);
                                } else if (written < 0) {
                                    reportAudioTrackFailure(new IllegalStateException("AudioTrack.write returned " + written));
                                    break;
                                }
                            }
                    } catch (RuntimeException error) {
                            reportAudioTrackFailure(error);
                            break;
                        }
                    } else if (shortsRead == 0) {
                        zeroReadCount++;
                        if (zeroReadCount >= 3 || (mDurationMs > 0 && (mCurrentSamplePosition * 1000 / mSampleRate) >= (mDurationMs - 1500))) {
                            // True EOF reached
                            Log.i(TAG, "Opus playback completed (totalShortsPlayed=" + totalShortsPlayed + ")");
                            mIsPlaying = false;
                            mIsRunning = false;
                            if (mCurrentSamplePosition > 0 || totalShortsPlayed > 0) {
                                if (mCallback != null) {
                                    mCallback.onTrackCompleted();
                                }
                            } else {
                                if (mCallback != null) {
                                    mCallback.onError("Opus stream ended with zero samples decoded", null);
                                }
                            }
                            break;
                        }
                        try {
                            Thread.sleep(10);
                        } catch (InterruptedException ignored) {}
                    } else {
                        // Error condition (shortsRead < 0)
                        Log.e(TAG, "Opus decoding error: shortsRead=" + shortsRead);
                        mIsPlaying = false;
                        mIsRunning = false;
                        if (mCallback != null) {
                            mCallback.onError("Opus decode error: code=" + shortsRead, null);
                        }
                        break;
                    }
                }
            }
        }, "EdiSound-OpusWorker");
        mPlaybackThread.start();
    }

    private void reportAudioTrackFailure(RuntimeException error) {
        Log.e(TAG, "AudioTrack left its initialized state", error);
        mIsPlaying = false;
        mIsRunning = false;
        if (mCallback != null) mCallback.onError("Audio output became unavailable", error);
    }

    @Override
    public void play() {
        if (!mIsPlaying) {
            mIsPlaying = true;
            if (mAudioTrack != null && mAudioTrack.getState() == AudioTrack.STATE_INITIALIZED) {
                try {
                    mAudioTrack.play();
                } catch (Exception ignored) {}
            }
            synchronized (mLock) {
                mLock.notifyAll();
            }
        }
    }

    @Override
    public void pause() {
        if (mIsPlaying) {
            mIsPlaying = false;
            resetVizSnapshot();
            if (mAudioTrack != null && mAudioTrack.getState() == AudioTrack.STATE_INITIALIZED) {
                try {
                    mAudioTrack.pause();
                } catch (Exception ignored) {}
            }
        }
    }

    @Override
    public void seekTo(long positionMs) {
        if (mSampleRate > 0) {
            long targetSample = (positionMs * mSampleRate) / 1000;
            synchronized (mLock) {
                mSeekTargetSample = targetSample;
                mIsSeeking = true;
                if (!mIsPlaying) {
                    mDecoder.seek(mSeekTargetSample);
                    mCurrentSamplePosition = mSeekTargetSample;
                    mSeekTargetSample = -1;
                    mIsSeeking = false;
                    if (mAudioTrack != null && mAudioTrack.getState() == AudioTrack.STATE_INITIALIZED) {
                        mAudioTrack.flush();
                    }
                } else {
                    mLock.notifyAll();
                }
            }
        }
    }

    @Override
    public long getCurrentPosition() {
        if (mSampleRate <= 0) return 0;
        return (mCurrentSamplePosition * 1000) / mSampleRate;
    }

    @Override
    public long getDuration() {
        return mDurationMs;
    }

    @Override
    public boolean isPlaying() {
        return mIsPlaying;
    }

    @Override
    public void setVolume(float volume) {
        mVolume = volume;
        if (mAudioTrack != null && mAudioTrack.getState() == AudioTrack.STATE_INITIALIZED) {
            try {
                mAudioTrack.setStereoVolume(volume, volume);
            } catch (Exception ignored) {}
        }
    }

    private void closeDescriptors() {
        if (mPfd != null) {
            try {
                mPfd.close();
            } catch (Exception ignored) {}
            mPfd = null;
        }
        if (mFis != null) {
            try {
                mFis.close();
            } catch (Exception ignored) {}
            mFis = null;
        }
    }

    private void resetVizSnapshot() {
        synchronized (mVizLock) {
            mVizRingWritePos = 0;
            for (int i = 0; i < VIZ_WAVE_LEN; i++) mVizWave[i] = 0f;
            for (int i = 0; i < VIZ_BANDS_LEN; i++) mVizBands[i] = 0f;
            for (int i = 0; i < 4; i++) mVizMetrics[i] = 0f;
        }
    }

    private void analyzePcmFrame(short[] pcm, int shortsRead) {
        if (shortsRead <= 0) return;
        int channels = (mChannels > 0) ? mChannels : 2;
        int frames = shortsRead / channels;
        if (frames <= 0) return;

        double sumSq = 0.0;
        double bassSq = 0.0;
        double midSq = 0.0;
        double highSq = 0.0;
        float lpBass = mLpBass;
        float lpMid = mLpMid;

        // 1-pole crossover coefficients at 48 kHz: ~250 Hz (alpha=0.032) and ~4 kHz (alpha=0.41)
        final float alphaBass = 0.032f;
        final float alphaMid = 0.41f;

        for (int f = 0; f < frames; f++) {
            int idx = f * channels;
            float mono = (channels >= 2)
                    ? ((pcm[idx] + pcm[idx + 1]) * 0.5f) / 32768.0f
                    : (pcm[idx] / 32768.0f);
            lpBass += alphaBass * (mono - lpBass);
            lpMid += alphaMid * (mono - lpMid);
            float midSample = lpMid - lpBass;
            float highSample = mono - lpMid;

            sumSq += mono * mono;
            bassSq += lpBass * lpBass;
            midSq += midSample * midSample;
            highSq += highSample * highSample;
        }
        mLpBass = lpBass;
        mLpMid = lpMid;

        float rms = Math.min(1.0f, (float) Math.sqrt(sumSq / frames) * 2.4f);
        float bass = Math.min(1.0f, (float) Math.sqrt(bassSq / frames) * 3.0f);
        float mid = Math.min(1.0f, (float) Math.sqrt(midSq / frames) * 3.2f);
        float high = Math.min(1.0f, (float) Math.sqrt(highSq / frames) * 3.8f);

        // Append decoded PCM samples into continuous 2048-sample ring buffer and fill 1024-pt Hann-windowed FFT
        synchronized (mVizLock) {
            for (int f = 0; f < frames; f++) {
                int idx = f * channels;
                float mono = (channels >= 2)
                        ? ((pcm[idx] + pcm[idx + 1]) * 0.5f) / 32768.0f
                        : (pcm[idx] / 32768.0f);
                mVizWave[mVizRingWritePos] = mono;
                mVizRingWritePos = (mVizRingWritePos + 1) % VIZ_WAVE_LEN;
            }
            int fftStart = (mVizRingWritePos - FFT_N + VIZ_WAVE_LEN) % VIZ_WAVE_LEN;
            for (int n = 0; n < FFT_N; n++) {
                float mono = mVizWave[(fftStart + n) % VIZ_WAVE_LEN];
                int rev = mBitRev[n];
                mFftRe[rev] = mono * mHannWindow[n];
                mFftIm[rev] = 0f;
            }
        }

        // In-place Radix-2 Cooley-Tukey FFT (10 stages, zero allocations)
        for (int size = 2; size <= FFT_N; size <<= 1) {
            int half = size >> 1;
            int step = FFT_N / size;
            for (int i = 0; i < FFT_N; i += size) {
                int twIdx = 0;
                for (int j = 0; j < half; j++) {
                    int even = i + j;
                    int odd = even + half;
                    float cos = mTwiddleCos[twIdx];
                    float sin = mTwiddleSin[twIdx];
                    float oRe = mFftRe[odd];
                    float oIm = mFftIm[odd];
                    float tRe = oRe * cos - oIm * sin;
                    float tIm = oRe * sin + oIm * cos;
                    mFftRe[odd] = mFftRe[even] - tRe;
                    mFftIm[odd] = mFftIm[even] - tIm;
                    mFftRe[even] += tRe;
                    mFftIm[even] += tIm;
                    twIdx += step;
                }
            }
        }

        synchronized (mVizLock) {
            // 512 true FFT bins scaled in WebAudio AnalyserNode dB range (-90dB .. -24dB)
            for (int k = 0; k < VIZ_BANDS_LEN; k++) {
                float re = mFftRe[k];
                float im = mFftIm[k];
                float mag = (float) Math.sqrt(re * re + im * im) / (FFT_N * 0.5f);
                float db = (mag > 1e-6f) ? (float) (20.0 * Math.log10(mag)) : -120.0f;
                float norm = Math.max(0f, Math.min(1f, (db + 88.0f) / 64.0f));
                mVizBands[k] = mVizBands[k] * 0.58f + norm * 0.42f;
            }

            mVizMetrics[0] = rms;
            mVizMetrics[1] = bass;
            mVizMetrics[2] = mid;
            mVizMetrics[3] = high;
        }
    }

    @Override
    public boolean copyAudioSnapshot(float[] outWave128, float[] outBands64, float[] outMetrics4) {
        synchronized (mVizLock) {
            if (!mIsPlaying) {
                if (outWave128 != null) java.util.Arrays.fill(outWave128, 0f);
                if (outBands64 != null) java.util.Arrays.fill(outBands64, 0f);
                if (outMetrics4 != null) java.util.Arrays.fill(outMetrics4, 0f);
                return true;
            }
            if (outWave128 != null) {
                int len = Math.min(outWave128.length, VIZ_WAVE_LEN);
                int start = (mVizRingWritePos - len + VIZ_WAVE_LEN) % VIZ_WAVE_LEN;
                int firstPart = Math.min(len, VIZ_WAVE_LEN - start);
                System.arraycopy(mVizWave, start, outWave128, 0, firstPart);
                if (firstPart < len) {
                    System.arraycopy(mVizWave, 0, outWave128, firstPart, len - firstPart);
                }
            }
            if (outBands64 != null) {
                int len = Math.min(outBands64.length, VIZ_BANDS_LEN);
                System.arraycopy(mVizBands, 0, outBands64, 0, len);
            }
            if (outMetrics4 != null) {
                int len = Math.min(outMetrics4.length, 4);
                System.arraycopy(mVizMetrics, 0, outMetrics4, 0, len);
            }
            return true;
        }
    }

    @Override
    public int getAudioSessionId() {
        if (mAudioTrack != null && mAudioTrack.getState() == AudioTrack.STATE_INITIALIZED) {
            try {
                return mAudioTrack.getAudioSessionId();
            } catch (Throwable ignored) {}
        }
        return 0;
    }

    @Override
    public void release() {
        mIsRunning = false;
        mIsPlaying = false;
        synchronized (mLock) {
            mLock.notifyAll();
        }
        if (mPlaybackThread != null) {
            if (mPlaybackThread != Thread.currentThread()) {
                mPlaybackThread.interrupt();
                try {
                    mPlaybackThread.join(200);
                } catch (InterruptedException ignored) {}
            }
            mPlaybackThread = null;
        }
        if (mAudioTrack != null) {
            try {
                mAudioTrack.stop();
                mAudioTrack.release();
            } catch (Exception ignored) {}
            mAudioTrack = null;
        }
        mDecoder.close();
        closeDescriptors();

    }

    @Override
    public void setCallback(Callback callback) {
        this.mCallback = callback;
    }
}
