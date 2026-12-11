package com.tinyfactory.core.data;

/**
 * A kind of item, loaded from data/items.json.
 *
 * @param price buy price for materials, base sell price for products
 * @param color placeholder colour as "#RRGGBB" until items have models
 */
public record ItemType(String id, String name, ItemCategory category, int price, String color) {
}
