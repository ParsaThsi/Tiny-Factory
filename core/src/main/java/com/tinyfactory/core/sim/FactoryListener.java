package com.tinyfactory.core.sim;

/** Lets the game (rendering, sound, UI) react to the simulation without the simulation knowing about it. */
public interface FactoryListener {

    default void buildingPlaced(Building building) {
    }

    default void buildingRemoved(Building building) {
    }

    default void itemShipped(Item item, ShippingDock dock) {
    }
}
