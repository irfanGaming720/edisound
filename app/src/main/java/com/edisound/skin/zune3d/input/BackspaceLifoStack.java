package com.edisound.skin.zune3d.input;

import java.util.ArrayList;
import java.util.List;

/**
 * LIFO (Last In First Out) stack for modal hierarchy, popups, playlist dialogs,
 * Settings sub-views, and 70% QRIS zoom lightbox.
 * Direct translation of useBackHandler.ts and BackspaceLifoStack.
 * Compatible with pure Java 7.
 */
public class BackspaceLifoStack {

    private final List<BackHandlerEntry> stack = new ArrayList<BackHandlerEntry>();

    /**
     * Registers a new handler at the top of the LIFO stack.
     * If an entry with the same ID already exists, it is removed first
     * and re-added to the top (highest priority).
     */
    public synchronized void push(String id, BackHandler handler) {
        if (id == null || handler == null) return;
        remove(id);
        stack.add(new BackHandlerEntry(id, handler));
    }

    /**
     * Removes a handler by ID (e.g. when closed via tap/touch).
     */
    public synchronized boolean remove(String id) {
        if (id == null) return false;
        for (int i = stack.size() - 1; i >= 0; i--) {
            if (stack.get(i).getId().equals(id)) {
                stack.remove(i);
                return true;
            }
        }
        return false;
    }

    /**
     * Pops and executes the top handler.
     * @return true if a handler was executed, false if stack was empty.
     */
    public synchronized boolean pop() {
        if (stack.isEmpty()) {
            return false;
        }
        BackHandlerEntry top = stack.remove(stack.size() - 1);
        try {
            if (top.getHandler() != null) {
                top.getHandler().onBack();
            }
        } catch (Exception e) {
            System.err.println("[BackspaceLifoStack] Error executing back handler '" + top.getId() + "': " + e.getMessage());
        }
        return true;
    }

    /**
     * Returns the ID of the top handler without removing it.
     */
    public synchronized String peekId() {
        if (stack.isEmpty()) return null;
        return stack.get(stack.size() - 1).getId();
    }

    /**
     * Checks if there are active modal handlers on the stack.
     */
    public synchronized boolean hasHandlers() {
        return !stack.isEmpty();
    }

    /**
     * Returns count of active handlers.
     */
    public synchronized int size() {
        return stack.size();
    }

    /**
     * Closes and executes all handlers from top to bottom, emptying the stack.
     */
    public synchronized void closeAll() {
        while (!stack.isEmpty()) {
            pop();
        }
    }

    /**
     * Clears all handlers without executing callbacks.
     */
    public synchronized void clear() {
        stack.clear();
    }
}
