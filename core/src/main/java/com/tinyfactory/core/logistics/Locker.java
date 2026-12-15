package com.tinyfactory.core.logistics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A closed metal storage locker that holds boxes out of sight. Later (M6) the inspector can't
 * see anything inside, which makes it the place to hide magical items.
 */
public final class Locker {

    public static final int CAPACITY = 8;
    /** Item id of the packed locker sold on the computer. */
    public static final String ITEM_ID = "storage_locker";

    private final List<Box> boxes = new ArrayList<>();

    /** @return false if the locker is full or the box is empty (empty boxes go in the bin) */
    public boolean store(Box box) {
        if (isFull() || box.isEmpty()) {
            return false;
        }
        boxes.add(box);
        return true;
    }

    /** Takes out the box at this position in {@link #boxes()}. */
    public Box take(int index) {
        return boxes.remove(index);
    }

    public List<Box> boxes() {
        return Collections.unmodifiableList(boxes);
    }

    public boolean isFull() {
        return boxes.size() >= CAPACITY;
    }

    public int size() {
        return boxes.size();
    }
}
