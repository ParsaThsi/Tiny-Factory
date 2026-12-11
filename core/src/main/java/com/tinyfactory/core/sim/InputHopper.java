package com.tinyfactory.core.sim;

import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.data.MachineSpec;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Holds delivered materials and feeds them onto the tile in front, one at a time.
 * At speed 1.0 it releases one item per second. Belts can't feed into a hopper.
 */
public class InputHopper extends Building implements Restockable {

    /** Five boxes' worth. */
    public static final int CAPACITY = 50;

    private final Map<ItemType, Integer> stock = new LinkedHashMap<>();
    private final int emitInterval;
    private Item pending;
    private int cooldown;

    InputHopper(Factory factory, MachineSpec spec, GridPos pos, Direction facing) {
        super(factory, spec, pos, facing);
        this.emitInterval = Math.max(1, Math.round(Factory.TICKS_PER_SECOND / spec.speed()));
    }

    /** Adds materials, ignoring the capacity limit. Used for test setups. */
    public void addStock(ItemType type, int count) {
        if (count <= 0) {
            throw new IllegalArgumentException("count must be positive: " + count);
        }
        stock.merge(type, count, Integer::sum);
    }

    @Override
    public int spaceFor(ItemType type) {
        return Math.max(0, CAPACITY - totalStock());
    }

    @Override
    public int restock(ItemType type, int count) {
        int taken = Math.min(count, spaceFor(type));
        if (taken > 0) {
            stock.merge(type, taken, Integer::sum);
        }
        return taken;
    }

    public int stockOf(ItemType type) {
        return stock.getOrDefault(type, 0);
    }

    public int totalStock() {
        return stock.values().stream().mapToInt(Integer::intValue).sum() + (pending == null ? 0 : 1);
    }

    @Override
    public boolean accept(Item item, Direction fromSide) {
        return false;
    }

    @Override
    protected void tick(long tick) {
        if (cooldown > 0) {
            cooldown--;
        }
        if (pending == null && cooldown == 0) {
            pending = takeNext();
        }
        if (pending != null && pushForward(pending)) {
            pending = null;
            cooldown = emitInterval;
        }
    }

    private Item takeNext() {
        for (Map.Entry<ItemType, Integer> entry : stock.entrySet()) {
            if (entry.getValue() > 0) {
                entry.setValue(entry.getValue() - 1);
                return factory.createItem(entry.getKey());
            }
        }
        return null;
    }

    @Override
    public MachineState state() {
        if (pending != null && cooldown == 0) {
            return MachineState.BLOCKED;
        }
        return totalStock() > 0 ? MachineState.WORKING : MachineState.IDLE;
    }
}
