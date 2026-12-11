package com.tinyfactory.core.logistics;

import com.tinyfactory.core.data.ItemType;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The order computer's shopping cart: how many boxes of each item to buy. Nothing is paid
 * until {@link Supplier#checkout}.
 */
public final class Cart {

    /** Most boxes of one item per order, so the loading door doesn't overflow. */
    public static final int MAX_BOXES_PER_ITEM = 10;

    private final Map<ItemType, Integer> lines = new LinkedHashMap<>();

    /** Adds one box. Returns false if this item is already at the maximum. */
    public boolean add(ItemType type) {
        int current = quantity(type);
        if (current >= MAX_BOXES_PER_ITEM) {
            return false;
        }
        lines.put(type, current + 1);
        return true;
    }

    /** Removes one box. Returns false if there were none. */
    public boolean remove(ItemType type) {
        int current = quantity(type);
        if (current == 0) {
            return false;
        }
        if (current == 1) {
            lines.remove(type);
        } else {
            lines.put(type, current - 1);
        }
        return true;
    }

    public int quantity(ItemType type) {
        return lines.getOrDefault(type, 0);
    }

    /** Item to number of boxes, in the order items were first added. */
    public Map<ItemType, Integer> lines() {
        return Collections.unmodifiableMap(lines);
    }

    public int totalBoxes() {
        return lines.values().stream().mapToInt(Integer::intValue).sum();
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public void clear() {
        lines.clear();
    }
}
