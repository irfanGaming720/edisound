package com.edisound.skin.turntableair.nav;

import java.util.ArrayList;
import java.util.List;

/**
 * Stack LIFO (Last In First Out) untuk menangani hierarki penutupan modal, popup,
 * dialog playlist, settings sub-pages, QRIS lightbox, dsb.
 * Terjemahan langsung dari useBackHandler.ts dan backHandlers di usePlayerStore.ts.
 * Kompatibel dengan Java 7 murni.
 */
public class BackspaceLifoStack {

    private final List<BackHandlerEntry> stack = new ArrayList<BackHandlerEntry>();

    /**
     * Mendaftarkan handler baru ke puncak stack LIFO.
     * Jika ID sudah ada sebelumnya, entri lama akan dihapus terlebih dahulu
     * lalu didaftarkan ulang ke posisi paling atas (paling prioritas).
     */
    public synchronized void push(String id, BackHandler handler) {
        if (id == null || handler == null) return;
        remove(id);
        stack.add(new BackHandlerEntry(id, handler));
    }

    /**
     * Menghapus handler tertentu berdasarkan ID (misal saat modal ditutup via UI sentuh / tombol silang).
     */
    public synchronized boolean remove(String id) {
        if (id == null) return false;
        for (int i = stack.size() - 1; i >= 0; i--) {
            if (stack.get(i).getId().equals(id)) {
                stack.remove(i);
                return true;
            }
        }
        return false;
    }

    /**
     * Mengambil dan mengeksekusi handler paling atas (paling baru didaftarkan).
     * @return true jika ada handler yang dieksekusi, false jika stack kosong.
     */
    public synchronized boolean pop() {
        if (stack.isEmpty()) {
            return false;
        }
        BackHandlerEntry top = stack.remove(stack.size() - 1);
        try {
            if (top.getHandler() != null) {
                top.getHandler().onBack();
            }
        } catch (Exception e) {
            System.err.println("[BackspaceLifoStack] Error executing back handler '" + top.getId() + "': " + e.getMessage());
        }
        return true;
    }

    /**
     * Mengambil ID dari entri teratas tanpa menghapusnya dari stack.
     */
    public synchronized String peekId() {
        if (stack.isEmpty()) return null;
        return stack.get(stack.size() - 1).getId();
    }

    /**
     * Memeriksa apakah terdapat handler yang sedang aktif di dalam stack.
     */
    public synchronized boolean hasHandlers() {
        return !stack.isEmpty();
    }

    /**
     * Mengambil jumlah handler yang sedang aktif.
     */
    public synchronized int size() {
        return stack.size();
    }

    /**
     * Menjalankan seluruh callback dari atas ke bawah, lalu mengosongkan stack.
     */
    public synchronized void closeAll() {
        while (!stack.isEmpty()) {
            pop();
        }
    }

    /**
     * Mengosongkan stack tanpa mengeksekusi callback.
     */
    public synchronized void clear() {
        stack.clear();
    }
}
