package com.edisound.player.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Keeps playback order as lightweight IDs and a virtual shuffle permutation. */
public final class PlayQueueManager {
    private final List<Long> songIds = new ArrayList<Long>();
    private int[] shuffledIndices = new int[0];
    private int currentIndex = -1;
    private boolean shuffleEnabled;

    public synchronized void setPlaylist(List<Long> ids, int startIndex) {
        songIds.clear();
        if (ids != null) songIds.addAll(ids);
        currentIndex = startIndex >= 0 && startIndex < songIds.size() ? startIndex : -1;
        rebuildShuffle();
    }

    public synchronized void add(long songId) {
        songIds.add(songId);
        rebuildShuffle();
    }

    public synchronized long getSongId(int index) {
        return index >= 0 && index < songIds.size() ? songIds.get(index) : -1L;
    }

    public synchronized long getCurrentSongId() { return getSongId(currentIndex); }
    public synchronized int getCurrentIndex() { return currentIndex; }
    public synchronized void setCurrentIndex(int index) {
        currentIndex = index >= 0 && index < songIds.size() ? index : -1;
    }
    public synchronized int size() { return songIds.size(); }
    public synchronized boolean isEmpty() { return songIds.isEmpty(); }
    public synchronized boolean isShuffleEnabled() { return shuffleEnabled; }

    public synchronized boolean toggleShuffle() {
        shuffleEnabled = !shuffleEnabled;
        rebuildShuffle();
        return shuffleEnabled;
    }

    public synchronized int nextIndex(boolean wrap) {
        if (songIds.isEmpty() || currentIndex < 0) return songIds.isEmpty() ? -1 : 0;
        if (!shuffleEnabled) {
            int next = currentIndex + 1;
            return next < songIds.size() ? next : (wrap ? 0 : -1);
        }
        int pos = positionOf(currentIndex);
        int nextPos = pos + 1;
        if (nextPos >= shuffledIndices.length) return wrap ? shuffledIndices[0] : -1;
        return shuffledIndices[nextPos];
    }

    public synchronized int previousIndex(boolean wrap) {
        if (songIds.isEmpty() || currentIndex < 0) return -1;
        if (!shuffleEnabled) {
            int previous = currentIndex - 1;
            return previous >= 0 ? previous : (wrap ? songIds.size() - 1 : -1);
        }
        int pos = positionOf(currentIndex) - 1;
        return pos >= 0 ? shuffledIndices[pos] : (wrap ? shuffledIndices[shuffledIndices.length - 1] : -1);
    }

    public synchronized List<Long> snapshotIds() { return new ArrayList<Long>(songIds); }

    private int positionOf(int index) {
        for (int i = 0; i < shuffledIndices.length; i++) if (shuffledIndices[i] == index) return i;
        return -1;
    }

    private void rebuildShuffle() {
        List<Integer> order = new ArrayList<Integer>(songIds.size());
        for (int i = 0; i < songIds.size(); i++) order.add(i);
        if (shuffleEnabled) {
            Collections.shuffle(order, new Random());
            if (currentIndex >= 0) {
                int currentPosition = order.indexOf(currentIndex);
                if (currentPosition > 0) order.add(0, order.remove(currentPosition));
            }
        }
        shuffledIndices = new int[order.size()];
        for (int i = 0; i < order.size(); i++) shuffledIndices[i] = order.get(i);
    }
}
