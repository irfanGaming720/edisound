package com.edisound.skin.turntableair.nav;

import com.edisound.skin.turntableair.bridge.EdiSoundSkinBridge;

/**
 * Implementasi default NavigationState untuk runtime Java 7.
 * Menghubungkan state visual menu dan layar pemutar dengan EdiSoundSkinBridge.
 * Kompatibel dengan Java 7 murni.
 */
public class DefaultNavigationState implements NavigationState {

    private boolean textInputFocused = false;
    private boolean searchOpen = false;
    private String searchQuery = "";
    private boolean playerOpen = false;
    private String activeView = "menu"; // "menu" | "player"
    private String playerDisplayMode = "turntable"; // "turntable" | "lyrics"
    private String menuMode = "list"; // "list" | "cards" | "market" | "settings"

    private final EdiSoundSkinBridge bridge;

    public DefaultNavigationState() {
        this(null);
    }

    public DefaultNavigationState(EdiSoundSkinBridge bridge) {
        this.bridge = bridge;
    }

    @Override
    public boolean isTextInputFocused() {
        return textInputFocused;
    }

    @Override
    public void setTextInputFocused(boolean focused) {
        this.textInputFocused = focused;
    }

    @Override
    public boolean isSearchOpen() {
        return searchOpen;
    }

    @Override
    public void setIsSearchOpen(boolean open) {
        this.searchOpen = open;
    }

    @Override
    public String getSearchQuery() {
        return searchQuery;
    }

    @Override
    public void setSearchQuery(String query) {
        this.searchQuery = (query != null) ? query : "";
    }

    @Override
    public void openSearch() {
        this.searchOpen = true;
        this.textInputFocused = true;
    }

    @Override
    public void closeSearch() {
        this.searchOpen = false;
        this.searchQuery = "";
        this.textInputFocused = false;
    }

    @Override
    public boolean isPlayerOpen() {
        return playerOpen || "player".equalsIgnoreCase(activeView);
    }

    @Override
    public void setIsPlayerOpen(boolean open) {
        this.playerOpen = open;
        this.activeView = open ? "player" : "menu";
    }

    @Override
    public String getActiveView() {
        return activeView;
    }

    @Override
    public void setActiveView(String view) {
        this.activeView = (view != null) ? view : "menu";
        this.playerOpen = "player".equalsIgnoreCase(this.activeView);
    }

    @Override
    public String getPlayerDisplayMode() {
        return playerDisplayMode;
    }

    @Override
    public void setPlayerDisplayMode(String mode) {
        this.playerDisplayMode = ("lyrics".equalsIgnoreCase(mode)) ? "lyrics" : "turntable";
    }

    @Override
    public void togglePlayerDisplayMode() {
        if ("lyrics".equalsIgnoreCase(this.playerDisplayMode)) {
            this.playerDisplayMode = "turntable";
        } else {
            this.playerDisplayMode = "lyrics";
        }
    }

    @Override
    public String getMenuMode() {
        return menuMode;
    }

    @Override
    public void setMenuMode(String mode) {
        this.menuMode = (mode != null) ? mode : "list";
    }

    @Override
    public boolean hasCurrentTrack() {
        if (bridge != null) {
            return bridge.getCurrentTrack() != null;
        }
        return false;
    }

    @Override
    public void togglePlay() {
        if (bridge != null) {
            bridge.togglePlayPause();
        }
    }

    @Override
    public void nextTrack() {
        if (bridge != null) {
            bridge.nextTrack();
        }
    }

    @Override
    public void prevTrack() {
        if (bridge != null) {
            bridge.prevTrack();
        }
    }
}
