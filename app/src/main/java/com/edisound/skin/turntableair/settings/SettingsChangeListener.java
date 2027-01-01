package com.edisound.skin.turntableair.settings;

import com.edisound.skin.turntableair.model.SkinMode;

/**
 * Pendengar perubahan status pengaturan global dan navigasi sub-halaman Settings.
 * Kompatibel dengan Java 7 murni.
 */
public interface SettingsChangeListener {

    /** Dipanggil saat mode skin/tampilan diubah (misal dari TURNTABLE_AIR ke DEFAULT atau ZUNE_3D) */
    void onSkinChanged(SkinMode newSkin);

    /** Dipanggil saat kecerahan layar BlackBerry diatur (10% s/d 100%) */
    void onBrightnessChanged(int newBrightness);

    /** Dipanggil saat sub-tampilan Settings berpindah (misal dari MAIN ke SKINS, EQUALIZER, dll) */
    void onSubViewChanged(SettingsSubView newSubView);

    /** Dipanggil saat modal QRIS Zoom Lightbox dibuka atau ditutup */
    void onQrisModalStateChanged(boolean isOpen);

    /** Dipanggil saat direktori folder pustaka musik diperbarui */
    void onMusicFolderChanged(String newPath);
}
