package com.edisound.skin.zune3d.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Domain model representing an Album in Zune 3D Cover Flow.
 * Compatible with pure Java 7.
 */
public class Album {

    private final String id;
    private final String title;
    private final String artist;
    private final int year;
    private final String genre;
    private final String accentColor;
    private final String secondaryColor;
    private final String themeStyle;
    private final int rating;
    private final List<Track> tracks;

    public Album(String id,
                 String title,
                 String artist,
                 int year,
                 String genre,
                 String accentColor,
                 String secondaryColor,
                 String themeStyle,
                 int rating,
                 List<Track> tracks) {
        this.id = (id != null) ? id : "";
        this.title = (title != null) ? title : "Unknown Album";
        this.artist = (artist != null) ? artist : "Unknown Artist";
        this.year = year;
        this.genre = (genre != null) ? genre : "Unknown Genre";
        this.accentColor = (accentColor != null) ? accentColor : "#00F0FF";
        this.secondaryColor = (secondaryColor != null) ? secondaryColor : "#1E293B";
        this.themeStyle = (themeStyle != null) ? themeStyle : "modern";
        this.rating = Math.max(1, Math.min(5, rating));
        
        if (tracks != null) {
            this.tracks = Collections.unmodifiableList(new ArrayList<Track>(tracks));
        } else {
            this.tracks = Collections.emptyList();
        }
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getArtist() {
        return artist;
    }

    public int getYear() {
        return year;
    }

    public String getGenre() {
        return genre;
    }

    public String getAccentColor() {
        return accentColor;
    }

    public String getSecondaryColor() {
        return secondaryColor;
    }

    public String getThemeStyle() {
        return themeStyle;
    }

    public int getRating() {
        return rating;
    }

    public List<Track> getTracks() {
        return tracks;
    }

    public int getTrackCount() {
        return tracks.size();
    }

    public Track getTrack(int index) {
        if (index >= 0 && index < tracks.size()) {
            return tracks.get(index);
        }
        return null;
    }

    public Track findTrackById(int trackId) {
        for (Track track : tracks) {
            if (track.getId() == trackId) {
                return track;
            }
        }
        return null;
    }

    /**
     * Parses a hex color string (e.g. "#00F0FF" or "#FF00F0FF") to a 32-bit ARGB integer
     * without requiring android.graphics.Color.
     */
    public static int parseColorHex(String colorStr, int fallbackColor) {
        if (colorStr == null || colorStr.trim().isEmpty()) {
            return fallbackColor;
        }
        String clean = colorStr.trim();
        if (clean.startsWith("#")) {
            clean = clean.substring(1);
        }
        try {
            if (clean.length() == 6) {
                long rgb = Long.parseLong(clean, 16);
                return (int) (0xFF000000L | rgb);
            } else if (clean.length() == 8) {
                return (int) Long.parseLong(clean, 16);
            }
        } catch (NumberFormatException e) {
            // return fallback
        }
        return fallbackColor;
    }

    public int getAccentColorArgb() {
        return parseColorHex(this.accentColor, 0xFF00F0FF); // default cyan
    }

    public int getSecondaryColorArgb() {
        return parseColorHex(this.secondaryColor, 0xFF1E293B);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Album album = (Album) o;
        return id.equals(album.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Album{" +
                "id='" + id + '\'' +
                ", title='" + title + '\'' +
                ", artist='" + artist + '\'' +
                ", trackCount=" + tracks.size() +
                '}';
    }
}
