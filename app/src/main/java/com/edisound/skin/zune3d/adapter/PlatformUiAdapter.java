package com.edisound.skin.zune3d.adapter;

/**
 * Adapter interface handling OS-level UI features:
 * Window brightness, toast messages, browser intents, and skin switching.
 * Compatible with pure Java 7 and Android API 18+.
 */
public interface PlatformUiAdapter {

    interface SkinSwitchListener {
        void onSkinSwitched(String skinId);
    }

    void showToast(String message);

    void setBrightness(int levelPercent);

    int getBrightness();

    void openExternalUrl(String url);

    void switchSkin(String targetSkinId);

    void requestRender();

    void setSkinSwitchListener(SkinSwitchListener listener);
}
