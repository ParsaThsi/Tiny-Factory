package com.tinyfactory.core.logistics;

import com.tinyfactory.core.data.ItemCategory;
import com.tinyfactory.core.data.ItemType;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The order computer's shopping cart: how many of each item to buy (single parts, not boxes).
 * Nothing is paid until {@link Supplier#checkout}.
 */
public final class Cart {

    /** Most of one part per order: three full boxes. */
    public static final int MAX_PARTS_PER_ITEM = 30;
    /** Most of one piece of equipment (e.g. lockers) per order. */
    public static final int MAX_EQUIPMENT_PER_ITEM = 3;

    private final Map<ItemType, Integer> lines = new LinkedHashMap<>();

    public static int maxFor(ItemType type) {
        return type.category() == ItemCategory.EQUIPMENT ? MAX_EQUIPMENT_PER_ITEM : MAX_PARTS_PER_ITEM;
    }

    /** Adds one. Returns false if this item is already at the maximum. */
    public boolean add(ItemType type) {
        return add(type, 1) > 0;
    }

    /**
     * Adds up to {@code amount}, stopping at the maximum.
     *
     * @return how many were added
     */
    public int add(ItemType type, int amount) {
        int current = quantity(type);
        int added = Math.max(0, Math.min(amount, maxFor(type) - current));
        if (added > 0) {
            lines.put(type, current + added);
        }
        return added;
    }

    /** Removes one. Returns false if there were none. */
    public boolean remove(ItemType type) {
        return remove(type, 1) > 0;
    }

    /**
     * Removes up to {@code amount}; the line disappears at zero.
     *
     * @return how many were removed
     */
    public int remove(ItemType type, int amount) {
        int current = quantity(type);
        int removed = Math.max(0, Math.min(amount, current));
        if (current - removed == 0) {
            lines.remove(type);
        } else {
            lines.put(type, current - removed);
        }
        return removed;
    }

    public int quantity(ItemType type) {
        return lines.getOrDefault(type, 0);
    }

    /** Item to quantity, in the order items were first added. */
    public Map<ItemType, Integer> lines() {
        return Collections.unmodifiableMap(lines);
    }

    /** How many boxes this order arrives in: parts in boxes of up to 10, equipment one crate each. */
    public int totalBoxes() {
        int boxes = 0;
        for (Map.Entry<ItemType, Integer> line : lines.entrySet()) {
            boxes += line.getKey().category() == ItemCategory.EQUIPMENT
                    ? line.getValue()
                    : (line.getValue() + Box.STANDARD_SIZE - 1) / Box.STANDARD_SIZE;
        }
        return boxes;
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public void clear() {
        lines.clear();
    }
}
