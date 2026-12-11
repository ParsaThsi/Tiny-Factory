package com.tinyfactory.core.logistics;

import com.tinyfactory.core.data.ItemCategory;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.sim.Factory;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/**
 * The parts supplier behind the order computer. Orders are paid immediately and arrive
 * as boxes after {@link #DELIVERY_TICKS}.
 */
public class Supplier {

    public static final int DELIVERY_TICKS = 15 * Factory.TICKS_PER_SECOND;

    public enum OrderResult {
        ORDERED,
        NOT_ENOUGH_MONEY,
        NOT_FOR_SALE
    }

    private final Wallet wallet;
    private final List<Delivery> pending = new ArrayList<>();
    private final List<Consumer<Box>> listeners = new ArrayList<>();
    private final IdSource boxIds;

    public Supplier(Wallet wallet) {
        this(wallet, new IdSource());
    }

    public Supplier(Wallet wallet, IdSource boxIds) {
        this.wallet = wallet;
        this.boxIds = boxIds;
    }

    /** Products can't be bought; everything else comes in standard boxes. */
    public boolean sells(ItemType type) {
        return type.category() != ItemCategory.PRODUCT;
    }

    public int boxPrice(ItemType type) {
        return type.price() * Box.STANDARD_SIZE;
    }

    public OrderResult order(ItemType type, long currentTick) {
        if (!sells(type)) {
            return OrderResult.NOT_FOR_SALE;
        }
        if (!wallet.trySpend(boxPrice(type))) {
            return OrderResult.NOT_ENOUGH_MONEY;
        }
        pending.add(new Delivery(new Box(boxIds.next(), type, Box.STANDARD_SIZE), currentTick + DELIVERY_TICKS));
        return OrderResult.ORDERED;
    }

    /** Delivers every box whose time has come, in the order they were ordered. */
    public void tick(long currentTick) {
        Iterator<Delivery> it = pending.iterator();
        while (it.hasNext()) {
            Delivery delivery = it.next();
            if (delivery.arrivesAt <= currentTick) {
                it.remove();
                listeners.forEach(l -> l.accept(delivery.box));
            }
        }
    }

    public int pendingCount() {
        return pending.size();
    }

    /** Ticks until the next box arrives, or -1 if nothing is on the way. */
    public long ticksUntilNextDelivery(long currentTick) {
        return pending.stream().mapToLong(d -> Math.max(0, d.arrivesAt - currentTick)).min().orElse(-1);
    }

    public void onDelivery(Consumer<Box> listener) {
        listeners.add(listener);
    }

    private record Delivery(Box box, long arrivesAt) {
    }
}
