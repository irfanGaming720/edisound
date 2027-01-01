package com.edisound.player.engine;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.Process;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Silent sidecar PCM analyzer for MediaPlayerEngine (MP3, FLAC, M4A, OGG, WAV).
 * Decodes real PCM frames synced to MediaPlayer's current playback timestamp and runs
 * the EXACT same 1024-pt Hann-windowed Radix-2 FFT + WebAudio dB scaling (-88dB..-24dB)
 * used by OpusAudioTrackEngine.
 *
 * Audio playback remains 100% on MediaPlayerEngine for maximum legacy stability.
 */
public class SidecarPcmAnalyzer {
    private static final String TAG = "SidecarPcmAnalyzer";

    public interface PositionProvider {
        long getPositionMs();
        boolean isPlaying();
    }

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

    private volatile boolean mRunning = false;
    private volatile boolean mHasData = false;
    private Thread mWorker;
    private String mFilePath;
    private PositionProvider mPositionProvider;
    private volatile long mLastSeekTargetMs = -1L;

    public SidecarPcmAnalyzer() {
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

    public synchronized void start(final String filePath, final PositionProvider provider) {
        stop();
        if (filePath == null || provider == null) return;
        File f = new File(filePath);
        if (!f.exists()) return;

        mFilePath = filePath;
        mPositionProvider = provider;
        mRunning = true;
        mHasData = false;
        mLastSeekTargetMs = -1L;
        resetBuffers();

        mWorker = new Thread(new Runnable() {
            @Override
            public void run() {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                String lower = filePath.toLowerCase(java.util.Locale.US);
                try {
                    if (lower.endsWith(".wav")) {
                        runWavLoop(filePath);
                    } else {
                        runMediaCodecLoop(filePath);
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "Sidecar analyzer stopped for " + filePath + ": " + t.getMessage());
                } finally {
                    mHasData = false;
                }
            }
        }, "SidecarPcmAnalyzer");
        mWorker.setDaemon(true);
        mWorker.start();
    }

    public synchronized void notifySeek(long targetMs) {
        mLastSeekTargetMs = Math.max(0L, targetMs);
    }

    public synchronized void stop() {
        mRunning = false;
        mHasData = false;
        Thread t = mWorker;
        mWorker = null;
        if (t != null && t != Thread.currentThread()) {
            t.interrupt();
            try {
                t.join(120);
            } catch (InterruptedException ignored) {}
        }
        resetBuffers();
    }

    private void resetBuffers() {
        synchronized (mVizLock) {
            java.util.Arrays.fill(mVizWave, 0f);
            java.util.Arrays.fill(mVizBands, 0f);
            java.util.Arrays.fill(mVizMetrics, 0f);
            mVizRingWritePos = 0;
            mLpBass = 0f;
            mLpMid = 0f;
        }
    }

    public boolean copyAudioSnapshot(float[] outWave, float[] outBands, float[] outMetrics) {
        if (!mHasData) return false;
        synchronized (mVizLock) {
            if (!mHasData) return false;
            if (mPositionProvider != null && !mPositionProvider.isPlaying()) {
                if (outWave != null) java.util.Arrays.fill(outWave, 0f);
                if (outBands != null) java.util.Arrays.fill(outBands, 0f);
                if (outMetrics != null) java.util.Arrays.fill(outMetrics, 0f);
                return true;
            }
            if (outWave != null) {
                int len = Math.min(outWave.length, VIZ_WAVE_LEN);
                int start = (mVizRingWritePos - len + VIZ_WAVE_LEN) % VIZ_WAVE_LEN;
                int firstPart = Math.min(len, VIZ_WAVE_LEN - start);
                System.arraycopy(mVizWave, start, outWave, 0, firstPart);
                if (firstPart < len) {
                    System.arraycopy(mVizWave, 0, outWave, firstPart, len - firstPart);
                }
            }
            if (outBands != null) {
                int len = Math.min(outBands.length, VIZ_BANDS_LEN);
                System.arraycopy(mVizBands, 0, outBands, 0, len);
            }
            if (outMetrics != null) {
                int len = Math.min(outMetrics.length, 4);
                System.arraycopy(mVizMetrics, 0, outMetrics, 0, len);
            }
            return true;
        }
    }

    private void runMediaCodecLoop(String filePath) throws IOException {
        MediaExtractor extractor = null;
        MediaCodec codec = null;
        try {
            extractor = new MediaExtractor();
            extractor.setDataSource(filePath);
            int trackIndex = -1;
            MediaFormat format = null;
            String mime = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String m = f.getString(MediaFormat.KEY_MIME);
                if (m != null && m.startsWith("audio/")) {
                    trackIndex = i;
                    format = f;
                    mime = m;
                    break;
                }
            }
            if (trackIndex < 0 || format == null || mime == null) {
                Log.w(TAG, "No audio track found in " + filePath);
                return;
            }

            extractor.selectTrack(trackIndex);
            int sampleRate = format.containsKey(MediaFormat.KEY_SAMPLE_RATE)
                    ? format.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 44100;
            int channels = format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
                    ? format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 2;
            if (sampleRate <= 0) sampleRate = 44100;
            if (channels <= 0) channels = 2;

            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(format, null, null, 0);
            codec.start();

            Log.i(TAG, "MediaCodec sidecar started: mime=" + mime + " sr=" + sampleRate + " ch=" + channels);

            ByteBuffer[] inputBuffers = codec.getInputBuffers();
            ByteBuffer[] outputBuffers = codec.getOutputBuffers();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            short[] pcmScratch = new short[4096];
            byte[] byteScratch = new byte[8192];
            boolean inputDone = false;

            while (mRunning) {
                if (mPositionProvider == null || !mPositionProvider.isPlaying()) {
                    try { Thread.sleep(35); } catch (InterruptedException e) { break; }
                    continue;
                }

                long playPosMs = mPositionProvider.getPositionMs();
                long explicitSeek = mLastSeekTargetMs;
                if (explicitSeek >= 0L) {
                    mLastSeekTargetMs = -1L;
                    extractor.seekTo(explicitSeek * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
                    codec.flush();
                    inputDone = false;
                }

                if (!inputDone) {
                    int inIdx = codec.dequeueInputBuffer(5000);
                    if (inIdx >= 0) {
                        ByteBuffer inBuf = inputBuffers[inIdx];
                        inBuf.clear();
                        int sampleSize = extractor.readSampleData(inBuf, 0);
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            long sampleTimeUs = extractor.getSampleTime();
                            codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs, 0);
                            extractor.advance();
                        }
                    }
                }

                int outIdx = codec.dequeueOutputBuffer(info, 5000);
                if (outIdx >= 0) {
                    long frameMs = info.presentationTimeUs / 1000L;
                    long currentPlayMs = mPositionProvider.getPositionMs();
                    long diffMs = frameMs - currentPlayMs;

                    if (diffMs < -250L) {
                        // We fell behind playback: seek ahead cleanly
                        codec.releaseOutputBuffer(outIdx, false);
                        extractor.seekTo(currentPlayMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
                        codec.flush();
                        inputDone = false;
                        continue;
                    }

                    if (info.size > 0) {
                        ByteBuffer outBuf = outputBuffers[outIdx];
                        outBuf.position(info.offset);
                        outBuf.limit(info.offset + info.size);
                        int bytesToRead = Math.min(info.size, byteScratch.length);
                        // Align to 2-byte PCM sample
                        bytesToRead &= ~1;
                        outBuf.get(byteScratch, 0, bytesToRead);
                        int samples = bytesToRead / 2;
                        if (samples > pcmScratch.length) {
                            pcmScratch = new short[samples];
                        }
                        ByteBuffer.wrap(byteScratch, 0, bytesToRead)
                                .order(ByteOrder.LITTLE_ENDIAN)
                                .asShortBuffer()
                                .get(pcmScratch, 0, samples);
                        int frames = samples / channels;
                        if (frames > 0) {
                            updateTelemetry(pcmScratch, frames, channels, sampleRate);
                            mHasData = true;
                        }
                    }

                    codec.releaseOutputBuffer(outIdx, false);

                    // Pace decoding closely to real MediaPlayer timestamp
                    if (diffMs > 18L) {
                        long sleepMs = Math.min(diffMs - 10L, 45L);
                        try { Thread.sleep(sleepMs); } catch (InterruptedException e) { break; }
                    }
                } else if (outIdx == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) {
                    outputBuffers = codec.getOutputBuffers();
                } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat outFmt = codec.getOutputFormat();
                    if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    }
                    if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    }
                }
            }
        } finally {
            if (codec != null) {
                try { codec.stop(); } catch (Throwable ignored) {}
                try { codec.release(); } catch (Throwable ignored) {}
            }
            if (extractor != null) {
                try { extractor.release(); } catch (Throwable ignored) {}
            }
        }
    }

    private void runWavLoop(String filePath) throws IOException {
        RandomAccessFile raf = null;
        try {
            raf = new RandomAccessFile(filePath, "r");
            if (raf.length() < 44) return;
            byte[] header = new byte[12];
            raf.readFully(header);
            if (header[0] != 'R' || header[1] != 'I' || header[2] != 'F' || header[3] != 'F'
                    || header[8] != 'W' || header[9] != 'A' || header[10] != 'V' || header[11] != 'E') {
                runMediaCodecLoop(filePath);
                return;
            }

            int sampleRate = 44100;
            int channels = 2;
            int bitsPerSample = 16;
            long dataOffset = -1L;
            long dataSize = 0L;
            byte[] chunkHdr = new byte[8];

            while (raf.getFilePointer() + 8 <= raf.length()) {
                raf.readFully(chunkHdr);
                String id = new String(chunkHdr, 0, 4, "US-ASCII");
                int sz = ByteBuffer.wrap(chunkHdr, 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
                if (sz < 0) break;
                if ("fmt ".equals(id) && sz >= 16) {
                    byte[] fmt = new byte[16];
                    raf.readFully(fmt);
                    ByteBuffer fb = ByteBuffer.wrap(fmt).order(ByteOrder.LITTLE_ENDIAN);
                    int audioFmt = fb.getShort() & 0xFFFF;
                    channels = fb.getShort() & 0xFFFF;
                    sampleRate = fb.getInt();
                    fb.getInt(); // byteRate
                    fb.getShort(); // blockAlign
                    bitsPerSample = fb.getShort() & 0xFFFF;
                    if (sz > 16) raf.seek(raf.getFilePointer() + (sz - 16));
                    if (audioFmt != 1 || bitsPerSample != 16 || channels <= 0 || sampleRate <= 0) {
                        raf.close();
                        raf = null;
                        runMediaCodecLoop(filePath);
                        return;
                    }
                } else if ("data".equals(id)) {
                    dataOffset = raf.getFilePointer();
                    dataSize = sz;
                    break;
                } else {
                    raf.seek(raf.getFilePointer() + sz + (sz & 1));
                }
            }

            if (dataOffset < 0 || dataSize <= 0) return;
            Log.i(TAG, "WAV sidecar started: sr=" + sampleRate + " ch=" + channels);

            final int frameBytes = channels * 2;
            final int readFrames = 1024;
            byte[] buf = new byte[readFrames * frameBytes];
            short[] pcm = new short[readFrames * channels];

            while (mRunning) {
                if (mPositionProvider == null || !mPositionProvider.isPlaying()) {
                    try { Thread.sleep(35); } catch (InterruptedException e) { break; }
                    continue;
                }
                long posMs = mPositionProvider.getPositionMs();
                long bytePos = (posMs * sampleRate / 1000L) * frameBytes;
                if (bytePos < 0 || bytePos >= dataSize) {
                    try { Thread.sleep(30); } catch (InterruptedException e) { break; }
                    continue;
                }
                int toRead = (int) Math.min(buf.length, dataSize - bytePos);
                toRead -= (toRead % frameBytes);
                if (toRead <= 0) {
                    try { Thread.sleep(30); } catch (InterruptedException e) { break; }
                    continue;
                }
                raf.seek(dataOffset + bytePos);
                raf.readFully(buf, 0, toRead);
                int samples = toRead / 2;
                ByteBuffer.wrap(buf, 0, toRead)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .asShortBuffer()
                        .get(pcm, 0, samples);
                updateTelemetry(pcm, samples / channels, channels, sampleRate);
                mHasData = true;
                try { Thread.sleep(20); } catch (InterruptedException e) { break; }
            }
        } finally {
            if (raf != null) {
                try { raf.close(); } catch (Throwable ignored) {}
            }
        }
    }

    /**
     * Exact same DSP / FFT algorithm as OpusAudioTrackEngine.updateAudioTelemetry():
     * - 1-pole crossover RMS / bass / mid / high
     * - 2048-sample continuous waveform ring buffer
     * - 1024-pt Hann-windowed Radix-2 Cooley-Tukey FFT
     * - WebAudio AnalyserNode dB scaling (-88dB .. -24dB) with 0.58/0.42 smoothing
     */
    private void updateTelemetry(short[] pcm, int frames, int channels, int sampleRate) {
        if (frames <= 0) return;

        double sumSq = 0.0;
        double bassSq = 0.0;
        double midSq = 0.0;
        double highSq = 0.0;
        float lpBass = mLpBass;
        float lpMid = mLpMid;

        final float alphaBass = Math.min(0.25f, (float) (2.0 * Math.PI * 250.0 / Math.max(8000, sampleRate)));
        final float alphaMid = Math.min(0.85f, (float) (2.0 * Math.PI * 4000.0 / Math.max(8000, sampleRate)));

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
            // 512 true FFT bins scaled in WebAudio AnalyserNode dB range (-88dB .. -24dB)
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
}
