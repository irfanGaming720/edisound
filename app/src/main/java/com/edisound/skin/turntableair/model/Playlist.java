package com.edisound.skin.turntableair.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Model Playlist untuk pengelompokan track.
 * Kompatibel dengan Java 7 murni.
 */
public class Playlist {
    private final String id;
    private String name;
    private final long createdAt;
    private final List<String> trackIds;

    public Playlist(String id, String name, long createdAt, List<String> trackIds) {
        this.id = (id != null) ? id : "";
        this.name = (name != null) ? name : "Untitled Playlist";
        this.createdAt = (createdAt > 0) ? createdAt : System.currentTimeMillis();
        this.trackIds = (trackIds != null) ? new ArrayList<String>(trackIds) : new ArrayList<String>();
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = (name != null) ? name : "Untitled Playlist";
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public List<String> getTrackIds() {
        return Collections.unmodifiableList(trackIds);
    }

    public boolean addTrack(String trackId) {
        if (trackId == null || trackId.isEmpty() || trackIds.contains(trackId)) {
            return false;
        }
        return trackIds.add(trackId);
    }

    public boolean removeTrack(String trackId) {
        if (trackId == null) return false;
        return trackIds.remove(trackId);
    }

    public int size() {
        return trackIds.size();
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
}
