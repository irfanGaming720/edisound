package com.edisound.skin.turntableair.nav;

/**
 * Entri pendaftaran handler dalam BackspaceLifoStack.
 * Menyimpan ID unik dan referensi callback BackHandler.
 * Kompatibel dengan Java 7 murni.
 */
public class BackHandlerEntry {
    private final String id;
    private final BackHandler handler;

    public BackHandlerEntry(String id, BackHandler handler) {
        this.id = (id != null) ? id : "";
        this.handler = handler;
    }

    public String getId() {
        return id;
    }

    public BackHandler getHandler() {
        return handler;
    }
}
