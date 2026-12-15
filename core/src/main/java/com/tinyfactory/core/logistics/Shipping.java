package com.tinyfactory.core.logistics;

import com.tinyfactory.core.data.ItemCategory;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.progress.Balance;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The shipping area: finished products go out here and get paid for.
 * Every product sells at its base price, or +50% if it's today's special. Contract rewards
 * are paid on top of this, by the session.
 */
public class Shipping {

    /** One payout: what was shipped, how many, and the money earned. */
    public record Shipment(ItemType type, int count, int payment) {
    }

    private final Wallet wallet;
    private final Map<String, Integer> shipped = new HashMap<>();
    private final List<Consumer<Shipment>> listeners = new ArrayList<>();
    private ItemType special;
    private int totalShipped;
    private int totalEarned;

    public Shipping(Wallet wallet) {
        this.wallet = wallet;
    }

    /** Only finished products can be shipped, not parts or materials. */
    public boolean accepts(ItemType type) {
        return type.category() == ItemCategory.PRODUCT;
    }

    /** Sets today's special, which sells for more (null for none). */
    public void setSpecial(ItemType special) {
        this.special = special;
    }

    public ItemType special() {
        return special;
    }

    public boolean isSpecial(ItemType type) {
        return type.equals(special);
    }

    public int priceFor(ItemType type, int count) {
        double price = type.price() * count;
        if (isSpecial(type)) {
            price *= 1 + Balance.SPECIAL_BONUS;
        }
        return (int) Math.round(price);
    }

    /**
     * Ships items and pays for them.
     *
     * @throws IllegalArgumentException if the item isn't a product or count isn't positive
     */
    public Shipment ship(ItemType type, int count) {
        if (!accepts(type)) {
            throw new IllegalArgumentException(type.name() + " isn't a finished product");
        }
        if (count <= 0) {
            throw new IllegalArgumentException("count must be positive: " + count);
        }
        Shipment shipment = new Shipment(type, count, priceFor(type, count));
        wallet.earn(shipment.payment());
        shipped.merge(type.id(), count, Integer::sum);
        totalShipped += count;
        totalEarned += shipment.payment();
        listeners.forEach(l -> l.accept(shipment));
        return shipment;
    }

    /**
     * Ships everything in a box of products; the box ends up empty.
     *
     * @return the payout, or null if the box is empty or doesn't hold products
     */
    public Shipment ship(Box box) {
        if (box.isEmpty() || !accepts(box.type())) {
            return null;
        }
        return ship(box.type(), box.takeAll());
    }

    public int shippedCount(String itemId) {
        return shipped.getOrDefault(itemId, 0);
    }

    public int totalShipped() {
        return totalShipped;
    }

    public int totalEarned() {
        return totalEarned;
    }

    public void onShipment(Consumer<Shipment> listener) {
        listeners.add(listener);
    }
}
