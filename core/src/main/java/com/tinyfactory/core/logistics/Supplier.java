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

    /** Products can't be bought; parts and materials come in boxes, equipment in a crate. */
    public boolean sells(ItemType type) {
        return type.category() != ItemCategory.PRODUCT;
    }

    /** Price of a full box of 10 (for parts and materials). */
    public int boxPrice(ItemType type) {
        return type.price() * Box.STANDARD_SIZE;
    }

    /** Price of a cart line: each part or piece of equipment at its unit price. */
    public int linePrice(ItemType type, int quantity) {
        return type.price() * quantity;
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

    public enum CheckoutResult {
        ORDERED,
        EMPTY_CART,
        NOT_ENOUGH_MONEY,
        NOT_FOR_SALE,
        /** Something in the cart needs a higher level. */
        LOCKED
    }

    /** Price of everything in the cart. */
    public int total(Cart cart) {
        return cart.lines().entrySet().stream()
                .mapToInt(line -> linePrice(line.getKey(), line.getValue()))
                .sum();
    }

    /**
     * Buys everything in the cart in one payment, or nothing if the money doesn't cover all of
     * it. Parts arrive in boxes of up to 10 (8 hinges = one box of 8, 23 = 10 + 10 + 3);
     * each piece of equipment comes in its own crate. On success the cart is emptied.
     */
    public CheckoutResult checkout(Cart cart, long currentTick) {
        if (cart.isEmpty()) {
            return CheckoutResult.EMPTY_CART;
        }
        if (cart.lines().keySet().stream().anyMatch(type -> !sells(type))) {
            return CheckoutResult.NOT_FOR_SALE;
        }
        if (!wallet.trySpend(total(cart))) {
            return CheckoutResult.NOT_ENOUGH_MONEY;
        }
        cart.lines().forEach((type, quantity) -> {
            int perBox = type.category() == ItemCategory.EQUIPMENT ? 1 : Box.STANDARD_SIZE;
            for (int left = quantity; left > 0; left -= perBox) {
                pending.add(new Delivery(new Box(boxIds.next(), type, Math.min(perBox, left)),
                        currentTick + DELIVERY_TICKS));
            }
        });
        cart.clear();
        return CheckoutResult.ORDERED;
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

    /** Delivers everything still on the way right now (overnight deliveries arrive by morning). */
    public void deliverAllNow() {
        List<Delivery> all = new ArrayList<>(pending);
        pending.clear();
        all.forEach(d -> listeners.forEach(l -> l.accept(d.box)));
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
