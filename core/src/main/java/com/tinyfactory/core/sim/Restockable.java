package com.tinyfactory.core.sim;

import com.tinyfactory.core.data.ItemType;

/** Something the player can refill straight from a box (machines, hoppers, later the workstation). */
public interface Restockable {

    /** How many of this item it can take right now; 0 if it doesn't use the item or is full. */
    int spaceFor(ItemType type);

    /**
     * Adds up to {@code count} items.
     *
     * @return how many were actually taken
     */
    int restock(ItemType type, int count);
}
