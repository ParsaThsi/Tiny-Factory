package com.tinyfactory.core.progress;

import com.tinyfactory.core.data.ItemType;

/** "Deliver 8 Phone Stands by 18:00 for $180 + 24 XP." */
public final class Contract {

    public enum State { OFFERED, ACCEPTED, COMPLETED, FAILED }

    private final long id;
    private final ItemType product;
    private final int quantity;
    private final int reward;
    private final int xp;
    private int delivered;
    private State state = State.OFFERED;

    public Contract(long id, ItemType product, int quantity, int reward, int xp) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        this.id = id;
        this.product = product;
        this.quantity = quantity;
        this.reward = reward;
        this.xp = xp;
    }

    void accept() {
        if (state == State.OFFERED) {
            state = State.ACCEPTED;
        }
    }

    /** Counts delivered products; returns how many this contract used. */
    int deliver(int count) {
        if (state != State.ACCEPTED) {
            return 0;
        }
        int used = Math.min(count, remaining());
        delivered += used;
        if (delivered == quantity) {
            state = State.COMPLETED;
        }
        return used;
    }

    void fail() {
        if (state == State.ACCEPTED) {
            state = State.FAILED;
        }
    }

    public long id() {
        return id;
    }

    public ItemType product() {
        return product;
    }

    public int quantity() {
        return quantity;
    }

    public int delivered() {
        return delivered;
    }

    public int remaining() {
        return quantity - delivered;
    }

    public int reward() {
        return reward;
    }

    public int xp() {
        return xp;
    }

    public State state() {
        return state;
    }

    /** e.g. "8 Phone Stands". */
    public String describe() {
        return quantity + " " + product.name() + (quantity == 1 ? "" : "s");
    }
}
