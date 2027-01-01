package com.edisound.skin.zune3d.input;

/**
 * Listener interface for Zune 3D input events.
 * Compatible with pure Java 7.
 */
public interface ZuneInputListener {

    /**
     * Fired on rotary dial clockwise rotation or downward navigation.
     * @param steps Velocity-scaled step count (1-5)
     */
    void onStepForward(int steps);

    /**
     * Fired on rotary dial counter-clockwise rotation or upward navigation.
     * @param steps Velocity-scaled step count (1-5)
     */
    void onStepBackward(int steps);

    /**
     * Fired when Space or Enter is pressed for primary action / select.
     */
    void onSelect();

    /**
     * Fired when Backspace or Escape is pressed without modal handlers.
     */
    void onBack();

    /**
     * Fired when Space is pressed in Now Playing mode to toggle playback.
     */
    void onPlayPause();

    /**
     * Fired on Right Arrow key to skip to next track.
     */
    void onNextTrack();

    /**
     * Fired on Left Arrow key to skip to previous track.
     */
    void onPrevTrack();

    /**
     * Fired on 'm' / 'M' key to toggle menu / panorama.
     */
    void onMenuToggle();

    /**
     * Fired when the active 2D panorama section changes due to edge boundary overflow.
     * @param newSectionIndex Target section (0..4)
     * @param oldSectionIndex Previous section
     */
    void onSectionChanged(int newSectionIndex, int oldSectionIndex);

    /**
     * Fired when an item within a section is selected or navigated to.
     * @param sectionIndex Active section index
     * @param itemIndex Active item index within section
     */
    void onItemSelected(int sectionIndex, int itemIndex);
}
