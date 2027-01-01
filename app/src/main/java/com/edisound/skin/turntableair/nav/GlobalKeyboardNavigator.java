package com.edisound.skin.turntableair.nav;

/**
 * Pengendali global navigasi keyboard fisik (BlackBerry Q10 / external keyboard / desktop).
 * Menerjemahkan useKeyboardShortcuts.ts dari versi web ke Java 7 murni.
 * 
 * Aturan Prioritas Ketat Backspace / Escape:
 * 1. Handler lokal teratas pada LIFO stack (modal, QRIS lightbox, playlist dialog, sub-halaman settings).
 * 2. Search bar overlay terbuka -> tutup search bar dan reset query.
 * 3. Layar Now Playing terbuka:
 *    - Jika sedang di mode lirik (lyrics) -> kembali ke turntable vinyl.
 *    - Jika sedang di turntable vinyl -> tutup player kembali ke menu utama.
 * 4. Menu tab non-list aktif ("cards", "market", "settings") -> kembali ke mode "list".
 * 
 * Fitur Tambahan (Bonus UX):
 * - Jika Backspace ditekan di input pencarian saat query sudah kosong -> tutup search bar & lepas fokus.
 * - Jika user sedang mengetik teks (isTyping == true), seluruh shortcut single-key diabaikan
 *   agar tombol 'N', 'P', 'S', 'M', 'L', 'Space' tidak merusak pengetikan.
 */
public class GlobalKeyboardNavigator {

    private final BackspaceLifoStack lifoStack;
    private final NavigationState navState;

    public GlobalKeyboardNavigator(BackspaceLifoStack lifoStack, NavigationState navState) {
        this.lifoStack = (lifoStack != null) ? lifoStack : new BackspaceLifoStack();
        this.navState = (navState != null) ? navState : new DefaultNavigationState();
    }

    public BackspaceLifoStack getLifoStack() {
        return lifoStack;
    }

    public NavigationState getNavigationState() {
        return navState;
    }

    /**
     * Memproses event penekanan tombol fisik.
     * @param event physical key event
     * @return true jika event berhasil ditangani/dikonsumsi, false jika diteruskan ke OS/komponen lain.
     */
    public boolean handleKeyEvent(PhysicalKeyEvent event) {
        if (event == null) return false;

        // 1. Abaikan jika modifier Ctrl, Alt, atau Meta/Cmd ditekan
        if (event.hasModifiers()) {
            return false;
        }

        final String key = event.getKeyName().toLowerCase();
        final boolean isTyping = navState.isTextInputFocused();

        // 2. NAVIGASI BACKSPACE / ESCAPE
        if ("backspace".equals(key) || "escape".equals(key)) {
            if (isTyping && "backspace".equals(key)) {
                // Bonus UX: Jika fokus di input pencarian dan teks sudah kosong, tekan Backspace menutup pencarian
                String query = navState.getSearchQuery();
                if (navState.isSearchOpen() && (query == null || query.isEmpty())) {
                    navState.closeSearch();
                    return true;
                }
                // Jika sedang mengetik isi teks, biarkan Backspace mengedit teks secara native
                return false;
            }

            // Prioritas 1: Handler teratas pada LIFO stack (modal dialog, QRIS lightbox, sub-halaman settings)
            if (lifoStack.hasHandlers()) {
                return lifoStack.pop();
            }

            // Prioritas 2: Search bar overlay sedang terbuka
            if (navState.isSearchOpen()) {
                navState.closeSearch();
                return true;
            }

            // Prioritas 3: Layar Now Playing sedang aktif
            if (navState.isPlayerOpen()) {
                if ("lyrics".equalsIgnoreCase(navState.getPlayerDisplayMode())) {
                    navState.setPlayerDisplayMode("turntable");
                } else {
                    navState.setIsPlayerOpen(false);
                    navState.setActiveView("menu");
                }
                return true;
            }

            // Prioritas 4: Menu tab non-list aktif ("cards", "market", "settings") -> kembali ke "list"
            if (!"list".equalsIgnoreCase(navState.getMenuMode())) {
                navState.setMenuMode("list");
                return true;
            }

            return false;
        }

        // Jika sedang aktif mengetik di kolom teks, JANGAN jalankan shortcut single-key pemutar
        if (isTyping) {
            return false;
        }

        // 3. SHORTCUT NAVIGASI & KONTROL PEMUTARAN KEYBOARD FISIK
        if (" ".equals(key) || "space".equals(key)) {
            navState.togglePlay();
            return true;
        }

        if ("n".equals(key)) {
            navState.nextTrack();
            return true;
        }

        if ("p".equals(key)) {
            navState.prevTrack();
            return true;
        }

        if ("m".equals(key)) {
            if (navState.isPlayerOpen()) {
                navState.setActiveView("menu");
                navState.setIsPlayerOpen(false);
            }
            navState.setMenuMode("market");
            lifoStack.closeAll();
            return true;
        }

        if ("l".equals(key)) {
            if (!navState.isPlayerOpen()) {
                navState.setActiveView("player");
                navState.setIsPlayerOpen(true);
                navState.setPlayerDisplayMode("lyrics");
            } else {
                navState.togglePlayerDisplayMode();
            }
            return true;
        }

        if ("s".equals(key)) {
            if (navState.isPlayerOpen()) {
                navState.setActiveView("menu");
                navState.setIsPlayerOpen(false);
            }
            navState.setMenuMode("list");
            navState.openSearch();
            return true;
        }

        if ("enter".equals(key)) {
            if (navState.hasCurrentTrack() && !navState.isPlayerOpen() && !lifoStack.hasHandlers() && !navState.isSearchOpen()) {
                navState.setPlayerDisplayMode("turntable");
                navState.setActiveView("player");
                navState.setIsPlayerOpen(true);
                return true;
            }
            return false;
        }

        return false;
    }
}
