package com.edisound.player.data;

import java.util.Locale;
import java.util.regex.Pattern;

/** Cleans downloader/converter noise from a filename used as a metadata fallback. */
public final class FilenameMetadataParser {
    private static final Pattern EXTENSION = Pattern.compile("(?i)\\.(opus|ogg|oga|flac|mp3|m4a|aac|wav|wma)$");
    private static final Pattern BRACKETED_NOISE = Pattern.compile("(?i)\\s*[\\[(](?:yt1s|y2mate|official\\s*(?:video|audio)|lyrics?\\s*video|music\\s*video)[^\\])]*[\\])]\\s*");
    private static final Pattern CONVERTER_SUFFIX = Pattern.compile("(?i)(?:\\s*[-_]\\s*)?(?:yt1s(?:\\.com)?|y2mate(?:\\.com)?|youtube\\s*to\\s*mp3|official\\s*(?:video|audio)|lyrics?\\s*video|music\\s*video).*$");
    private static final Pattern SEPARATORS = Pattern.compile("[_]+|\\s{2,}");

    private FilenameMetadataParser() { }

    public static String cleanTitle(String filename) {
        if (filename == null) return "Unknown Track";
        String value = EXTENSION.matcher(filename).replaceFirst("");
        value = BRACKETED_NOISE.matcher(value).replaceAll(" ");
        value = CONVERTER_SUFFIX.matcher(value).replaceAll("");
        value = SEPARATORS.matcher(value).replaceAll(" ").trim();
        value = value.replaceAll("^[\\s._-]+|[\\s._-]+$", "").trim();
        return value.length() == 0 ? "Unknown Track" : value;
    }

    /** Extracts a likely artist/title pair only when the filename has a clear delimiter. */
    public static String[] cleanArtistAndTitle(String filename) {
        String clean = cleanTitle(filename);
        int split = clean.indexOf(" - ");
        if (split > 0 && split < clean.length() - 3) {
            String artist = clean.substring(0, split).trim();
            String title = clean.substring(split + 3).trim();
            if (artist.length() > 0 && title.length() > 0) return new String[] { artist, title };
        }
        return new String[] { "", clean };
    }
}
