package com.tinyfactory.core.sim;

/**
 * Which way a machine faces on the grid. North is towards z = 0 (the back wall),
 * so turning clockwise seen from above goes North, East, South, West.
 */
public enum Direction {
    NORTH(0, -1),
    EAST(1, 0),
    SOUTH(0, 1),
    WEST(-1, 0);

    private final int dx;
    private final int dz;

    Direction(int dx, int dz) {
        this.dx = dx;
        this.dz = dz;
    }

    public int dx() {
        return dx;
    }

    public int dz() {
        return dz;
    }

    public Direction opposite() {
        return values()[(ordinal() + 2) % 4];
    }

    public Direction clockwise() {
        return values()[(ordinal() + 1) % 4];
    }

    public Direction counterClockwise() {
        return values()[(ordinal() + 3) % 4];
    }
}
