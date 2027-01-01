package com.edisound.player.lyrics;

import android.content.Context;
import android.os.Process;
import android.os.Looper;
import android.util.Base64;

import com.edisound.player.engine.OpusDecoder;
import com.edisound.player.data.FilenameMetadataParser;
import com.edisound.player.model.LyricLine;
import com.edisound.player.model.Track;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Resolves sidecar/cache first, then online synced lyrics, then online plain text. */
public final class LyricsResolver {
    private static final int CONNECT_TIMEOUT_MS = 4000;
    private static final int READ_TIMEOUT_MS = 4000;
    private static final int MAX_RESPONSE_CHARS = 512 * 1024;

    private LyricsResolver() {}

    public enum Provider { LRCLIB, KUGOU, LOCAL }

    public static final class Resolution {
        private final List<LyricLine> syncedLines;
        private final String plainText;

        public Resolution(List<LyricLine> lines, String plain) {
            syncedLines = lines == null ? Collections.<LyricLine>emptyList() : lines;
            plainText = plain;
        }

        public List<LyricLine> getSyncedLines() { return syncedLines; }
        public String getPlainText() { return plainText; }
        public boolean hasSyncedLyrics() { return !syncedLines.isEmpty(); }
    }

    public static List<LyricLine> resolve(Context context, Track track) {
        return resolve(context, track, Provider.LRCLIB);
    }

    public static List<LyricLine> resolve(Context context, Track track, Provider provider) {
        return resolveDetailed(context, track, provider).getSyncedLines();
    }

    public static Resolution resolveDetailed(Context context, Track track, Provider provider) {
        if (context == null || track == null || track.getPath() == null
                || Looper.myLooper() == Looper.getMainLooper()) {
            return new Resolution(Collections.<LyricLine>emptyList(), null);
        }
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
        // Keep the provider argument for existing callers; the fallback order below is fixed.

        // Tier 1: exact adjacent sidecar, including a saved plain-text LRC.
        String localText = readText(sidecarFile(track));
        if (hasText(localText)) return resolutionFromLocalText(localText);

        // Internal named cache is the guaranteed write fallback when storage is read-only.
        File internalLrc = namedCacheFile(context, track);
        String cachedText = readText(internalLrc);
        if (hasText(cachedText)) return resolutionFromLocalText(cachedText);

        // Reuse compatible synchronized caches from earlier EdiSound builds while offline.
        File[] legacyCaches = new File[] {
                cacheFile(context, track, Provider.LRCLIB),
                cacheFile(context, track, null),
                cacheFile(context, track, Provider.KUGOU)
        };
        for (File cachedFile : legacyCaches) {
            List<LyricLine> cachedLines = LrcParser.parse(cachedFile);
            if (!cachedLines.isEmpty()) return new Resolution(cachedLines, null);
        }

        // Tier 2: LRCLIB exact get/search, then KuGou. Accept synced data only when
        // the timestamp parser validates at least one timestamped lyric line.
        String online = fetchFromLrcLib(track);
        List<LyricLine> lines = LrcParser.parse(online);
        if (lines.isEmpty()) {
            online = searchLrcLib(track);
            lines = LrcParser.parse(online);
        }
        if (!lines.isEmpty()) {
            saveOnlineLyrics(context, track, online);
            return new Resolution(lines, null);
        }

        online = fetchFromKuGou(track);
        lines = LrcParser.parse(online);
        if (!lines.isEmpty()) {
            saveOnlineLyrics(context, track, online);
            return new Resolution(lines, null);
        }

        // Tier 3: passive text is queried only after both synced providers fail.
        String plain = readText(plainCacheFile(context, track));
        if (!hasText(plain)) plain = fetchPlainFromLrcLib(context, track);
        if (hasText(plain)) {
            lines = LrcParser.parse(plain);
            saveOnlineLyrics(context, track, plain);
            if (!lines.isEmpty()) return new Resolution(lines, null);
            return new Resolution(Collections.<LyricLine>emptyList(), plain);
        }

        return new Resolution(Collections.<LyricLine>emptyList(), null);
    }

    private static Resolution resolutionFromLocalText(String text) {
        List<LyricLine> lines = LrcParser.parse(text);
        return lines.isEmpty()
                ? new Resolution(Collections.<LyricLine>emptyList(), text.trim())
                : new Resolution(lines, null);
    }

    private static boolean hasText(String text) {
        return text != null && text.trim().length() > 0;
    }

    private static boolean saveOnlineLyrics(Context context, Track track, String text) {
        if (context == null || track == null || !hasText(text)) return false;
        File sidecar = sidecarFile(track);
        if (writeTextAtomically(sidecar, text)) return true;
        return writeTextAtomically(namedCacheFile(context, track), text);
    }

    private static String fetchPlainFromLrcLib(Context context, Track track) {
        File cache = plainCacheFile(context, track);
        String cached = readText(cache);
        if (cached != null && cached.trim().length() > 0) return cached;
        String title = searchTitle(track);
        String artist = searchArtist(track);
        if (title.length() == 0) return null;
        long durationSeconds = Math.round(track.getDuration() / 1000.0d);
        String exactUrl = "https://lrclib.net/api/get?artist_name=" + safeEncode(artist)
                + "&track_name=" + safeEncode(title)
                + (durationSeconds > 0 ? "&duration=" + durationSeconds : "");
        String plain = fetchPlainField(exactUrl, false);
        if (plain == null || plain.trim().length() == 0) {
            String query = title + (artist.length() == 0 ? "" : " " + artist);
            plain = fetchPlainField("https://lrclib.net/api/search?q=" + safeEncode(query), true);
        }
        if (plain != null && plain.trim().length() > 0) writeCache(cache, plain);
        return plain;
    }

    private static File plainCacheFile(Context context, Track track) {
        File directory = new File(context.getApplicationContext().getCacheDir(), "lyrics");
        String fingerprint = track.getPath() + "|" + new File(track.getPath()).lastModified()
                + "|" + new File(track.getPath()).length();
        return new File(directory, digest(fingerprint) + "-plain.txt");
    }

    private static String fetchPlainField(String endpoint, boolean search) {
        HttpURLConnection connection = null;
        InputStream stream = null;
        BufferedReader reader = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "EdiSound Android API 18");
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            stream = connection.getInputStream();
            reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
            String body = readResponse(reader).toString();
            if (!search) return jsonText(new JSONObject(body).optString("plainLyrics", null));
            org.json.JSONArray results = new org.json.JSONArray(body);
            for (int i = 0; i < results.length(); i++) {
                JSONObject item = results.optJSONObject(i);
                String value = item == null ? null : jsonText(item.optString("plainLyrics", null));
                if (value != null && !value.trim().isEmpty() && LrcParser.parse(value).isEmpty()) return value;
            }
            return null;
        } catch (Exception ignored) {
            return null;
        } finally {
            if (reader != null) try { reader.close(); } catch (Exception ignored) { }
            if (stream != null) try { stream.close(); } catch (Exception ignored) { }
            if (connection != null) connection.disconnect();
        }
    }

    private static String jsonText(String value) {
        return value == null || "null".equals(value) || value.trim().length() == 0 ? null : value;
    }

    private static String readText(File file) {
        if (file == null || !file.isFile()) return null;
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(file), "UTF-8"));
            StringBuilder text = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null && text.length() < MAX_RESPONSE_CHARS) text.append(line).append('\n');
            return text.toString();
        } catch (Exception ignored) {
            return null;
        } finally {
            if (reader != null) try { reader.close(); } catch (Exception ignored) { }
        }
    }

    private static File sidecarFile(Track track) {
        String path = track.getPath();
        int dot = path.lastIndexOf('.');
        File sidecar = new File(dot > path.lastIndexOf(File.separator)
                ? path.substring(0, dot) + ".lrc" : path + ".lrc");
        if (sidecar.isFile()) return sidecar;
        String knownPath = track.getLrcPath();
        return knownPath == null ? sidecar : new File(knownPath);
    }

    private static File cacheFile(Context context, Track track, Provider provider) {
        File directory = new File(context.getApplicationContext().getCacheDir(), "lyrics");
        String fingerprint = track.getPath() + "|" + new File(track.getPath()).lastModified()
                + "|" + new File(track.getPath()).length();
        String suffix = provider == null ? "" : (provider == Provider.LRCLIB ? "-lrclib"
                : provider == Provider.KUGOU ? "-kugou" : "-local");
        return new File(directory, digest(fingerprint) + suffix + ".lrc");
    }

    private static File namedCacheFile(Context context, Track track) {
        File directory = new File(context.getApplicationContext().getCacheDir(), "lyrics");
        String name = new File(track.getPath()).getName();
        int dot = name.lastIndexOf('.');
        if (dot > 0) name = name.substring(0, dot);
        return new File(directory, name + ".lrc");
    }

    private static String readEmbeddedLyrics(Track track) {
        String path = track.getPath();
        String lower = path.toLowerCase(Locale.US);
        if (lower.endsWith(".opus") || lower.endsWith(".ogg")) {
            String[] tags = {"SYNCEDLYRICS", "SYNCED_LYRICS", "LYRICS", "LYRIC", "SYLT"};
            for (String tag : tags) {
                try {
                    String value = OpusDecoder.getTagFromFile(path, tag);
                    if (!LrcParser.parse(value).isEmpty()) return value;
                } catch (Throwable ignored) { }
            }
        }

        if (lower.endsWith(".flac")) {
            String value = readFlacVorbisLyrics(path);
            if (!LrcParser.parse(value).isEmpty()) return value;
        }
        if (lower.endsWith(".mp3")) {
            String value = readId3SyncedLyrics(path);
            if (!LrcParser.parse(value).isEmpty()) return value;
        }

        return null;
    }

    /** Reads ID3v2 SYLT frames (synchronized lyrics) from MP3 files. */
    private static String readId3SyncedLyrics(String path) {
        RandomAccessFile file = null;
        try {
            file = new RandomAccessFile(path, "r");
            if (file.length() < 10 || file.read() != 'I' || file.read() != 'D' || file.read() != '3') return null;
            int majorVersion = file.readUnsignedByte();
            if (majorVersion < 3) return null;
            file.readUnsignedByte(); // revision
            file.readUnsignedByte(); // flags
            byte[] sizeBytes = new byte[4];
            file.readFully(sizeBytes);
            int tagSize = syncSafeInt(sizeBytes, 0);
            long tagEnd = Math.min(file.length(), 10L + tagSize);
            while (file.getFilePointer() + 10 <= tagEnd) {
                byte[] frameHeader = new byte[10];
                file.readFully(frameHeader);
                String frameId = new String(frameHeader, 0, 4, "ISO-8859-1");
                if (frameId.trim().isEmpty()) break;
                int frameSize = majorVersion >= 4
                        ? syncSafeInt(frameHeader, 4)
                        : bigEndianInt(frameHeader, 4);
                if (frameSize <= 0 || file.getFilePointer() + frameSize > tagEnd) break;
                if ("SYLT".equals(frameId) && frameSize <= 2 * 1024 * 1024) {
                    byte[] payload = new byte[frameSize];
                    file.readFully(payload);
                    String result = decodeSylt(payload);
                    if (!LrcParser.parse(result).isEmpty()) return result;
                } else {
                    file.seek(file.getFilePointer() + frameSize);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (file != null) try { file.close(); } catch (Exception ignored) { }
        }
        return null;
    }

    private static String decodeSylt(byte[] payload) {
        if (payload == null || payload.length < 7) return null;
        int encoding = payload[0] & 0xff;
        int timestampFormat = payload[4] & 0xff;
        String charset = encoding == 0 ? "ISO-8859-1" : encoding == 3 ? "UTF-8" : "UTF-16";
        int position = 6; // encoding, language, timestamp format and content type
        position = skipEncodedString(payload, position, encoding); // descriptor
        if (position < 0) return null;
        StringBuilder lrc = new StringBuilder();
        while (position < payload.length) {
            int textStart = position;
            int terminator = findEncodedTerminator(payload, position, encoding);
            if (terminator < 0 || terminator + 1 >= payload.length) break;
            String lyricText = new String(payload, textStart, terminator - textStart, Charset.forName(charset));
            position = terminator + (encoding == 1 || encoding == 2 ? 2 : 1);
            if (position + 4 > payload.length) break;
            long timestamp = ((long) (payload[position] & 0xff) << 24)
                    | ((long) (payload[position + 1] & 0xff) << 16)
                    | ((long) (payload[position + 2] & 0xff) << 8)
                    | (long) (payload[position + 3] & 0xff);
            position += 4;
            long timeMs = timestampFormat == 1 ? timestamp * 1000L / 75L : timestamp;
            if (timestampFormat != 1 && timestampFormat != 2) return null;
            long minutes = timeMs / 60000L;
            long seconds = (timeMs / 1000L) % 60L;
            long hundredths = (timeMs % 1000L) / 10L;
            lrc.append('[').append(minutes).append(':');
            if (seconds < 10) lrc.append('0');
            lrc.append(seconds).append('.');
            if (hundredths < 10) lrc.append('0');
            lrc.append(hundredths).append(']').append(lyricText).append('\n');
        }
        return lrc.toString();
    }

    private static int skipEncodedString(byte[] bytes, int start, int encoding) {
        int end = findEncodedTerminator(bytes, start, encoding);
        return end < 0 ? -1 : end + (encoding == 1 || encoding == 2 ? 2 : 1);
    }

    private static int findEncodedTerminator(byte[] bytes, int start, int encoding) {
        for (int i = start; i < bytes.length; i++) {
            if (bytes[i] == 0 && ((encoding != 1 && encoding != 2) || (i + 1 < bytes.length && bytes[i + 1] == 0))) {
                return i;
            }
        }
        return -1;
    }

    private static int syncSafeInt(byte[] bytes, int offset) {
        return ((bytes[offset] & 0x7f) << 21) | ((bytes[offset + 1] & 0x7f) << 14)
                | ((bytes[offset + 2] & 0x7f) << 7) | (bytes[offset + 3] & 0x7f);
    }

    private static int bigEndianInt(byte[] bytes, int offset) {
        return ((bytes[offset] & 0xff) << 24) | ((bytes[offset + 1] & 0xff) << 16)
                | ((bytes[offset + 2] & 0xff) << 8) | (bytes[offset + 3] & 0xff);
    }

    /** Reads synchronized lyric comments from the FLAC Vorbis-comment metadata block. */
    private static String readFlacVorbisLyrics(String path) {
        RandomAccessFile file = null;
        try {
            file = new RandomAccessFile(path, "r");
            if (file.length() < 8 || file.read() != 'f' || file.read() != 'L'
                    || file.read() != 'a' || file.read() != 'C') return null;
            boolean last = false;
            long scanned = 4;
            while (!last && scanned < 16L * 1024L * 1024L && file.getFilePointer() + 4 <= file.length()) {
                int header = file.readUnsignedByte();
                last = (header & 0x80) != 0;
                int type = header & 0x7f;
                int length = (file.readUnsignedByte() << 16)
                        | (file.readUnsignedByte() << 8) | file.readUnsignedByte();
                scanned += 4L + length;
                if (length < 0 || file.getFilePointer() + length > file.length()) return null;
                if (type == 4 && length <= 4 * 1024 * 1024) {
                    byte[] block = new byte[length];
                    file.readFully(block);
                    return findLyricsComment(block);
                }
                file.seek(file.getFilePointer() + length);
            }
        } catch (Exception ignored) {
        } finally {
            if (file != null) try { file.close(); } catch (Exception ignored) { }
        }
        return null;
    }

    private static String findLyricsComment(byte[] block) {
        try {
            ByteBuffer data = ByteBuffer.wrap(block).order(ByteOrder.LITTLE_ENDIAN);
            int vendorLength = data.getInt();
            if (vendorLength < 0 || vendorLength > data.remaining()) return null;
            data.position(data.position() + vendorLength);
            int count = data.getInt();
            if (count < 0 || count > 100000) return null;
            for (int i = 0; i < count && data.remaining() >= 4; i++) {
                int length = data.getInt();
                if (length < 0 || length > data.remaining()) return null;
                byte[] raw = new byte[length];
                data.get(raw);
                String comment = new String(raw, Charset.forName("UTF-8"));
                int equals = comment.indexOf('=');
                if (equals <= 0) continue;
                String key = comment.substring(0, equals).toUpperCase(Locale.US);
                if ("SYNCEDLYRICS".equals(key) || "SYNCED_LYRICS".equals(key)
                        || "LYRICS_LRC".equals(key) || "LYRICS".equals(key)) {
                    String value = comment.substring(equals + 1);
                    if (!LrcParser.parse(value).isEmpty()) return value;
                }
            }
        } catch (Exception ignored) { }
        return null;
    }

    private static String fetchFromLrcLib(Track track) {
        String title = searchTitle(track);
        String artist = searchArtist(track);
        if (title.length() == 0) return null;
        HttpURLConnection connection = null;
        InputStream stream = null;
        BufferedReader reader = null;
        try {
            long durationSeconds = Math.round(track.getDuration() / 1000.0d);
            String endpoint = "https://lrclib.net/api/get?artist_name="
                    + encode(artist) + "&track_name=" + encode(title)
                    + (durationSeconds > 0 ? "&duration=" + durationSeconds : "");
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "EdiSound Android API 18");
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            stream = connection.getInputStream();
            reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
            StringBuilder body = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null && body.length() < MAX_RESPONSE_CHARS) {
                body.append(line);
            }
            JSONObject json = new JSONObject(body.toString());
            String synced = json.optString("syncedLyrics", null);
            return "null".equals(synced) ? null : synced;
        } catch (Exception ignored) {
            return null;
        } finally {
            if (reader != null) try { reader.close(); } catch (Exception ignored) { }
            if (stream != null) try { stream.close(); } catch (Exception ignored) { }
            if (connection != null) connection.disconnect();
        }
    }

    /** Search endpoint fallback for filename-only or imperfect tags. */
    private static String searchLrcLib(Track track) {
        HttpURLConnection connection = null;
        InputStream stream = null;
        BufferedReader reader = null;
        try {
            String title = searchTitle(track);
            String artist = searchArtist(track);
            if (title.length() == 0) return null;
            String query = title + (artist.length() == 0 ? "" : " " + artist);
            String endpoint = "https://lrclib.net/api/search?q=" + encode(query);
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "EdiSound Android API 18");
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            stream = connection.getInputStream();
            reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
            org.json.JSONArray results = new org.json.JSONArray(readResponse(reader).toString());
            String best = null;
            String normalizedTitle = title.toLowerCase(Locale.US);
            for (int i = 0; i < results.length(); i++) {
                JSONObject item = results.optJSONObject(i);
                if (item == null) continue;
                String synced = item.optString("syncedLyrics", null);
                if (synced == null || "null".equals(synced) || LrcParser.parse(synced).isEmpty()) continue;
                String candidate = item.optString("trackName", "").toLowerCase(Locale.US);
                if (candidate.equals(normalizedTitle)) return synced;
                if (best == null) best = synced;
            }
            return best;
        } catch (Exception ignored) {
            return null;
        } finally {
            if (reader != null) try { reader.close(); } catch (Exception ignored) { }
            if (stream != null) try { stream.close(); } catch (Exception ignored) { }
            if (connection != null) connection.disconnect();
        }
    }

    private static String searchTitle(Track track) {
        String title = track.getTitle();
        if (title == null || title.trim().length() == 0 || "Unknown Title".equalsIgnoreCase(title.trim())
                || "Unknown Track".equalsIgnoreCase(title.trim())) {
            return FilenameMetadataParser.cleanArtistAndTitle(new File(track.getPath()).getName())[1];
        }
        return title.trim();
    }

    private static String searchArtist(Track track) {
        String artist = track.getArtist();
        if (artist == null || artist.trim().length() == 0 || "Unknown Artist".equalsIgnoreCase(artist.trim())) {
            return FilenameMetadataParser.cleanArtistAndTitle(new File(track.getPath()).getName())[0];
        }
        return artist.trim();
    }

    private static String fetchFromKuGou(Track track) {
        try {
            String keyword = searchTitle(track) + " " + searchArtist(track);
            String searchUrl = "http://mobileservice.kugou.com/api/v3/search/song?keyword="
                    + encode(keyword.trim()) + "&page=1&pagesize=1";
            JSONObject search = requestJson(searchUrl, "application/json");
            JSONObject data = search.optJSONObject("data");
            org.json.JSONArray info = data == null ? null : data.optJSONArray("info");
            if (info == null || info.length() == 0) return null;
            JSONObject song = info.optJSONObject(0);
            if (song == null) return null;
            String hash = song.optString("hash", "");
            if (hash.length() == 0) return null;
            String lookup = "http://krcs.kugou.com/search?ver=1&man=yes&client=mobi&keyword="
                    + encode(keyword.trim()) + "&duration=" + Math.max(0L, track.getDuration())
                    + "&hash=" + encode(hash);
            JSONObject result = requestJson(lookup, "application/json");
            org.json.JSONArray candidates = result.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) return null;
            JSONObject candidate = candidates.optJSONObject(0);
            if (candidate == null) return null;
            String direct = candidate.optString("content", null);
            if (direct != null && !"null".equals(direct)) {
                String decoded = decodeKuGouLyrics(direct);
                if (decoded != null) return decoded;
            }
            String id = candidate.optString("id", "");
            String accessKey = candidate.optString("accesskey", "");
            if (id.length() == 0 || accessKey.length() == 0) return null;
            String download = "http://lyrics.kugou.com/download?ver=1&client=pc&id=" + encode(id)
                    + "&accesskey=" + encode(accessKey) + "&fmt=lrc&charset=utf8";
            JSONObject downloaded = requestJson(download, "application/json");
            return decodeKuGouLyrics(downloaded.optString("content", null));
        } catch (Exception ignored) {
            return null;
        }
    }

    private static JSONObject requestJson(String endpoint, String accept) {
        HttpURLConnection connection = null;
        InputStream stream = null;
        BufferedReader reader = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestProperty("Accept", accept);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 EdiSound Android API 18");
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return new JSONObject();
            stream = connection.getInputStream();
            reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
            return new JSONObject(readResponse(reader).toString());
        } catch (Exception ignored) {
            return new JSONObject();
        } finally {
            if (reader != null) try { reader.close(); } catch (Exception ignored) { }
            if (stream != null) try { stream.close(); } catch (Exception ignored) { }
            if (connection != null) connection.disconnect();
        }
    }

    private static String decodeKuGouLyrics(String content) {
        if (content == null || content.length() == 0 || "null".equals(content)) return null;
        try {
            byte[] decoded = Base64.decode(content, Base64.DEFAULT);
            String text = new String(decoded, "UTF-8");
            return LrcParser.parse(text).isEmpty() ? null : text;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String safeEncode(String value) {
        try { return encode(value == null ? "" : value); }
        catch (Exception ignored) { return ""; }
    }

    private static StringBuilder readResponse(BufferedReader reader) throws Exception {
        StringBuilder body = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null && body.length() < MAX_RESPONSE_CHARS) body.append(line);
        return body;
    }

    private static String encode(String value) throws Exception {
        return URLEncoder.encode(value, "UTF-8");
    }

    private static void writeCache(File file, String text) {
        if (file == null || text == null || text.trim().isEmpty()) return;
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) return;
        OutputStreamWriter writer = null;
        try {
            writer = new OutputStreamWriter(new FileOutputStream(file), "UTF-8");
            writer.write(text);
            writer.flush();
        } catch (Exception ignored) {
            if (file.exists()) file.delete();
        } finally {
            if (writer != null) try { writer.close(); } catch (Exception ignored) { }
        }
    }

    private static boolean writeTextAtomically(File file, String text) {
        if (file == null || !hasText(text)) return false;
        File parent = file.getParentFile();
        File temporary = null;
        FileOutputStream stream = null;
        OutputStreamWriter writer = null;
        try {
            if (parent != null && !parent.exists() && !parent.mkdirs()) return false;
            temporary = new File(parent, file.getName() + ".tmp");
            stream = new FileOutputStream(temporary);
            writer = new OutputStreamWriter(stream, "UTF-8");
            writer.write(text);
            writer.flush();
            stream.getFD().sync();
            writer.close();
            writer = null;
            stream = null;
            if (file.exists() && !file.delete()) return false;
            if (!temporary.renameTo(file)) {
                writeCache(file, text);
            }
            return file.isFile() && file.length() == text.getBytes("UTF-8").length;
        } catch (Exception ignored) {
            return false;
        } finally {
            if (writer != null) try { writer.close(); } catch (Exception ignored) { }
            if (stream != null) try { stream.close(); } catch (Exception ignored) { }
            if (temporary != null && temporary.exists()) temporary.delete();
        }
    }

    private static String digest(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance("MD5").digest(value.getBytes("UTF-8"));
            StringBuilder result = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) result.append(String.format(Locale.US, "%02x", b & 0xff));
            return result.toString();
        } catch (Exception ignored) {
            return Integer.toHexString(value.hashCode());
        }
    }
}
