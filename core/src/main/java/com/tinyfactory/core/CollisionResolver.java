package com.tinyfactory.core;

/**
 * Moves a round-ish player (treated as a square of half-size {@code radius}) across the grid
 * without entering occupied tiles or leaving the floor.
 *
 * <p>X and Z are resolved separately, so walking diagonally into a wall slides along it
 * instead of stopping dead.
 */
public final class CollisionResolver {

    /** Keeps the far edge of the player box from counting as the next tile when exactly on a boundary. */
    private static final float EPSILON = 1e-4f;

    private CollisionResolver() {
    }

    public static Vec2 move(FactoryGrid grid, Vec2 from, float dx, float dz, float radius) {
        float x = from.x();
        float z = from.z();
        if (canStand(grid, x + dx, z, radius)) {
            x += dx;
        }
        if (canStand(grid, x, z + dz, radius)) {
            z += dz;
        }
        return new Vec2(x, z);
    }

    /**
     * True if a player box centred at (x, z) touches only walkable tiles.
     * Checking the four corners is enough because the box is smaller than one tile.
     */
    public static boolean canStand(FactoryGrid grid, float x, float z, float radius) {
        if (radius <= 0f || radius >= 0.5f) {
            throw new IllegalArgumentException("radius must be in (0, 0.5): " + radius);
        }
        float minX = x - radius;
        float maxX = x + radius - EPSILON;
        float minZ = z - radius;
        float maxZ = z + radius - EPSILON;
        return isFreeAt(grid, minX, minZ)
                && isFreeAt(grid, maxX, minZ)
                && isFreeAt(grid, minX, maxZ)
                && isFreeAt(grid, maxX, maxZ);
    }

    private static boolean isFreeAt(FactoryGrid grid, float x, float z) {
        return grid.isWalkable((int) Math.floor(x), (int) Math.floor(z));
    }
}
