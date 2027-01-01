package com.edisound.skin.zune3d.model;

/**
 * Reference pointer to a track within an album, used in Playlists.
 * Compatible with pure Java 7.
 */
public class PlaylistTrackRef {

    private final String albumId;
    private final int trackId;

    public PlaylistTrackRef(String albumId, int trackId) {
        this.albumId = (albumId != null) ? albumId : "";
        this.trackId = trackId;
    }

    public String getAlbumId() {
        return albumId;
    }

    public int getTrackId() {
        return trackId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PlaylistTrackRef that = (PlaylistTrackRef) o;
        if (trackId != that.trackId) return false;
        return albumId.equals(that.albumId);
    }

    @Override
    public int hashCode() {
        int result = albumId.hashCode();
        result = 31 * result + trackId;
        return result;
    }

    @Override
    public String toString() {
        return "PlaylistTrackRef{" +
                "albumId='" + albumId + '\'' +
                ", trackId=" + trackId +
                '}';
    }
}
