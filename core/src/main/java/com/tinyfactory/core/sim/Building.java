package com.tinyfactory.core.sim;

import com.tinyfactory.core.data.MachineSpec;

/**
 * Anything placed on the grid. Every building faces a direction and outputs items to the
 * tile in front of it. Items arrive through {@link #accept(Item, Direction)}.
 */
public abstract class Building {

    protected final Factory factory;
    private final MachineSpec spec;
    private final GridPos pos;
    private final Direction facing;

    protected Building(Factory factory, MachineSpec spec, GridPos pos, Direction facing) {
        this.factory = factory;
        this.spec = spec;
        this.pos = pos;
        this.facing = facing;
    }

    /**
     * Offers an item to this building.
     *
     * @param fromSide the side of this building the item comes in through
     * @return true if the building took the item
     */
    public abstract boolean accept(Item item, Direction fromSide);

    /** Runs one simulation step. Called by {@link Factory#tick()}. */
    protected abstract void tick(long tick);

    public MachineState state() {
        return MachineState.IDLE;
    }

    /** Tries to hand an item to whatever is on the tile in front. */
    protected boolean pushForward(Item item) {
        return factory.buildingAt(pos.offset(facing))
                .map(next -> next.accept(item, facing.opposite()))
                .orElse(false);
    }

    public MachineSpec spec() {
        return spec;
    }

    public GridPos pos() {
        return pos;
    }

    public Direction facing() {
        return facing;
    }
}
