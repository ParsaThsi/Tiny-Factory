package com.tinyfactory.core;

/**
 * The factory floor as a grid of 1 m tiles.
 * Tracks which tiles hold something (for placement) and which of those block walking
 * (machines do, belts don't). Coordinates: x runs 0..width-1, z runs 0..depth-1.
 */
public class FactoryGrid {

    private final int width;
    private final int depth;
    private final boolean[][] occupied;
    private final boolean[][] solid;

    public FactoryGrid(int width, int depth) {
        if (width <= 0 || depth <= 0) {
            throw new IllegalArgumentException("Grid size must be positive: " + width + "x" + depth);
        }
        this.width = width;
        this.depth = depth;
        this.occupied = new boolean[width][depth];
        this.solid = new boolean[width][depth];
    }

    public int width() {
        return width;
    }

    public int depth() {
        return depth;
    }

    public boolean isInside(int x, int z) {
        return x >= 0 && x < width && z >= 0 && z < depth;
    }

    /** True if nothing is placed on the tile. */
    public boolean isFree(int x, int z) {
        return isInside(x, z) && !occupied[x][z];
    }

    /** True if the player can stand on the tile (empty, or holding something low like a belt). */
    public boolean isWalkable(int x, int z) {
        return isInside(x, z) && !solid[x][z];
    }

    /** Occupies a tile with something solid. */
    public boolean place(int x, int z) {
        return place(x, z, true);
    }

    /** Occupies a tile. Returns false (and changes nothing) if the tile is outside or taken. */
    public boolean place(int x, int z, boolean blocksMovement) {
        if (!isFree(x, z)) {
            return false;
        }
        occupied[x][z] = true;
        solid[x][z] = blocksMovement;
        return true;
    }

    /** Frees a tile. Returns false if nothing was there. */
    public boolean remove(int x, int z) {
        if (!isInside(x, z) || !occupied[x][z]) {
            return false;
        }
        occupied[x][z] = false;
        solid[x][z] = false;
        return true;
    }
}
