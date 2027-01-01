package com.edisound.skin.turntableair.test;

import com.edisound.skin.turntableair.bridge.SimpleSkinBridge;
import com.edisound.skin.turntableair.model.Track;
import com.edisound.skin.turntableair.nav.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Test Vector & Validasi untuk Modul 1 (BackspaceLifoStack & GlobalKeyboardNavigator).
 * Menguji kepatuhan urutan LIFO, prioritas 4-level Backspace/Escape,
 * blocking shortcut saat mengetik teks, dan pemetaan tombol fisik BlackBerry Q10.
 * Berjalan pada runtime Java 7 murni tanpa dependency pihak ketiga.
 */
public class Modul1TestVector {

    private static int totalTests = 0;
    private static int passedTests = 0;

    public static void main(String[] args) {
        System.out.println("===============================================================");
        System.out.println("   MODUL 1 TEST VECTOR: BackspaceLifoStack & Keyboard Nav     ");
        System.out.println("===============================================================");

        testLifoStackOrder();
        testLifoStackReRegistrationAndRemoval();
        testLifoCloseAll();
        testPriorityLevel1ModalHandling();
        testPriorityLevel2SearchBarHandling();
        testPriorityLevel3PlayerViewHandling();
        testPriorityLevel4MenuTabsHandling();
        testTextInputBlockingAndBonusUx();
        testPhysicalKeyboardShortcuts();
        testModifierKeyIgnored();

        System.out.println("\n---------------------------------------------------------------");
        System.out.println("HASIL PENGUJIAN: " + passedTests + "/" + totalTests + " TEST LOLOS (" + (passedTests == totalTests ? "100% SUKSES" : "GAGAL") + ")");
        System.out.println("---------------------------------------------------------------");

        if (passedTests != totalTests) {
            System.exit(1);
        }
    }

    private static void assertTrue(String testName, boolean condition) {
        totalTests++;
        if (condition) {
            passedTests++;
            System.out.println("  [PASS] " + testName);
        } else {
            System.err.println("  [FAIL] " + testName);
        }
    }

    private static void assertEquals(String testName, Object expected, Object actual) {
        totalTests++;
        boolean match = (expected == null && actual == null) || (expected != null && expected.equals(actual));
        if (match) {
            passedTests++;
            System.out.println("  [PASS] " + testName + " -> " + actual);
        } else {
            System.err.println("  [FAIL] " + testName + " | Expected: " + expected + ", Got: " + actual);
        }
    }

    private static void testLifoStackOrder() {
        System.out.println("\n[1] Pengujian Urutan LIFO Stack (Last-In First-Out)");
        BackspaceLifoStack stack = new BackspaceLifoStack();
        final List<String> closedOrder = new ArrayList<String>();

        stack.push("settings-skins", new BackHandler() {
            @Override
            public void onBack() {
                closedOrder.add("settings-skins");
            }
        });

        stack.push("playlist-dialog", new BackHandler() {
            @Override
            public void onBack() {
                closedOrder.add("playlist-dialog");
            }
        });

        stack.push("qris-zoom-lightbox", new BackHandler() {
            @Override
            public void onBack() {
                closedOrder.add("qris-zoom-lightbox");
            }
        });

        assertEquals("Stack size is 3", 3, stack.size());
        assertEquals("Top of stack is qris-zoom-lightbox", "qris-zoom-lightbox", stack.peekId());

        // Pop 1: Harus menutup QRIS lightbox terlebih dahulu
        assertTrue("Pop 1 succeeds", stack.pop());
        assertEquals("First popped is qris-zoom-lightbox", "qris-zoom-lightbox", closedOrder.get(0));
        assertEquals("Stack size after pop 1", 2, stack.size());

        // Pop 2: Harus menutup Playlist dialog
        assertTrue("Pop 2 succeeds", stack.pop());
        assertEquals("Second popped is playlist-dialog", "playlist-dialog", closedOrder.get(1));
        assertEquals("Stack size after pop 2", 1, stack.size());

        // Pop 3: Harus menutup Settings skins sub-page
        assertTrue("Pop 3 succeeds", stack.pop());
        assertEquals("Third popped is settings-skins", "settings-skins", closedOrder.get(2));
        assertEquals("Stack size after pop 3", 0, stack.size());

        // Pop 4 pada stack kosong
        assertTrue("Pop on empty stack returns false", !stack.pop());
    }

    private static void testLifoStackReRegistrationAndRemoval() {
        System.out.println("\n[2] Pengujian Pendaftaran Ulang ID Sama & Manual Removal");
        BackspaceLifoStack stack = new BackspaceLifoStack();
        final List<String> execution = new ArrayList<String>();

        stack.push("dialog-a", new BackHandler() {
            @Override
            public void onBack() { execution.add("A"); }
        });
        stack.push("dialog-b", new BackHandler() {
            @Override
            public void onBack() { execution.add("B"); }
        });

        // Daftarkan ulang "dialog-a" (harus berpindah ke posisi paling atas)
        stack.push("dialog-a", new BackHandler() {
            @Override
            public void onBack() { execution.add("A_RE-REGISTERED"); }
        });

        assertEquals("Stack size remains 2", 2, stack.size());
        assertEquals("Top element is dialog-a", "dialog-a", stack.peekId());

        stack.pop();
        assertEquals("Top execution was A_RE-REGISTERED", "A_RE-REGISTERED", execution.get(0));

        // Test remove spesifik
        stack.push("dialog-c", new BackHandler() {
            @Override
            public void onBack() { execution.add("C"); }
        });
        assertTrue("Remove dialog-b directly", stack.remove("dialog-b"));
        assertEquals("Stack size is 1", 1, stack.size());

        stack.pop();
        assertEquals("Remaining executed is C", "C", execution.get(1));
    }

    private static void testLifoCloseAll() {
        System.out.println("\n[3] Pengujian closeAll() Seluruh Modal");
        BackspaceLifoStack stack = new BackspaceLifoStack();
        final List<String> closed = new ArrayList<String>();

        stack.push("modal-1", new BackHandler() {
            @Override
            public void onBack() { closed.add("1"); }
        });
        stack.push("modal-2", new BackHandler() {
            @Override
            public void onBack() { closed.add("2"); }
        });
        stack.push("modal-3", new BackHandler() {
            @Override
            public void onBack() { closed.add("3"); }
        });

        stack.closeAll();
        assertEquals("Stack size after closeAll is 0", 0, stack.size());
        assertEquals("First closed in closeAll is 3", "3", closed.get(0));
        assertEquals("Second closed in closeAll is 2", "2", closed.get(1));
        assertEquals("Third closed in closeAll is 1", "1", closed.get(2));
    }

    private static void testPriorityLevel1ModalHandling() {
        System.out.println("\n[4] Pengujian Prioritas 1: LIFO Modal Menelan Backspace");
        BackspaceLifoStack stack = new BackspaceLifoStack();
        DefaultNavigationState nav = new DefaultNavigationState();
        GlobalKeyboardNavigator navigator = new GlobalKeyboardNavigator(stack, nav);

        // Siapkan state: Search aktif tapi blur karena modal terbuka, Player terbuka, Menu cards
        nav.openSearch();
        nav.setTextInputFocused(false); // Modal mengambil fokus dari input pencarian
        nav.setIsPlayerOpen(true);
        nav.setMenuMode("cards");

        final boolean[] modalClosed = new boolean[1];
        stack.push("sample-modal", new BackHandler() {
            @Override
            public void onBack() { modalClosed[0] = true; }
        });

        // Tekan Backspace
        boolean handled = navigator.handleKeyEvent(new PhysicalKeyEvent("Backspace"));
        assertTrue("Backspace handled by Priority 1", handled);
        assertTrue("Modal callback fired", modalClosed[0]);
        assertTrue("Search remains untouched because modal was consumed", nav.isSearchOpen());
        assertTrue("Player remains open because modal was consumed", nav.isPlayerOpen());
        assertEquals("Menu mode remains cards", "cards", nav.getMenuMode());
    }

    private static void testPriorityLevel2SearchBarHandling() {
        System.out.println("\n[5] Pengujian Prioritas 2: Backspace Menutup Search Bar");
        BackspaceLifoStack stack = new BackspaceLifoStack();
        DefaultNavigationState nav = new DefaultNavigationState();
        GlobalKeyboardNavigator navigator = new GlobalKeyboardNavigator(stack, nav);

        nav.openSearch();
        nav.setSearchQuery("radiohead");
        nav.setTextInputFocused(false); // fokus tidak di input teks
        nav.setIsPlayerOpen(true);

        boolean handled = navigator.handleKeyEvent(new PhysicalKeyEvent("Backspace"));
        assertTrue("Backspace handled by Priority 2", handled);
        assertTrue("Search is now closed", !nav.isSearchOpen());
        assertEquals("Search query is reset", "", nav.getSearchQuery());
        assertTrue("Player remains open", nav.isPlayerOpen());
    }

    private static void testPriorityLevel3PlayerViewHandling() {
        System.out.println("\n[6] Pengujian Prioritas 3: Backspace Navigasi Layar Player");
        BackspaceLifoStack stack = new BackspaceLifoStack();
        DefaultNavigationState nav = new DefaultNavigationState();
        GlobalKeyboardNavigator navigator = new GlobalKeyboardNavigator(stack, nav);

        // Kasus 3A: Di mode Lirik -> Kembali ke Turntable
        nav.setIsPlayerOpen(true);
        nav.setPlayerDisplayMode("lyrics");

        boolean handledLyrics = navigator.handleKeyEvent(new PhysicalKeyEvent("Backspace"));
        assertTrue("Backspace from lyrics handled", handledLyrics);
        assertTrue("Player still open", nav.isPlayerOpen());
        assertEquals("Display mode returned to turntable", "turntable", nav.getPlayerDisplayMode());

        // Kasus 3B: Di mode Turntable -> Tutup Player kembali ke Menu
        boolean handledTurntable = navigator.handleKeyEvent(new PhysicalKeyEvent("Backspace"));
        assertTrue("Backspace from turntable handled", handledTurntable);
        assertTrue("Player is now closed", !nav.isPlayerOpen());
        assertEquals("Active view returned to menu", "menu", nav.getActiveView());
    }

    private static void testPriorityLevel4MenuTabsHandling() {
        System.out.println("\n[7] Pengujian Prioritas 4: Backspace Kembali ke Tab List");
        BackspaceLifoStack stack = new BackspaceLifoStack();
        DefaultNavigationState nav = new DefaultNavigationState();
        GlobalKeyboardNavigator navigator = new GlobalKeyboardNavigator(stack, nav);

        nav.setMenuMode("market");
        boolean handledMarket = navigator.handleKeyEvent(new PhysicalKeyEvent("Backspace"));
        assertTrue("Backspace from market handled", handledMarket);
        assertEquals("Menu returned to list", "list", nav.getMenuMode());

        nav.setMenuMode("settings");
        boolean handledSettings = navigator.handleKeyEvent(new PhysicalKeyEvent("Backspace"));
        assertTrue("Backspace from settings handled", handledSettings);
        assertEquals("Menu returned to list", "list", nav.getMenuMode());

        // Sudah di 'list' dan tidak ada modal/player/search -> tidak ditangani (pass to OS)
        boolean handledRoot = navigator.handleKeyEvent(new PhysicalKeyEvent("Backspace"));
        assertTrue("Backspace at root menu returns false (not consumed)", !handledRoot);
    }

    private static void testTextInputBlockingAndBonusUx() {
        System.out.println("\n[8] Pengujian Blocking Shortcut Saat Mengetik & Bonus UX Search");
        BackspaceLifoStack stack = new BackspaceLifoStack();
        DefaultNavigationState nav = new DefaultNavigationState();
        GlobalKeyboardNavigator navigator = new GlobalKeyboardNavigator(stack, nav);

        // Simulasi sedang mengetik query pencarian
        nav.openSearch();
        nav.setSearchQuery("irfan");
        nav.setTextInputFocused(true);

        // 1. Tombol shortcut 'N', 'P', 'Space', 'M', 'L' harus DIBLOKIR saat mengetik
        assertTrue("Key 'n' blocked while typing", !navigator.handleKeyEvent(new PhysicalKeyEvent("n")));
        assertTrue("Key 'p' blocked while typing", !navigator.handleKeyEvent(new PhysicalKeyEvent("p")));
        assertTrue("Key ' ' blocked while typing", !navigator.handleKeyEvent(new PhysicalKeyEvent(" ")));
        assertTrue("Key 'm' blocked while typing", !navigator.handleKeyEvent(new PhysicalKeyEvent("m")));
        assertTrue("Key 'l' blocked while typing", !navigator.handleKeyEvent(new PhysicalKeyEvent("l")));

        // 2. Backspace saat teks masih ada ("irfan") -> return false (biarkan text editor menghapus karakter)
        assertTrue("Backspace while text present returns false to editor", !navigator.handleKeyEvent(new PhysicalKeyEvent("Backspace")));
        assertTrue("Search still open", nav.isSearchOpen());

        // 3. Bonus UX: Backspace saat teks di input search sudah kosong ("") -> otomatis menutup search bar!
        nav.setSearchQuery("");
        boolean bonusUxHandled = navigator.handleKeyEvent(new PhysicalKeyEvent("Backspace"));
        assertTrue("Backspace on empty search input closes search bar", bonusUxHandled);
        assertTrue("Search is now closed via Bonus UX", !nav.isSearchOpen());
    }

    private static void testPhysicalKeyboardShortcuts() {
        System.out.println("\n[9] Pengujian Tombol Fisik Pemutar (BlackBerry Q10 / Keyboard)");
        SimpleSkinBridge bridge = new SimpleSkinBridge();
        Track t1 = new Track("t1", "Track 1", "Artist", null, 100.0, null, null, null, null, 44100, null);
        Track t2 = new Track("t2", "Track 2", "Artist", null, 120.0, null, null, null, null, 44100, null);
        List<Track> q = new ArrayList<Track>();
        q.add(t1);
        q.add(t2);
        bridge.setQueueAndPlay(q, 0);

        DefaultNavigationState nav = new DefaultNavigationState(bridge);
        GlobalKeyboardNavigator navigator = new GlobalKeyboardNavigator(bridge.getLifoStack(), nav);

        // Space: Toggle Play/Pause
        assertTrue("Playing initially", bridge.isPlaying());
        assertTrue("Space toggles pause", navigator.handleKeyEvent(new PhysicalKeyEvent(" ")));
        assertTrue("Now paused", !bridge.isPlaying());

        assertTrue("Space toggles play", navigator.handleKeyEvent(new PhysicalKeyEvent(" ")));
        assertTrue("Now playing again", bridge.isPlaying());

        // 'n': Next Track
        assertTrue("Key 'n' moves to next track", navigator.handleKeyEvent(new PhysicalKeyEvent("n")));
        assertEquals("Now at track index 1", 1, bridge.getCurrentTrackIndex());

        // 'p': Prev Track
        assertTrue("Key 'p' moves to prev track", navigator.handleKeyEvent(new PhysicalKeyEvent("p")));
        assertEquals("Now at track index 0", 0, bridge.getCurrentTrackIndex());

        // 'm': Market Visualizer jump
        assertTrue("Key 'm' jumps to market", navigator.handleKeyEvent(new PhysicalKeyEvent("m")));
        assertEquals("Menu mode is market", "market", nav.getMenuMode());

        // 'l': Lyrics View toggle
        assertTrue("Key 'l' opens lyrics view", navigator.handleKeyEvent(new PhysicalKeyEvent("l")));
        assertTrue("Player is open", nav.isPlayerOpen());
        assertEquals("Display mode is lyrics", "lyrics", nav.getPlayerDisplayMode());

        assertTrue("Key 'l' toggles back to turntable", navigator.handleKeyEvent(new PhysicalKeyEvent("l")));
        assertEquals("Display mode is turntable", "turntable", nav.getPlayerDisplayMode());

        // 's': Search library shortcut
        assertTrue("Key 's' triggers search", navigator.handleKeyEvent(new PhysicalKeyEvent("s")));
        assertTrue("Player minimized to menu", !nav.isPlayerOpen());
        assertEquals("Menu mode set to list", "list", nav.getMenuMode());
        assertTrue("Search overlay opened", nav.isSearchOpen());

        // Enter: Open Now Playing Turntable
        nav.closeSearch();
        assertTrue("Enter opens turntable player", navigator.handleKeyEvent(new PhysicalKeyEvent("Enter")));
        assertTrue("Player is open via Enter", nav.isPlayerOpen());
        assertEquals("Turntable mode active", "turntable", nav.getPlayerDisplayMode());
    }

    private static void testModifierKeyIgnored() {
        System.out.println("\n[10] Pengujian Modifier Keys (Ctrl/Alt/Meta Diabaikan)");
        DefaultNavigationState nav = new DefaultNavigationState();
        GlobalKeyboardNavigator navigator = new GlobalKeyboardNavigator(null, nav);

        // Ctrl + n (bukan skip lagu)
        PhysicalKeyEvent ctrlN = new PhysicalKeyEvent("n", 'n', true, false, false, false);
        assertTrue("Ctrl+N ignored", !navigator.handleKeyEvent(ctrlN));

        // Alt + Backspace
        PhysicalKeyEvent altBack = new PhysicalKeyEvent("Backspace", '\0', false, true, false, false);
        assertTrue("Alt+Backspace ignored", !navigator.handleKeyEvent(altBack));

        // Meta/Cmd + Space
        PhysicalKeyEvent cmdSpace = new PhysicalKeyEvent(" ", ' ', false, false, true, false);
        assertTrue("Meta+Space ignored", !navigator.handleKeyEvent(cmdSpace));
    }
}
