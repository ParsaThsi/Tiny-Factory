package com.tinyfactory.game.interact;

/** Something the player can look at and press E on. */
public interface Interactable {

    /**
     * Text shown under the crosshair while looking at this, or null for nothing.
     * Start the line with "E  " when pressing E will do something.
     */
    String prompt(Hands hands);

    /** Called when the player presses E while looking at this. */
    void interact(Hands hands);
}
