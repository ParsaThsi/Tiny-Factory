package com.tinyfactory.game;

import com.jme3.math.Vector3f;
import com.tinyfactory.core.FactoryGrid;

/**
 * Converts between grid coordinates (core module, origin at a corner of the floor)
 * and jME world coordinates (origin at the centre of the floor, Y is up).
 * The axes line up, so only an offset is needed.
 */
public final class WorldCoords {

    private final float offsetX;
    private final float offsetZ;

    public WorldCoords(FactoryGrid grid) {
        this.offsetX = grid.width() / 2f;
        this.offsetZ = grid.depth() / 2f;
    }

    public Vector3f gridToWorld(float gridX, float gridZ, float y) {
        return new Vector3f(gridX - offsetX, y, gridZ - offsetZ);
    }

    public Vector3f tileCenter(int tileX, int tileZ, float y) {
        return gridToWorld(tileX + 0.5f, tileZ + 0.5f, y);
    }
}
