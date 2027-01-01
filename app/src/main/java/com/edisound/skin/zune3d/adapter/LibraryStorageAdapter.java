package com.edisound.skin.zune3d.adapter;

import com.edisound.skin.zune3d.model.Album;
import com.edisound.skin.zune3d.model.PhotoItem;
import com.edisound.skin.zune3d.model.Playlist;
import com.edisound.skin.zune3d.model.PlaylistTrackRef;
import com.edisound.skin.zune3d.model.WallpaperSettings;

import java.util.List;

/**
 * Adapter interface for media library, persistent playlists, photo storage, and settings.
 * Implemented via Android SQLite (or Room) and SharedPreferences.
 * Compatible with pure Java 7.
 */
public interface LibraryStorageAdapter {

    interface RescanCallback {
        void onScanComplete(int tracksFound);
        void onScanError(String message);
    }

    // ==========================================
    // 1. Music Library
    // ==========================================
    List<Album> getAlbums();

    Album getAlbumById(String albumId);

    int getTotalTrackCount();

    String getMusicFolderPath();

    void rescanLibrary(RescanCallback callback);

    // ==========================================
    // 2. Playlists & Liked Music
    // ==========================================
    List<Playlist> getPlaylists();

    Playlist getLikedMusicPlaylist();

    boolean isTrackLiked(String albumId, int trackId);

    void toggleLikeTrack(String albumId, int trackId);

    Playlist createPlaylist(String title, String coverPath);

    void updatePlaylist(Playlist playlist);

    void deletePlaylist(String playlistId);

    void addTrackToPlaylist(String playlistId, PlaylistTrackRef trackRef);

    void removeTrackFromPlaylist(String playlistId, int trackIndex);

    // ==========================================
    // 3. Photo Gallery & Wallpaper
    // ==========================================
    List<PhotoItem> getGalleryPhotos();

    WallpaperSettings getWallpaperSettings();

    void saveWallpaperSettings(WallpaperSettings settings);

    PhotoItem addPhotoToGallery(String sourceFilePath);

    void deletePhotoFromGallery(String photoId);

    // ==========================================
    // 4. Key-Value Preferences
    // ==========================================
    String getStringPref(String key, String defaultValue);

    void setStringPref(String key, String value);

    int getIntPref(String key, int defaultValue);

    void setIntPref(String key, int value);
}
