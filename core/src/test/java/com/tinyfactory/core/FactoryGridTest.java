package com.tinyfactory.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FactoryGridTest {

    @Test
    void placingOnFreeTileSucceedsOnce() {
        FactoryGrid grid = new FactoryGrid(10, 8);

        assertTrue(grid.place(2, 3));
        assertFalse(grid.isFree(2, 3));
        assertFalse(grid.place(2, 3), "tile is already taken");
    }

    @Test
    void cannotPlaceOutsideTheGrid() {
        FactoryGrid grid = new FactoryGrid(10, 8);

        assertFalse(grid.place(-1, 0));
        assertFalse(grid.place(10, 0));
        assertFalse(grid.place(0, 8));
    }

    @Test
    void removeFreesTheTile() {
        FactoryGrid grid = new FactoryGrid(10, 8);
        grid.place(4, 4);

        assertTrue(grid.remove(4, 4));
        assertTrue(grid.isFree(4, 4));
        assertFalse(grid.remove(4, 4), "nothing left to remove");
    }

    @Test
    void lowObjectsOccupyTheTileButCanBeWalkedOver() {
        FactoryGrid grid = new FactoryGrid(10, 8);
        grid.place(1, 1, false);

        assertFalse(grid.isFree(1, 1), "can't build on it");
        assertTrue(grid.isWalkable(1, 1), "can walk over it");
    }

    @Test
    void rejectsInvalidSize() {
        assertThrows(IllegalArgumentException.class, () -> new FactoryGrid(0, 5));
    }
}
