package com.edisound.skin.zune3d.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Domain model representing a Playlist in Zune 3D.
 * Supports system-protected playlists (e.g. "liked-music") and user custom playlists.
 * Compatible with pure Java 7.
 */
public class Playlist {

    public static final String LIKED_MUSIC_ID = "liked-music";

    private final String id;
    private String title;
    private final boolean system;
    private String coverPhotoId;
    private String coverDataPath;
    private final List<PlaylistTrackRef> tracks;
    private final long createdAt;

    public Playlist(String id, String title, boolean isSystem, long createdAt) {
        this(id, title, isSystem, null, null, new ArrayList<PlaylistTrackRef>(), createdAt);
    }

    public Playlist(String id,
                    String title,
                    boolean isSystem,
                    String coverPhotoId,
                    String coverDataPath,
                    List<PlaylistTrackRef> tracks,
                    long createdAt) {
        this.id = (id != null) ? id : "";
        this.title = (title != null) ? title : "Untitled Playlist";
        this.system = isSystem;
        this.coverPhotoId = coverPhotoId;
        this.coverDataPath = coverDataPath;
        this.createdAt = (createdAt > 0) ? createdAt : System.currentTimeMillis();
        this.tracks = new ArrayList<PlaylistTrackRef>();
        if (tracks != null) {
            this.tracks.addAll(tracks);
        }
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        if (!system && title != null && !title.trim().isEmpty()) {
            this.title = title.trim();
        }
    }

    public boolean isSystem() {
        return system;
    }

    public boolean isLikedMusic() {
        return LIKED_MUSIC_ID.equals(this.id);
    }

    public String getCoverPhotoId() {
        return coverPhotoId;
    }

    public void setCoverPhotoId(String coverPhotoId) {
        if (!system) {
            this.coverPhotoId = coverPhotoId;
        }
    }

    public String getCoverDataPath() {
        return coverDataPath;
    }

    public void setCoverDataPath(String coverDataPath) {
        if (!system) {
            this.coverDataPath = coverDataPath;
        }
    }

    public List<PlaylistTrackRef> getTracks() {
        return Collections.unmodifiableList(tracks);
    }

    public int getTrackCount() {
        return tracks.size();
    }

    public PlaylistTrackRef getTrackRef(int index) {
        if (index >= 0 && index < tracks.size()) {
            return tracks.get(index);
        }
        return null;
    }

    public boolean containsTrack(String albumId, int trackId) {
        if (albumId == null) return false;
        for (PlaylistTrackRef ref : tracks) {
            if (ref.getTrackId() == trackId && albumId.equals(ref.getAlbumId())) {
                return true;
            }
        }
        return false;
    }

    public boolean addTrack(PlaylistTrackRef trackRef) {
        if (trackRef == null) return false;
        return tracks.add(trackRef);
    }

    public boolean removeTrack(int index) {
        if (index >= 0 && index < tracks.size()) {
            tracks.remove(index);
            return true;
        }
        return false;
    }

    public boolean removeTrackRef(String albumId, int trackId) {
        if (albumId == null) return false;
        for (int i = 0; i < tracks.size(); i++) {
            PlaylistTrackRef ref = tracks.get(i);
            if (ref.getTrackId() == trackId && albumId.equals(ref.getAlbumId())) {
                tracks.remove(i);
                return true;
            }
        }
        return false;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Playlist playlist = (Playlist) o;
        return id.equals(playlist.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Playlist{" +
                "id='" + id + '\'' +
                ", title='" + title + '\'' +
                ", isSystem=" + system +
                ", trackCount=" + tracks.size() +
                '}';
    }
}
