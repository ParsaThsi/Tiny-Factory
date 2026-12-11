package com.tinyfactory.game.interact;

import com.jme3.scene.Node;

/** What the player is carrying: one box, or nothing. */
public final class Hands {

    private final Node holdRoot;
    private BoxEntity held;

    /** @param holdRoot where a carried box's model lives while held (outside the raycast world) */
    public Hands(Node holdRoot) {
        this.holdRoot = holdRoot;
    }

    public boolean isEmpty() {
        return held == null;
    }

    public BoxEntity held() {
        return held;
    }

    public void hold(BoxEntity box) {
        if (held != null) {
            throw new IllegalStateException("Already holding " + held.box().describe());
        }
        held = box;
        holdRoot.attachChild(box.node());
    }

    /** Lets go of the box and returns it; its model is detached from the scene. */
    public BoxEntity release() {
        BoxEntity box = held;
        held = null;
        if (box != null) {
            box.node().removeFromParent();
        }
        return box;
    }
}
