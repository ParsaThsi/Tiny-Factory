package com.tinyfactory.core.logistics;

import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.sim.Restockable;

/** A cardboard box holding some number of one kind of item. The player carries these around. */
public final class Box {

    /** Items in a box ordered from the supplier. */
    public static final int STANDARD_SIZE = 10;

    private final long id;
    private final ItemType type;
    private int count;

    public Box(long id, ItemType type, int count) {
        if (count < 0) {
            throw new IllegalArgumentException("count can't be negative: " + count);
        }
        this.id = id;
        this.type = type;
        this.count = count;
    }

    /**
     * Moves as many items as the target has room for.
     *
     * @return how many items left the box
     */
    public int unloadInto(Restockable target) {
        if (count == 0) {
            return 0;
        }
        int moved = target.restock(type, count);
        count -= moved;
        return moved;
    }

    /**
     * Puts more items in, up to {@link #STANDARD_SIZE}.
     *
     * @return how many fitted
     */
    public int add(int amount) {
        int added = Math.max(0, Math.min(amount, STANDARD_SIZE - count));
        count += added;
        return added;
    }

    public int space() {
        return Math.max(0, STANDARD_SIZE - count);
    }

    /** Empties the box and returns how many items were in it. */
    public int takeAll() {
        int taken = count;
        count = 0;
        return taken;
    }

    /** How many items the target would take from this box right now. */
    public int unloadableInto(Restockable target) {
        return Math.min(count, target.spaceFor(type));
    }

    public long id() {
        return id;
    }

    public ItemType type() {
        return type;
    }

    public int count() {
        return count;
    }

    public boolean isEmpty() {
        return count == 0;
    }

    /** Text for prompts, e.g. "Hinge box (10)" or "empty box". */
    public String describe() {
        if (type.category() == com.tinyfactory.core.data.ItemCategory.EQUIPMENT) {
            return "packed " + type.name();
        }
        return isEmpty() ? "empty box" : type.name() + " box (" + count + ")";
    }
}
