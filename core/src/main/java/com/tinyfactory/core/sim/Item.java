package com.tinyfactory.core.sim;

import com.tinyfactory.core.data.ItemType;

/**
 * One physical item moving through the factory. The id stays the same as it travels
 * between belts, so the renderer can animate it smoothly.
 */
public final class Item {

    private final long id;
    private final ItemType type;

    Item(long id, ItemType type) {
        this.id = id;
        this.type = type;
    }

    public long id() {
        return id;
    }

    public ItemType type() {
        return type;
    }

    @Override
    public String toString() {
        return type.id() + "#" + id;
    }
}
