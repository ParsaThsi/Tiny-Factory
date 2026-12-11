package com.tinyfactory.core.sim;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DirectionTest {

    @Test
    void oppositeIsTheReverseDirection() {
        assertEquals(Direction.SOUTH, Direction.NORTH.opposite());
        assertEquals(Direction.WEST, Direction.EAST.opposite());
    }

    @Test
    void fourClockwiseTurnsComeBackAround() {
        for (Direction d : Direction.values()) {
            assertEquals(d, d.clockwise().clockwise().clockwise().clockwise());
            assertEquals(d, d.clockwise().counterClockwise());
        }
        assertEquals(Direction.EAST, Direction.NORTH.clockwise());
    }

    @Test
    void offsetMovesOneTile() {
        GridPos start = new GridPos(3, 3);

        assertEquals(new GridPos(3, 2), start.offset(Direction.NORTH));
        assertEquals(new GridPos(4, 3), start.offset(Direction.EAST));
        assertEquals(new GridPos(3, 4), start.offset(Direction.SOUTH));
        assertEquals(new GridPos(2, 3), start.offset(Direction.WEST));
    }
}
