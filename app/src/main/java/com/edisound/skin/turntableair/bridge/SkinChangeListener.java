package com.edisound.skin.turntableair.bridge;

import com.edisound.skin.turntableair.model.SkinMode;

/**
 * Listener ketika skin antarmuka aktif berganti (misal: DEFAULT <-> TURNTABLE_AIR <-> ZUNE_3D).
 * Kompatibel dengan Java 7 murni.
 */
public interface SkinChangeListener {
    void onSkinChanged(SkinMode newSkin);
}
