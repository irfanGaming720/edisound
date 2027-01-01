package com.edisound.skin.zune3d.input;

/**
 * Entry model stored inside BackspaceLifoStack.
 * Compatible with pure Java 7.
 */
public class BackHandlerEntry {

    private final String id;
    private final BackHandler handler;

    public BackHandlerEntry(String id, BackHandler handler) {
        if (id == null) {
            throw new IllegalArgumentException("BackHandlerEntry id cannot be null");
        }
        this.id = id;
        this.handler = handler;
    }

    public String getId() {
        return id;
    }

    public BackHandler getHandler() {
        return handler;
    }
}
