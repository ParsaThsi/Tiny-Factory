package com.tinyfactory.core.sim;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.tinyfactory.core.sim.SimTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

class FactoryTest {

    private Factory factory;

    @BeforeEach
    void setUp() {
        factory = newFactory();
    }

    @Test
    void cannotPlaceOnATakenTile() {
        place(factory, "printer", 2, 2, Direction.EAST, ProcessingMachine.class);

        assertTrue(factory.place("belt", new GridPos(2, 2), Direction.EAST).isEmpty());
        assertTrue(factory.place("belt", new GridPos(-1, 0), Direction.EAST).isEmpty(), "outside the floor");
    }

    @Test
    void machinesBlockWalkingButBeltsDoNot() {
        place(factory, "printer", 2, 2, Direction.EAST, ProcessingMachine.class);
        place(factory, "belt", 3, 2, Direction.EAST, ConveyorBelt.class);

        assertFalse(factory.grid().isWalkable(2, 2));
        assertTrue(factory.grid().isWalkable(3, 2));
    }

    @Test
    void removingABuildingFreesItsTile() {
        place(factory, "printer", 2, 2, Direction.EAST, ProcessingMachine.class);

        assertTrue(factory.remove(new GridPos(2, 2)));
        assertTrue(factory.grid().isFree(2, 2));
        assertTrue(factory.buildingAt(new GridPos(2, 2)).isEmpty());
        assertFalse(factory.remove(new GridPos(2, 2)));
    }

    @Test
    void hopperReleasesOneItemPerSecondUntilEmpty() {
        InputHopper hopper = place(factory, "hopper", 0, 0, Direction.EAST, InputHopper.class);
        ShippingDock dock = place(factory, "dock", 1, 0, Direction.EAST, ShippingDock.class);
        hopper.addStock(DATA.item("steel_sheet"), 3);

        factory.tick(10 * Factory.TICKS_PER_SECOND);

        assertEquals(3, dock.shippedCount("steel_sheet"));
        assertEquals(0, hopper.totalStock());
        assertEquals(MachineState.IDLE, hopper.state());
    }

    @Test
    void fullPhoneStandLineShipsProducts() {
        // hopper -> belt -> belt -> printer -> belt -> belt -> dock
        InputHopper hopper = place(factory, "hopper", 0, 0, Direction.EAST, InputHopper.class);
        place(factory, "belt", 1, 0, Direction.EAST, ConveyorBelt.class);
        place(factory, "belt", 2, 0, Direction.EAST, ConveyorBelt.class);
        ProcessingMachine printer = place(factory, "printer", 3, 0, Direction.EAST, ProcessingMachine.class);
        printer.setRecipe(DATA.recipe("print_phone_stand"));
        place(factory, "belt", 4, 0, Direction.EAST, ConveyorBelt.class);
        place(factory, "belt", 5, 0, Direction.EAST, ConveyorBelt.class);
        ShippingDock dock = place(factory, "dock", 6, 0, Direction.EAST, ShippingDock.class);
        hopper.addStock(DATA.item("plastic_filament"), 10);

        factory.tick(60 * Factory.TICKS_PER_SECOND);

        assertEquals(10, dock.shippedCount("phone_stand"));
        assertEquals(0, dock.shippedCount("plastic_filament"));
    }

    @Test
    void twoInputAssemblyLineMakesMotors() {
        // gears come in from the west, copper wire from the north
        InputHopper gears = place(factory, "hopper", 0, 1, Direction.EAST, InputHopper.class);
        place(factory, "belt", 1, 1, Direction.EAST, ConveyorBelt.class);
        ProcessingMachine assembler = place(factory, "assembler", 2, 1, Direction.EAST, ProcessingMachine.class);
        assembler.setRecipe(DATA.recipe("assemble_motor"));
        InputHopper copper = place(factory, "hopper", 2, 0, Direction.SOUTH, InputHopper.class);
        ShippingDock dock = place(factory, "dock", 3, 1, Direction.EAST, ShippingDock.class);
        gears.addStock(DATA.item("gear"), 3);
        copper.addStock(DATA.item("copper_wire"), 3);

        factory.tick(30 * Factory.TICKS_PER_SECOND);

        assertEquals(3, dock.shippedCount("motor"));
    }

    @Test
    void listenersHearAboutPlacementAndShipping() {
        List<String> events = new ArrayList<>();
        factory.addListener(new FactoryListener() {
            @Override
            public void buildingPlaced(Building building) {
                events.add("placed " + building.spec().id());
            }

            @Override
            public void itemShipped(Item item, ShippingDock dock) {
                events.add("shipped " + item.type().id());
            }
        });

        ShippingDock dock = place(factory, "dock", 0, 0, Direction.EAST, ShippingDock.class);
        dock.accept(item(factory, "gear"), Direction.WEST);

        assertEquals(List.of("placed dock", "shipped gear"), events);
    }

    @Test
    void sameSetupGivesTheSameResultEveryRun() {
        assertEquals(runLineAndCount(), runLineAndCount());
    }

    private int runLineAndCount() {
        Factory f = newFactory();
        InputHopper hopper = place(f, "hopper", 0, 0, Direction.EAST, InputHopper.class);
        place(f, "printer", 1, 0, Direction.EAST, ProcessingMachine.class);
        ShippingDock dock = place(f, "dock", 2, 0, Direction.EAST, ShippingDock.class);
        hopper.addStock(DATA.item("plastic_filament"), 50);
        f.tick(37 * Factory.TICKS_PER_SECOND);
        return dock.totalShipped();
    }
}
