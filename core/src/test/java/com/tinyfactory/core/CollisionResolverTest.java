package com.tinyfactory.core;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CollisionResolverTest {

    private static final float RADIUS = 0.3f;
    private static final float DELTA = 1e-5f;

    private FactoryGrid grid;

    @BeforeEach
    void setUp() {
        grid = new FactoryGrid(10, 8);
    }

    @Test
    void movesFreelyOnOpenFloor() {
        Vec2 result = CollisionResolver.move(grid, new Vec2(5f, 4f), 1f, -0.5f, RADIUS);

        assertEquals(6f, result.x(), DELTA);
        assertEquals(3.5f, result.z(), DELTA);
    }

    @Test
    void stopsAtTheOuterWall() {
        Vec2 result = CollisionResolver.move(grid, new Vec2(0.5f, 4f), -1f, 0f, RADIUS);

        assertEquals(0.5f, result.x(), DELTA);
    }

    @Test
    void slidesAlongAWallWhenMovingDiagonally() {
        Vec2 result = CollisionResolver.move(grid, new Vec2(0.5f, 4f), -1f, 1f, RADIUS);

        assertEquals(0.5f, result.x(), DELTA, "blocked by the wall");
        assertEquals(5f, result.z(), DELTA, "still slides along it");
    }

    @Test
    void cannotWalkIntoAMachine() {
        grid.place(5, 4);

        Vec2 result = CollisionResolver.move(grid, new Vec2(4.5f, 4.5f), 0.5f, 0f, RADIUS);

        assertEquals(4.5f, result.x(), DELTA);
    }

    @Test
    void canStandRightUpAgainstATileEdge() {
        grid.place(5, 4);

        // Player's right edge is exactly on the boundary between tile 4 and the machine tile 5.
        assertTrue(CollisionResolver.canStand(grid, 5f - RADIUS, 4.5f, RADIUS));
        assertFalse(CollisionResolver.canStand(grid, 5f - RADIUS + 0.01f, 4.5f, RADIUS));
    }

    @Test
    void rejectsRadiusLargerThanHalfATile() {
        assertThrows(IllegalArgumentException.class,
                () -> CollisionResolver.canStand(grid, 5f, 4f, 0.6f));
    }
}
