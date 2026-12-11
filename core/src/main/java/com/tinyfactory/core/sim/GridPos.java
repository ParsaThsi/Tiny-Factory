package com.tinyfactory.core.sim;

/** A tile on the factory grid. */
public record GridPos(int x, int z) {

    public GridPos offset(Direction direction) {
        return new GridPos(x + direction.dx(), z + direction.dz());
    }
}
