package com.tinyfactory.core.data;

/**
 * A kind of item, loaded from data/items.json.
 *
 * @param price buy price for materials, base sell price for products
 * @param color placeholder colour as "#RRGGBB" until items have models
 * @param xp    XP per product delivered for a contract (0 for parts and materials)
 */
public record ItemType(String id, String name, ItemCategory category, int price, String color, int xp) {

    /** For items that give no XP. */
    public ItemType(String id, String name, ItemCategory category, int price, String color) {
        this(id, name, category, price, color, 0);
    }
}
