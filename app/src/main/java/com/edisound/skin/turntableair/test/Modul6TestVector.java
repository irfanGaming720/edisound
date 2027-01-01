package com.edisound.skin.turntableair.test;

import com.edisound.skin.turntableair.bridge.AudioEngineAdapter;
import com.edisound.skin.turntableair.bridge.EdiSoundSkinBridge;
import com.edisound.skin.turntableair.bridge.SimpleAudioEngineAdapter;
import com.edisound.skin.turntableair.bridge.SimpleSkinBridge;
import com.edisound.skin.turntableair.model.EqPreset;
import com.edisound.skin.turntableair.model.SkinMode;
import com.edisound.skin.turntableair.model.SupportProjectInfo;
import com.edisound.skin.turntableair.nav.BackspaceLifoStack;
import com.edisound.skin.turntableair.settings.EqualizerBand;
import com.edisound.skin.turntableair.settings.EqualizerController;
import com.edisound.skin.turntableair.settings.EqualizerListener;
import com.edisound.skin.turntableair.settings.InMemorySettingsStorage;
import com.edisound.skin.turntableair.settings.KeyboardShortcut;
import com.edisound.skin.turntableair.settings.SettingsChangeListener;
import com.edisound.skin.turntableair.settings.SettingsSkinManager;
import com.edisound.skin.turntableair.settings.SettingsStorageAdapter;
import com.edisound.skin.turntableair.settings.SettingsSubView;
import java.util.List;

/**
 * Test Vector Verifikasi Modul 6: EqualizerController & SettingsSkinManager.
 * 
 * Menguji:
 * 1. Frekuensi, label, peran, dan pembatasan gain 5-Band EQ (-12dB s/d +12dB).
 * 2. Pemilihan Preset EQ (Flat, Vocal Forward, Warm Bass, Acoustic, Hi-Res Clarity).
 * 3. Perpindahan otomatis ke CUSTOM saat slider band digeser manual.
 * 4. Sinkronisasi dua arah EqualizerController dengan AudioEngineAdapter.
 * 5. Persistensi pengaturan EQ & Skin melalui SettingsStorageAdapter (simulasi SharedPreferences).
 * 6. Manajemen Skin (TURNTABLE_AIR, DEFAULT, ZUNE_3D) & pemetaan alias "appearance" -> SKINS.
 * 7. Kontrol kecerahan layar BlackBerry (10% s/d 100%, clamping).
 * 8. Navigasi sub-halaman Settings terintegrasi Backspace LIFO Stack (kembali ke level MAIN).
 * 9. Dukungan Proyek (Support Project) & LIFO Pop QRIS Zoom Lightbox.
 * 10. Daftar pintasan keyboard fisik & uji performa/benchmark.
 * 
 * Kompatibel dengan Java 7 murni.
 */
public class Modul6TestVector {

    private static int totalTests = 0;
    private static int passedTests = 0;

    public static void main(String[] args) {
        System.out.println("===============================================================");
        System.out.println("   MODUL 6 TEST VECTOR: EqualizerController & SettingsManager  ");
        System.out.println("===============================================================\n");

        testEqualizerBandsAndClamping();
        testEqualizerPresets();
        testAutoCustomSwitchOnManualBandChange();
        testEqualizerAudioEngineSync();
        testStoragePersistence();
        testSkinManagementAndAlias();
        testBrightnessControl();
        testSubViewNavigationAndLifoBack();
        testSupportProjectAndQrisModalLifo();
        testKeyboardShortcutsAndBenchmark();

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
            System.err.println("  [FAIL] " + testName + " -> Expected: " + expected + ", Got: " + actual);
        }
    }

    private static void assertEqualsDelta(String testName, double expected, double actual, double delta) {
        totalTests++;
        if (Math.abs(expected - actual) <= delta) {
            passedTests++;
            System.out.println("  [PASS] " + testName + " -> " + String.format("%.2f", actual));
        } else {
            System.err.println("  [FAIL] " + testName + " -> Expected: " + expected + ", Got: " + actual);
        }
    }

    // 1. Pengujian 5-Band Hardware Equalizer & Frequency Alignment
    private static void testEqualizerBandsAndClamping() {
        System.out.println("[1] Pengujian 5-Band Hardware Equalizer & Clamping");
        EqualizerController eq = new EqualizerController();

        assertEquals("Band Count is 5", 5, eq.getBands().length);
        assertEquals("Band 0 freq 60Hz", 60, eq.getBand(0).getFrequencyHz());
        assertEquals("Band 1 freq 230Hz", 230, eq.getBand(1).getFrequencyHz());
        assertEquals("Band 2 freq 910Hz", 910, eq.getBand(2).getFrequencyHz());
        assertEquals("Band 3 freq 3600Hz", 3600, eq.getBand(3).getFrequencyHz());
        assertEquals("Band 4 freq 14000Hz", 14000, eq.getBand(4).getFrequencyHz());

        assertEquals("Band 0 label is 60Hz", "60Hz", eq.getBand(0).getFrequencyLabel());
        assertEquals("Band 0 role is Depth", "Depth", eq.getBand(0).getRole());
        assertEquals("Band 2 role is Vocal", "Vocal", eq.getBand(2).getRole());
        assertEquals("Band 4 role is Sparkle", "Sparkle", eq.getBand(4).getRole());

        // Test Clamping -15.0dB -> -12.0dB
        eq.setBandGain(0, -15.0f);
        assertEqualsDelta("Min gain clamped to -12.0dB", -12.0, eq.getBandGain(0), 0.01);

        // Test Clamping +18.0dB -> +12.0dB
        eq.setBandGain(4, 18.0f);
        assertEqualsDelta("Max gain clamped to +12.0dB", 12.0, eq.getBandGain(4), 0.01);

        // Test 0.5dB step rounding: 3.2 -> 3.0, 3.3 -> 3.5
        eq.setBandGain(1, 3.2f);
        assertEqualsDelta("Rounding 3.2 to 3.0", 3.0, eq.getBandGain(1), 0.01);

        eq.setBandGain(1, 3.3f);
        assertEqualsDelta("Rounding 3.3 to 3.5", 3.5, eq.getBandGain(1), 0.01);
    }

    // 2. Pengujian Pemilihan Preset Equalizer
    private static void testEqualizerPresets() {
        System.out.println("\n[2] Pengujian Pemilihan Preset Equalizer");
        EqualizerController eq = new EqualizerController();

        final boolean[] listenerFired = new boolean[1];
        final EqPreset[] reportedPreset = new EqPreset[1];
        eq.addListener(new EqualizerListener() {
            @Override
            public void onPresetChanged(EqPreset newPreset, float[] gains) {
                listenerFired[0] = true;
                reportedPreset[0] = newPreset;
            }

            @Override
            public void onBandGainChanged(int bandIndex, float newGainDb, EqPreset currentPreset) {}
        });

        // Default preset
        assertEquals("Default Preset is VOCAL_FORWARD", EqPreset.VOCAL_FORWARD, eq.getPreset());
        assertEqualsDelta("Vocal Forward 910Hz gain is 4.5dB", 4.5, eq.getBandGain(2), 0.01);

        // Switch to FLAT
        eq.setPreset(EqPreset.FLAT);
        assertEquals("Preset changed to FLAT", EqPreset.FLAT, eq.getPreset());
        assertTrue("Listener reported onPresetChanged", listenerFired[0]);
        assertEquals("Reported preset is FLAT", EqPreset.FLAT, reportedPreset[0]);
        for (int i = 0; i < 5; i++) {
            assertEqualsDelta("Flat band " + i + " is 0.0dB", 0.0, eq.getBandGain(i), 0.01);
        }

        // Switch to WARM_BASS
        eq.setPreset(EqPreset.WARM_BASS);
        assertEquals("Preset changed to WARM_BASS", EqPreset.WARM_BASS, eq.getPreset());
        assertEqualsDelta("Warm Bass 60Hz is +7.0dB", 7.0, eq.getBandGain(0), 0.01);
        assertEqualsDelta("Warm Bass 230Hz is +5.0dB", 5.0, eq.getBandGain(1), 0.01);

        // Switch to ACOUSTIC
        eq.setPreset(EqPreset.ACOUSTIC);
        assertEquals("Preset changed to ACOUSTIC", EqPreset.ACOUSTIC, eq.getPreset());
        assertEqualsDelta("Acoustic 14kHz is +4.0dB", 4.0, eq.getBandGain(4), 0.01);

        // Switch to HI_RES_CLARITY
        eq.setPreset(EqPreset.HI_RES_CLARITY);
        assertEquals("Preset changed to HI_RES_CLARITY", EqPreset.HI_RES_CLARITY, eq.getPreset());
        assertEqualsDelta("Hi-Res Clarity 14kHz is +7.0dB", 7.0, eq.getBandGain(4), 0.01);
    }

    // 3. Pengujian Perpindahan Otomatis ke CUSTOM
    private static void testAutoCustomSwitchOnManualBandChange() {
        System.out.println("\n[3] Pengujian Auto-Switch ke CUSTOM saat Manual Band Gain");
        EqualizerController eq = new EqualizerController();
        eq.setPreset(EqPreset.VOCAL_FORWARD);
        assertEquals("Initial preset is VOCAL_FORWARD", EqPreset.VOCAL_FORWARD, eq.getPreset());

        final boolean[] bandFired = new boolean[1];
        final int[] reportedBand = new int[1];
        final float[] reportedGain = new float[1];
        eq.addListener(new EqualizerListener() {
            @Override
            public void onPresetChanged(EqPreset newPreset, float[] gains) {}

            @Override
            public void onBandGainChanged(int bandIndex, float newGainDb, EqPreset currentPreset) {
                bandFired[0] = true;
                reportedBand[0] = bandIndex;
                reportedGain[0] = newGainDb;
            }
        });

        // User geser slider Band 2 (Mid 910Hz) dari 4.5dB ke 6.0dB
        eq.setBandGain(2, 6.0f);
        assertTrue("onBandGainChanged fired", bandFired[0]);
        assertEquals("Reported band index is 2", 2, reportedBand[0]);
        assertEqualsDelta("Reported gain is 6.0dB", 6.0, reportedGain[0], 0.01);
        assertEqualsDelta("Current band 2 is 6.0dB", 6.0, eq.getBandGain(2), 0.01);
        assertEquals("Preset automatically switched to CUSTOM", EqPreset.CUSTOM, eq.getPreset());

        // Band lain tidak terpengaruh
        assertEqualsDelta("Band 0 remains -1.0dB", -1.0, eq.getBandGain(0), 0.01);
        assertEqualsDelta("Band 1 remains 0.0dB", 0.0, eq.getBandGain(1), 0.01);
        assertEqualsDelta("Band 3 remains 5.0dB", 5.0, eq.getBandGain(3), 0.01);
        assertEqualsDelta("Band 4 remains 2.0dB", 2.0, eq.getBandGain(4), 0.01);
    }

    // 4. Pengujian Sinkronisasi Dua Arah dengan AudioEngineAdapter
    private static void testEqualizerAudioEngineSync() {
        System.out.println("\n[4] Pengujian Sinkronisasi Dua Arah dengan AudioEngineAdapter");
        AudioEngineAdapter engine = new SimpleAudioEngineAdapter();
        EqualizerController eq = new EqualizerController();
        eq.setAudioEngine(engine);

        // Set preset via controller -> sinkron ke engine
        eq.setPreset(EqPreset.WARM_BASS);
        assertEquals("Engine preset matches controller (WARM_BASS)", EqPreset.WARM_BASS, engine.getEqPreset());
        assertEqualsDelta("Engine Band 0 gain is 7.0dB", 7.0, engine.getEqGains()[0], 0.01);

        // Adjust band via controller -> sinkron ke engine
        eq.setBandGain(0, 8.5f);
        assertEquals("Engine preset switched to CUSTOM", EqPreset.CUSTOM, engine.getEqPreset());
        assertEqualsDelta("Engine Band 0 updated to 8.5dB", 8.5, engine.getEqGains()[0], 0.01);

        // Reset to default
        eq.resetToDefault();
        assertEquals("Engine preset reset to VOCAL_FORWARD", EqPreset.VOCAL_FORWARD, engine.getEqPreset());
    }

    // 5. Pengujian Persistensi State Storage Adapter
    private static void testStoragePersistence() {
        System.out.println("\n[5] Pengujian Persistensi State Storage Adapter (SharedPreferences Simulation)");
        SettingsStorageAdapter storage = new InMemorySettingsStorage();
        EqualizerController eq1 = new EqualizerController(null, storage);

        // Simpan nilai custom
        eq1.setBandGain(2, 6.5f);
        eq1.setBandGain(4, 8.0f);
        assertEquals("eq1 preset is CUSTOM", EqPreset.CUSTOM, eq1.getPreset());

        // Buat instance baru dengan storage yang sama (simulasi app restart)
        EqualizerController eq2 = new EqualizerController(null, storage);
        assertEquals("eq2 restored CUSTOM preset", EqPreset.CUSTOM, eq2.getPreset());
        assertEqualsDelta("eq2 restored Band 2 gain 6.5dB", 6.5, eq2.getBandGain(2), 0.01);
        assertEqualsDelta("eq2 restored Band 4 gain 8.0dB", 8.0, eq2.getBandGain(4), 0.01);
    }

    // 6. Pengujian Manajemen Skin & Alias "appearance" -> SKINS
    private static void testSkinManagementAndAlias() {
        System.out.println("\n[6] Pengujian Manajemen Skin & Pemetaan Alias 'appearance'");
        EdiSoundSkinBridge bridge = new SimpleSkinBridge();
        SettingsStorageAdapter storage = new InMemorySettingsStorage();
        BackspaceLifoStack stack = new BackspaceLifoStack();
        SettingsSkinManager manager = new SettingsSkinManager(bridge, storage, stack);

        assertEquals("Default skin is TURNTABLE_AIR", SkinMode.TURNTABLE_AIR, manager.getCurrentSkin());

        final boolean[] skinFired = new boolean[1];
        manager.addListener(new SettingsChangeListener() {
            @Override
            public void onSkinChanged(SkinMode newSkin) {
                skinFired[0] = true;
            }

            @Override
            public void onBrightnessChanged(int newBrightness) {}

            @Override
            public void onSubViewChanged(SettingsSubView newSubView) {}

            @Override
            public void onQrisModalStateChanged(boolean isOpen) {}

            @Override
            public void onMusicFolderChanged(String newPath) {}
        });

        // Switch skin to DEFAULT
        manager.setSkin(SkinMode.DEFAULT);
        assertEquals("Current skin is DEFAULT", SkinMode.DEFAULT, manager.getCurrentSkin());
        assertEquals("Bridge skin updated to DEFAULT", SkinMode.DEFAULT, bridge.getCurrentSkin());
        assertTrue("Listener onSkinChanged fired", skinFired[0]);
        assertEquals("Storage saved appearance as default-edisound", "default-edisound", storage.getString(SettingsSkinManager.KEY_APPEARANCE, null));

        // Switch skin to ZUNE_3D
        manager.setSkin(SkinMode.ZUNE_3D);
        assertEquals("Current skin is ZUNE_3D", SkinMode.ZUNE_3D, manager.getCurrentSkin());

        // Alias check: "appearance" string mapping to SKINS
        assertEquals("fromId('appearance') -> SKINS", SettingsSubView.SKINS, SettingsSubView.fromId("appearance"));
        assertEquals("fromId('skins') -> SKINS", SettingsSubView.SKINS, SettingsSubView.fromId("skins"));
        assertEquals("fromId('equalizer') -> EQUALIZER", SettingsSubView.EQUALIZER, SettingsSubView.fromId("equalizer"));
        assertEquals("fromId('unknown') -> MAIN", SettingsSubView.MAIN, SettingsSubView.fromId("unknown"));
    }

    // 7. Pengujian Kontrol Kecerahan Layar BlackBerry
    private static void testBrightnessControl() {
        System.out.println("\n[7] Pengujian Kontrol Kecerahan Layar BlackBerry (10% s/d 100%)");
        SettingsStorageAdapter storage = new InMemorySettingsStorage();
        SettingsSkinManager manager = new SettingsSkinManager(null, storage, null);

        assertEquals("Default brightness is 100", 100, manager.getBrightness());

        manager.setBrightness(75);
        assertEquals("Brightness set to 75", 75, manager.getBrightness());
        assertEquals("Storage brightness is 75", 75, storage.getInt(SettingsSkinManager.KEY_BRIGHTNESS, 0));

        // Clamping minimum 10
        manager.setBrightness(3);
        assertEquals("Brightness clamped to min 10", 10, manager.getBrightness());

        // Clamping maximum 100
        manager.setBrightness(150);
        assertEquals("Brightness clamped to max 100", 100, manager.getBrightness());
    }

    // 8. Pengujian Navigasi Sub-Halaman & LIFO Back Handler
    private static void testSubViewNavigationAndLifoBack() {
        System.out.println("\n[8] Pengujian Navigasi Sub-Halaman & LIFO Back Handler");
        BackspaceLifoStack stack = new BackspaceLifoStack();
        SettingsSkinManager manager = new SettingsSkinManager(null, null, stack);

        assertEquals("Initial sub-view is MAIN", SettingsSubView.MAIN, manager.getCurrentSubView());
        assertTrue("Initial sub-view isMain()", manager.getCurrentSubView().isMain());
        assertEquals("Initial stack size is 0", 0, stack.size());

        // Navigate to SKINS
        manager.navigateTo(SettingsSubView.SKINS);
        assertEquals("Current sub-view is SKINS", SettingsSubView.SKINS, manager.getCurrentSubView());
        assertEquals("Stack has 1 handler", 1, stack.size());
        assertEquals("Top handler is settings-subview", SettingsSkinManager.BACK_HANDLER_SETTINGS_SUBVIEW, stack.peekId());

        // Press Backspace -> stack.pop()
        boolean handled = stack.pop();
        assertTrue("Backspace handled by settings-subview", handled);
        assertEquals("Sub-view stepped back to MAIN", SettingsSubView.MAIN, manager.getCurrentSubView());
        assertEquals("Stack size is back to 0", 0, stack.size());

        // Navigate to EQUALIZER then call navigateBackToMain() explicitly
        manager.navigateTo(SettingsSubView.EQUALIZER);
        assertEquals("Current sub-view is EQUALIZER", SettingsSubView.EQUALIZER, manager.getCurrentSubView());
        assertEquals("Stack has 1 handler", 1, stack.size());

        manager.navigateBackToMain();
        assertEquals("Current sub-view is MAIN", SettingsSubView.MAIN, manager.getCurrentSubView());
        assertEquals("Stack size is 0", 0, stack.size());
    }

    // 9. Pengujian Support Project & Modal QRIS Zoom Lightbox
    private static void testSupportProjectAndQrisModalLifo() {
        System.out.println("\n[9] Pengujian Support Project & LIFO Pop QRIS Zoom Lightbox");
        BackspaceLifoStack stack = new BackspaceLifoStack();
        SettingsSkinManager manager = new SettingsSkinManager(null, null, stack);

        assertEquals("QRIS Store Name", "Toserba Irfan Store", manager.getQrisStoreName());
        assertEquals("QRIS NMID", "ID1026529262572", manager.getQrisNmid());
        assertEquals("SociaBuzz URL", "https://sociabuzz.com/irfanae", manager.getSociaBuzzUrl());
        assertEquals("QRIS Image Asset", "qris-support.jpg", manager.getQrisImageAsset());

        // 1. User masuk ke sub-halaman SUPPORT
        manager.navigateTo(SettingsSubView.SUPPORT);
        assertEquals("Current sub-view is SUPPORT", SettingsSubView.SUPPORT, manager.getCurrentSubView());
        assertEquals("Stack size 1 (settings-subview)", 1, stack.size());

        // 2. User klik QRIS untuk zoom lightbox (70% viewport)
        manager.openQrisModal();
        assertTrue("QRIS Modal is open", manager.isQrisModalOpen());
        assertEquals("Stack size 2 (settings-subview + qris-zoom-lightbox)", 2, stack.size());
        assertEquals("Top handler is qris-zoom-lightbox", SettingsSkinManager.BACK_HANDLER_QRIS_MODAL, stack.peekId());

        // 3. User tekan Backspace / Escape pertama kali -> menutup QRIS modal terlebih dahulu
        boolean firstPop = stack.pop();
        assertTrue("First Backspace handled", firstPop);
        assertTrue("QRIS Modal is closed", !manager.isQrisModalOpen());
        assertEquals("Sub-view remains SUPPORT", SettingsSubView.SUPPORT, manager.getCurrentSubView());
        assertEquals("Stack size is 1", 1, stack.size());

        // 4. User tekan Backspace kedua kali -> kembali dari sub-halaman SUPPORT ke level MAIN
        boolean secondPop = stack.pop();
        assertTrue("Second Backspace handled", secondPop);
        assertEquals("Sub-view stepped back to MAIN", SettingsSubView.MAIN, manager.getCurrentSubView());
        assertEquals("Stack size is 0", 0, stack.size());
    }

    // 10. Pengujian Pintasan Keyboard & Benchmark
    private static void testKeyboardShortcutsAndBenchmark() {
        System.out.println("\n[10] Pengujian Pintasan Keyboard Fisik & Benchmark");
        SettingsSkinManager manager = new SettingsSkinManager();

        List<KeyboardShortcut> shortcuts = manager.getKeyboardShortcuts();
        assertEquals("8 standard shortcuts registered", 8, shortcuts.size());
        assertEquals("First shortcut is Space", "Space", shortcuts.get(0).getKey());
        assertEquals("Last shortcut is Backspace", "Backspace", shortcuts.get(7).getKey());

        // Benchmark: 50.000 pergantian preset & gain update
        EqualizerController eq = new EqualizerController();
        long start = System.currentTimeMillis();
        for (int i = 0; i < 50000; i++) {
            eq.setBandGain(i % 5, (float) ((i % 24) - 12));
            if (i % 1000 == 0) {
                eq.setPreset(EqPreset.VOCAL_FORWARD);
            }
        }
        long duration = System.currentTimeMillis() - start;
        System.out.println("  Benchmark: 50.000 EQ operations selesai dalam " + duration + " ms.");
        assertTrue("50.000 EQ ops < 200 ms (high performance)", duration < 200);
    }
}
