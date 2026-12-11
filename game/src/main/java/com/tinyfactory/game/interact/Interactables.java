package com.tinyfactory.game.interact;

import com.jme3.scene.Spatial;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Maps scene objects to what happens when you interact with them. A raycast hits a single
 * geometry (say, a machine's status light), so lookups walk up the parents until they reach
 * a registered node.
 */
public final class Interactables {

    private final Map<Spatial, Interactable> registered = new IdentityHashMap<>();

    public void register(Spatial spatial, Interactable interactable) {
        registered.put(spatial, interactable);
    }

    public void unregister(Spatial spatial) {
        registered.remove(spatial);
    }

    /** The interactable that owns this spatial, or null. */
    public Interactable find(Spatial hit) {
        for (Spatial s = hit; s != null; s = s.getParent()) {
            Interactable interactable = registered.get(s);
            if (interactable != null) {
                return interactable;
            }
        }
        return null;
    }
}
