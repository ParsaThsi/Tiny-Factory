package com.tinyfactory.core.sim;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.tinyfactory.core.sim.SimTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

class ProcessingMachineTest {

    private Factory factory;

    @BeforeEach
    void setUp() {
        factory = newFactory();
    }

    @Test
    void printerTurnsFilamentIntoACasingInFourSeconds() {
        ProcessingMachine printer = place(factory, "printer", 0, 0, Direction.EAST, ProcessingMachine.class);
        ShippingDock dock = place(factory, "dock", 1, 0, Direction.EAST, ShippingDock.class);
        assertEquals("print_casing", printer.recipe().id(), "first recipe is the default");
        assertTrue(printer.accept(item(factory, "plastic_filament"), Direction.WEST));

        int ticks = ticksUntil(factory, 200, () -> dock.shippedCount("plastic_casing") == 1);

        int fourSeconds = 4 * Factory.TICKS_PER_SECOND;
        assertTrue(ticks >= fourSeconds && ticks <= fourSeconds + 2, "took " + ticks + " ticks");
    }

    @Test
    void rejectsItemsTheRecipeDoesNotUse() {
        ProcessingMachine printer = place(factory, "printer", 0, 0, Direction.EAST, ProcessingMachine.class);

        assertFalse(printer.accept(item(factory, "steel_sheet"), Direction.WEST));
    }

    @Test
    void rejectsItemsThroughItsOutputSide() {
        ProcessingMachine printer = place(factory, "printer", 0, 0, Direction.EAST, ProcessingMachine.class);

        assertFalse(printer.accept(item(factory, "plastic_filament"), Direction.EAST));
    }

    @Test
    void inputBufferHasALimit() {
        ProcessingMachine printer = place(factory, "printer", 0, 0, Direction.EAST, ProcessingMachine.class);
        for (int i = 0; i < ProcessingMachine.INPUT_CAPACITY; i++) {
            assertTrue(printer.accept(item(factory, "plastic_filament"), Direction.WEST));
        }

        assertFalse(printer.accept(item(factory, "plastic_filament"), Direction.WEST));
    }

    @Test
    void assemblerWaitsUntilItHasEveryInput() {
        ProcessingMachine assembler = place(factory, "assembler", 0, 0, Direction.EAST, ProcessingMachine.class);
        assembler.setRecipe(DATA.recipe("assemble_motor"));
        ShippingDock dock = place(factory, "dock", 1, 0, Direction.EAST, ShippingDock.class);

        assembler.accept(item(factory, "gear"), Direction.WEST);
        factory.tick(10 * Factory.TICKS_PER_SECOND);
        assertEquals(0, dock.totalShipped(), "no copper wire yet");
        assertEquals(MachineState.IDLE, assembler.state());

        assembler.accept(item(factory, "copper_wire"), Direction.NORTH);
        ticksUntil(factory, 200, () -> dock.shippedCount("motor") == 1);
    }

    @Test
    void stopsAndReportsBlockedWhenOutputIsFull() {
        ProcessingMachine press = place(factory, "press", 0, 0, Direction.EAST, ProcessingMachine.class);
        // Nothing in front of the press, so outputs pile up.
        for (int round = 0; round <= ProcessingMachine.OUTPUT_CAPACITY; round++) {
            press.accept(item(factory, "steel_sheet"), Direction.WEST);
            factory.tick(4 * Factory.TICKS_PER_SECOND);
        }

        assertEquals(ProcessingMachine.OUTPUT_CAPACITY, press.outputCount());
        assertEquals(MachineState.BLOCKED, press.state());
    }

    @Test
    void recipeCanOnlyBeSetToOneForThisMachine() {
        ProcessingMachine printer = place(factory, "printer", 0, 0, Direction.EAST, ProcessingMachine.class);

        assertThrows(IllegalArgumentException.class, () -> printer.setRecipe(DATA.recipe("press_frame")));
        printer.setRecipe(DATA.recipe("print_gear"));
        assertEquals("gear", printer.recipe().output());
    }

    @Test
    void fasterMachineFinishesSooner() {
        ProcessingMachine pro = place(factory, "printer_pro", 0, 0, Direction.EAST, ProcessingMachine.class);
        ShippingDock dock = place(factory, "dock", 1, 0, Direction.EAST, ShippingDock.class);
        pro.accept(item(factory, "plastic_filament"), Direction.WEST);

        int ticks = ticksUntil(factory, 200, () -> dock.totalShipped() == 1);

        int twoSeconds = 2 * Factory.TICKS_PER_SECOND;
        assertTrue(ticks >= twoSeconds && ticks <= twoSeconds + 2, "took " + ticks + " ticks");
    }
}
