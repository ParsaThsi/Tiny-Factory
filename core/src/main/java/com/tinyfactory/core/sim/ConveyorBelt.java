package com.tinyfactory.core.sim;

import com.tinyfactory.core.data.MachineSpec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Carries up to {@link #CAPACITY} items from its back edge to its front edge, then hands
 * them to the building in front. Items keep a minimum gap and queue up when the way is blocked.
 *
 * <p>Progress is counted in whole ticks rather than floats, so the simulation is exact and
 * repeatable: at speed 1.0 an item crosses one tile in exactly 20 ticks (1 second).
 */
public class ConveyorBelt extends Building {

    public static final int CAPACITY = 2;

    private final int ticksPerTile;
    private final int minGap;
    /** Index 0 is the item closest to the front edge. */
    private final List<BeltItem> items = new ArrayList<>();
    private boolean blocked;

    ConveyorBelt(Factory factory, MachineSpec spec, GridPos pos, Direction facing) {
        super(factory, spec, pos, facing);
        this.ticksPerTile = Math.max(2, Math.round(Factory.TICKS_PER_SECOND / spec.speed()));
        this.minGap = ticksPerTile / CAPACITY;
    }

    @Override
    public boolean accept(Item item, Direction fromSide) {
        if (fromSide == facing()) {
            return false; // items can't enter through the output end
        }
        if (items.size() >= CAPACITY) {
            return false;
        }
        if (!items.isEmpty() && items.get(items.size() - 1).progressTicks < minGap) {
            return false; // the last item hasn't moved far enough to make room
        }
        items.add(new BeltItem(item, factory.currentTick()));
        return true;
    }

    @Override
    protected void tick(long tick) {
        int limit = ticksPerTile;
        for (BeltItem beltItem : items) {
            // An item handed over during this same tick waits until the next one,
            // so it never moves twice in one tick.
            if (beltItem.enteredTick != tick) {
                beltItem.progressTicks = Math.max(beltItem.progressTicks,
                        Math.min(beltItem.progressTicks + 1, limit));
            }
            limit = beltItem.progressTicks - minGap;
        }

        blocked = false;
        if (!items.isEmpty() && items.get(0).progressTicks >= ticksPerTile) {
            if (pushForward(items.get(0).item)) {
                items.remove(0);
            } else {
                blocked = true;
            }
        }
    }

    @Override
    public MachineState state() {
        if (blocked) {
            return MachineState.BLOCKED;
        }
        return items.isEmpty() ? MachineState.IDLE : MachineState.WORKING;
    }

    /** Items on the belt, front first. Read-only. */
    public List<BeltItem> items() {
        return Collections.unmodifiableList(items);
    }

    public int ticksPerTile() {
        return ticksPerTile;
    }

    /** An item riding the belt and how far along it is. */
    public static final class BeltItem {
        private final Item item;
        private final long enteredTick;
        private int progressTicks;

        private BeltItem(Item item, long enteredTick) {
            this.item = item;
            this.enteredTick = enteredTick;
        }

        public Item item() {
            return item;
        }

        /** 0 at the back edge of the tile, {@link ConveyorBelt#ticksPerTile()} at the front edge. */
        public int progressTicks() {
            return progressTicks;
        }
    }
}
