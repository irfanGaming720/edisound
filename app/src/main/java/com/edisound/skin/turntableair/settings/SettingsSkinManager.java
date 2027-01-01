package com.edisound.skin.turntableair.settings;

import com.edisound.skin.turntableair.bridge.EdiSoundSkinBridge;
import com.edisound.skin.turntableair.model.SkinMode;
import com.edisound.skin.turntableair.model.SupportProjectInfo;
import com.edisound.skin.turntableair.nav.BackHandler;
import com.edisound.skin.turntableair.nav.BackspaceLifoStack;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Manajer Pengaturan Global & Pemilihan Skin Turntable Air.
 * 
 * Mengatur:
 * 1. Manajemen Skin Pemutar:
 *    - Mode skin aktif (TURNTABLE_AIR, DEFAULT, ZUNE_3D).
 *    - Terhubung dengan EdiSoundSkinBridge dan persistensi penyimpanan.
 * 2. Kecerahan Layar BlackBerry / Compact Display (10% s/d 100%).
 * 3. Navigasi Sub-Halaman Settings:
 *    - Terintegrasi penuh dengan BackspaceLifoStack (pendaftaran LIFO "settings-subview"
 *      sehingga tombol Backspace otomatis melangkah mundur ke menu utama Settings).
 * 4. Dukungan Proyek (Support Project) & QRIS Modal:
 *    - Pengaturan state QRIS Zoom Lightbox (70% viewport).
 *    - Terintegrasi dengan BackspaceLifoStack ("qris-zoom-lightbox") agar tombol Backspace / Escape
 *      menutup popup modal terlebih dahulu sebelum menutup sub-halaman.
 * 5. Direktori Musik & Daftar Pintasan Keyboard Fisik.
 * 
 * Kompatibel dengan Java 7 murni.
 */
public class SettingsSkinManager {

    public static final String KEY_APPEARANCE = "turntable_air_appearance";
    public static final String KEY_BRIGHTNESS = "turntable_air_brightness";
    public static final String KEY_MUSIC_FOLDER = "turntable_air_music_folder";

    public static final String BACK_HANDLER_SETTINGS_SUBVIEW = "settings-subview";
    public static final String BACK_HANDLER_QRIS_MODAL = "qris-zoom-lightbox";

    public static final int DEFAULT_BRIGHTNESS = 100;
    public static final int MIN_BRIGHTNESS = 10;
    public static final int MAX_BRIGHTNESS = 100;

    public static final String DEFAULT_MUSIC_FOLDER = "/sdcard/Music";

    private SkinMode currentSkin = SkinMode.TURNTABLE_AIR;
    private int brightness = DEFAULT_BRIGHTNESS;
    private String musicFolderPath = DEFAULT_MUSIC_FOLDER;
    private SettingsSubView currentSubView = SettingsSubView.MAIN;
    private boolean isQrisModalOpen = false;
    private boolean isRescanning = false;

    private final EdiSoundSkinBridge skinBridge;
    private final SettingsStorageAdapter storage;
    private final BackspaceLifoStack backspaceStack;

    private final List<SettingsChangeListener> listeners = new ArrayList<SettingsChangeListener>();
    private final List<KeyboardShortcut> keyboardShortcuts = new ArrayList<KeyboardShortcut>();

    public SettingsSkinManager() {
        this(null, null, null);
    }

    public SettingsSkinManager(EdiSoundSkinBridge skinBridge, SettingsStorageAdapter storage, BackspaceLifoStack backspaceStack) {
        this.skinBridge = skinBridge;
        this.storage = storage;
        this.backspaceStack = backspaceStack;

        initDefaultShortcuts();

        // Muat pengaturan yang tersimpan
        if (this.storage != null) {
            loadFromStorage();
        }

        // Sinkronisasi dengan bridge
        if (this.skinBridge != null) {
            this.currentSkin = this.skinBridge.getCurrentSkin();
        }
    }

    private void initDefaultShortcuts() {
        keyboardShortcuts.add(new KeyboardShortcut("Space", "Play / Pause Track", "Quick playback toggle"));
        keyboardShortcuts.add(new KeyboardShortcut("N", "Next Track", "Skip to next song"));
        keyboardShortcuts.add(new KeyboardShortcut("P", "Previous Track", "Return to previous song"));
        keyboardShortcuts.add(new KeyboardShortcut("M", "Market Visualizer", "Jump to Market chart view"));
        keyboardShortcuts.add(new KeyboardShortcut("L", "Lyrics View", "Toggle Now Playing & synced LRC"));
        keyboardShortcuts.add(new KeyboardShortcut("S", "Search Library", "Open & focus search bar"));
        keyboardShortcuts.add(new KeyboardShortcut("Enter", "Open Now Playing", "Expand full player / play track"));
        keyboardShortcuts.add(new KeyboardShortcut("Backspace", "Go Back", "Step back 1 screen or close overlay"));
    }

    public void loadFromStorage() {
        if (storage == null) return;

        String savedSkin = storage.getString(KEY_APPEARANCE, null);
        if (savedSkin != null) {
            this.currentSkin = SkinMode.fromId(savedSkin);
        }

        this.brightness = clampBrightness(storage.getInt(KEY_BRIGHTNESS, DEFAULT_BRIGHTNESS));
        this.musicFolderPath = storage.getString(KEY_MUSIC_FOLDER, DEFAULT_MUSIC_FOLDER);
    }

    public void saveToStorage() {
        if (storage == null) return;
        storage.putString(KEY_APPEARANCE, currentSkin.getId());
        storage.putInt(KEY_BRIGHTNESS, brightness);
        storage.putString(KEY_MUSIC_FOLDER, musicFolderPath);
        storage.commit();
    }

    // =========================================================================
    // Manajemen Skin
    // =========================================================================

    public SkinMode getCurrentSkin() {
        return currentSkin;
    }

    public void setSkin(SkinMode newSkin) {
        if (newSkin == null) newSkin = SkinMode.TURNTABLE_AIR;
        this.currentSkin = newSkin;

        if (skinBridge != null) {
            skinBridge.switchSkin(newSkin);
        }

        if (storage != null) {
            storage.putString(KEY_APPEARANCE, newSkin.getId());
            storage.commit();
        }

        notifySkinChanged(newSkin);
    }

    // =========================================================================
    // Manajemen Kecerahan Layar (10% s/d 100%)
    // =========================================================================

    public int getBrightness() {
        return brightness;
    }

    public void setBrightness(int brightness) {
        this.brightness = clampBrightness(brightness);

        if (skinBridge != null) {
            skinBridge.setBrightness(this.brightness);
        }

        if (storage != null) {
            storage.putInt(KEY_BRIGHTNESS, this.brightness);
            storage.commit();
        }

        notifyBrightnessChanged(this.brightness);
    }

    public static int clampBrightness(int val) {
        if (val < MIN_BRIGHTNESS) return MIN_BRIGHTNESS;
        if (val > MAX_BRIGHTNESS) return MAX_BRIGHTNESS;
        return val;
    }

    // =========================================================================
    // Navigasi Sub-Halaman Settings & LIFO Back Handler
    // =========================================================================

    public SettingsSubView getCurrentSubView() {
        return currentSubView;
    }

    /**
     * Berpindah ke sub-halaman Settings tertentu.
     * Jika sub-halaman bukan MAIN, mendaftarkan BackHandler ke BackspaceLifoStack
     * sehingga saat user menekan tombol Backspace atau tombol fisik kembali,
     * navigasi akan otomatis melangkah mundur ke level MAIN.
     */
    public void navigateTo(SettingsSubView subView) {
        if (subView == null) subView = SettingsSubView.MAIN;
        this.currentSubView = subView;

        if (backspaceStack != null) {
            if (subView != SettingsSubView.MAIN) {
                backspaceStack.push(BACK_HANDLER_SETTINGS_SUBVIEW, new BackHandler() {
                    @Override
                    public void onBack() {
                        navigateBackToMain();
                    }
                });
            } else {
                backspaceStack.remove(BACK_HANDLER_SETTINGS_SUBVIEW);
            }
        }

        notifySubViewChanged(subView);
    }

    /**
     * Melangkah mundur dari sub-halaman ke menu utama Settings (MAIN).
     */
    public void navigateBackToMain() {
        if (this.currentSubView != SettingsSubView.MAIN) {
            this.currentSubView = SettingsSubView.MAIN;
            if (backspaceStack != null) {
                backspaceStack.remove(BACK_HANDLER_SETTINGS_SUBVIEW);
            }
            notifySubViewChanged(SettingsSubView.MAIN);
        }
    }

    // =========================================================================
    // Modal Dukungan Proyek (Support Project) & QRIS Zoom Lightbox
    // =========================================================================

    public boolean isQrisModalOpen() {
        return isQrisModalOpen;
    }

    /**
     * Membuka modal QRIS Zoom Lightbox.
     * Mendaftarkan handler LIFO berprioritas tinggi ("qris-zoom-lightbox")
     * ke BackspaceLifoStack sehingga tombol Backspace atau Escape akan menutup lightbox terlebih dahulu.
     */
    public void openQrisModal() {
        this.isQrisModalOpen = true;

        if (backspaceStack != null) {
            backspaceStack.push(BACK_HANDLER_QRIS_MODAL, new BackHandler() {
                @Override
                public void onBack() {
                    closeQrisModal();
                }
            });
        }

        notifyQrisModalStateChanged(true);
    }

    /**
     * Menutup modal QRIS Zoom Lightbox dan mencabut handler-nya dari BackspaceLifoStack.
     */
    public void closeQrisModal() {
        if (this.isQrisModalOpen) {
            this.isQrisModalOpen = false;
            if (backspaceStack != null) {
                backspaceStack.remove(BACK_HANDLER_QRIS_MODAL);
            }
            notifyQrisModalStateChanged(false);
        }
    }

    public String getSupportTitle() {
        if (skinBridge != null) {
            return skinBridge.getSupportTitle();
        }
        return SupportProjectInfo.TITLE;
    }

    public String getSupportSubtitle() {
        if (skinBridge != null) {
            return skinBridge.getSupportSubtitle();
        }
        return SupportProjectInfo.SUBTITLE;
    }

    public String getSupportDescription() {
        if (skinBridge != null) {
            return skinBridge.getSupportDescription();
        }
        return SupportProjectInfo.DESCRIPTION;
    }

    public String getSociaBuzzUrl() {
        if (skinBridge != null) {
            return skinBridge.getSociaBuzzUrl();
        }
        return SupportProjectInfo.SOCIABUZZ_URL;
    }

    public String getQrisStoreName() {
        if (skinBridge != null) {
            return skinBridge.getQrisStoreName();
        }
        return SupportProjectInfo.QRIS_STORE_NAME;
    }

    public String getQrisNmid() {
        if (skinBridge != null) {
            return skinBridge.getQrisNmid();
        }
        return SupportProjectInfo.QRIS_NMID;
    }

    public String getQrisImageAsset() {
        if (skinBridge != null) {
            return skinBridge.getQrisImageUri();
        }
        return SupportProjectInfo.QRIS_IMAGE_ASSET;
    }

    // =========================================================================
    // Direktori Musik & Pustaka
    // =========================================================================

    public String getMusicFolderPath() {
        return musicFolderPath;
    }

    public void setMusicFolderPath(String musicFolderPath) {
        if (musicFolderPath == null || musicFolderPath.trim().isEmpty()) {
            musicFolderPath = DEFAULT_MUSIC_FOLDER;
        }
        this.musicFolderPath = musicFolderPath;

        if (storage != null) {
            storage.putString(KEY_MUSIC_FOLDER, this.musicFolderPath);
            storage.commit();
        }

        notifyMusicFolderChanged(this.musicFolderPath);
    }

    public boolean isRescanning() {
        return isRescanning;
    }

    public void setRescanning(boolean rescanning) {
        this.isRescanning = rescanning;
    }

    // =========================================================================
    // Pintasan Keyboard Fisik
    // =========================================================================

    public List<KeyboardShortcut> getKeyboardShortcuts() {
        return Collections.unmodifiableList(keyboardShortcuts);
    }

    // =========================================================================
    // Listener Dispatcher
    // =========================================================================

    public void addListener(SettingsChangeListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(SettingsChangeListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    private void notifySkinChanged(SkinMode skin) {
        for (int i = 0; i < listeners.size(); i++) {
            try {
                listeners.get(i).onSkinChanged(skin);
            } catch (Exception ignored) {}
        }
    }

    private void notifyBrightnessChanged(int brightness) {
        for (int i = 0; i < listeners.size(); i++) {
            try {
                listeners.get(i).onBrightnessChanged(brightness);
            } catch (Exception ignored) {}
        }
    }

    private void notifySubViewChanged(SettingsSubView subView) {
        for (int i = 0; i < listeners.size(); i++) {
            try {
                listeners.get(i).onSubViewChanged(subView);
            } catch (Exception ignored) {}
        }
    }

    private void notifyQrisModalStateChanged(boolean isOpen) {
        for (int i = 0; i < listeners.size(); i++) {
            try {
                listeners.get(i).onQrisModalStateChanged(isOpen);
            } catch (Exception ignored) {}
        }
    }

    private void notifyMusicFolderChanged(String path) {
        for (int i = 0; i < listeners.size(); i++) {
            try {
                listeners.get(i).onMusicFolderChanged(path);
            } catch (Exception ignored) {}
        }
    }
}
