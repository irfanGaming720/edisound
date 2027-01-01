package com.edisound.skin.zune3d.model;

/**
 * Domain model representing a photo in the Zune 3D Photo Gallery.
 * Compatible with pure Java 7.
 */
public class PhotoItem {

    private final String id;
    private final String title;
    private final String filePath;
    private final boolean userUploaded;
    private final long dateAdded;

    public PhotoItem(String id, String title, String filePath, boolean isUserUploaded, long dateAdded) {
        this.id = (id != null) ? id : "";
        this.title = (title != null) ? title : "Photo";
        this.filePath = filePath;
        this.userUploaded = isUserUploaded;
        this.dateAdded = (dateAdded > 0) ? dateAdded : System.currentTimeMillis();
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getFilePath() {
        return filePath;
    }

    public boolean isUserUploaded() {
        return userUploaded;
    }

    public long getDateAdded() {
        return dateAdded;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PhotoItem photoItem = (PhotoItem) o;
        return id.equals(photoItem.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "PhotoItem{" +
                "id='" + id + '\'' +
                ", title='" + title + '\'' +
                ", filePath='" + filePath + '\'' +
                ", userUploaded=" + userUploaded +
                '}';
    }
}
