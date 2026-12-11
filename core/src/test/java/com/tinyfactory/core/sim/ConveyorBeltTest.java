package com.tinyfactory.core.sim;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.tinyfactory.core.sim.SimTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

class ConveyorBeltTest {

    private Factory factory;

    @BeforeEach
    void setUp() {
        factory = newFactory();
    }

    @Test
    void itemCrossesOneTileInOneSecond() {
        ConveyorBelt first = place(factory, "belt", 0, 0, Direction.EAST, ConveyorBelt.class);
        ConveyorBelt second = place(factory, "belt", 1, 0, Direction.EAST, ConveyorBelt.class);
        assertTrue(first.accept(item(factory, "gear"), Direction.WEST));

        factory.tick(Factory.TICKS_PER_SECOND - 1);
        assertEquals(1, first.items().size(), "not there yet");

        factory.tick();
        assertTrue(first.items().isEmpty());
        assertEquals(1, second.items().size());
    }

    @Test
    void itemsTravelDownALineIntoADock() {
        for (int x = 0; x < 4; x++) {
            place(factory, "belt", x, 0, Direction.EAST, ConveyorBelt.class);
        }
        ShippingDock dock = place(factory, "dock", 4, 0, Direction.EAST, ShippingDock.class);
        ConveyorBelt start = (ConveyorBelt) factory.buildingAt(new GridPos(0, 0)).orElseThrow();
        start.accept(item(factory, "gear"), Direction.WEST);

        int ticks = ticksUntil(factory, 200, () -> dock.totalShipped() == 1);

        assertEquals(4 * Factory.TICKS_PER_SECOND, ticks);
    }

    @Test
    void blockedBeltQueuesItemsWithoutOverlapping() {
        ConveyorBelt belt = place(factory, "belt", 0, 0, Direction.EAST, ConveyorBelt.class);
        // Nothing in front, so the belt can never empty.
        belt.accept(item(factory, "gear"), Direction.WEST);
        factory.tick(belt.ticksPerTile());
        assertTrue(belt.accept(item(factory, "gear"), Direction.WEST));
        factory.tick(belt.ticksPerTile());

        assertFalse(belt.accept(item(factory, "gear"), Direction.WEST), "belt is full");
        assertEquals(ConveyorBelt.CAPACITY, belt.items().size());
        int gap = belt.items().get(0).progressTicks() - belt.items().get(1).progressTicks();
        assertTrue(gap >= belt.ticksPerTile() / ConveyorBelt.CAPACITY, "items keep their spacing");
        assertEquals(MachineState.BLOCKED, belt.state());
    }

    @Test
    void refusesItemsThroughItsOutputEnd() {
        ConveyorBelt belt = place(factory, "belt", 0, 0, Direction.EAST, ConveyorBelt.class);

        assertFalse(belt.accept(item(factory, "gear"), Direction.EAST));
        assertTrue(belt.accept(item(factory, "gear"), Direction.NORTH), "side loading is fine");
    }

    @Test
    void handedOverItemDoesNotMoveTwiceInOneTick() {
        ConveyorBelt first = place(factory, "belt", 0, 0, Direction.EAST, ConveyorBelt.class);
        ConveyorBelt second = place(factory, "belt", 1, 0, Direction.EAST, ConveyorBelt.class);
        first.accept(item(factory, "gear"), Direction.WEST);

        factory.tick(Factory.TICKS_PER_SECOND);

        assertEquals(0, second.items().get(0).progressTicks());
    }

    @Test
    void fastBeltIsTwiceAsFast() {
        ConveyorBelt fast = place(factory, "fast_belt", 0, 0, Direction.EAST, ConveyorBelt.class);
        ShippingDock dock = place(factory, "dock", 1, 0, Direction.EAST, ShippingDock.class);
        fast.accept(item(factory, "gear"), Direction.WEST);

        int ticks = ticksUntil(factory, 100, () -> dock.totalShipped() == 1);

        assertEquals(Factory.TICKS_PER_SECOND / 2, ticks);
    }
}
