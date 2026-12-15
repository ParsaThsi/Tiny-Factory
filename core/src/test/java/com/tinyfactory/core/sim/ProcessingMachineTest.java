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

        assertBetween(4 * Factory.TICKS_PER_SECOND, ticks);
    }

    @Test
    void assemblerT1MakesAPhoneStandInTwelveSeconds() {
        ProcessingMachine assembler = place(factory, "assembler_t1", 0, 0, Direction.EAST, ProcessingMachine.class);
        ShippingDock dock = place(factory, "dock", 1, 0, Direction.EAST, ShippingDock.class);
        restockAll(assembler, "stand_base", "hinge", "rubber_pad");

        int ticks = ticksUntil(factory, 400, () -> dock.shippedCount("phone_stand") == 1);

        assertBetween(12 * Factory.TICKS_PER_SECOND, ticks);
    }

    @Test
    void assemblerT2IsTwiceAsFast() {
        ProcessingMachine assembler = place(factory, "assembler_t2", 0, 0, Direction.EAST, ProcessingMachine.class);
        ShippingDock dock = place(factory, "dock", 1, 0, Direction.EAST, ShippingDock.class);
        restockAll(assembler, "stand_base", "hinge", "rubber_pad");

        int ticks = ticksUntil(factory, 400, () -> dock.shippedCount("phone_stand") == 1);

        assertBetween(6 * Factory.TICKS_PER_SECOND, ticks);
    }

    @Test
    void rejectsItemsTheRecipeDoesNotUse() {
        ProcessingMachine printer = place(factory, "printer", 0, 0, Direction.EAST, ProcessingMachine.class);

        assertFalse(printer.accept(item(factory, "steel_sheet"), Direction.WEST));
        assertEquals(0, printer.spaceFor(DATA.item("steel_sheet")));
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
        ProcessingMachine assembler = place(factory, "assembler_t1", 0, 0, Direction.EAST, ProcessingMachine.class);
        assembler.setRecipe(DATA.recipe("assemble_remote"));
        ShippingDock dock = place(factory, "dock", 1, 0, Direction.EAST, ShippingDock.class);

        assembler.restock(DATA.item("plastic_casing"), 1);
        assembler.restock(DATA.item("circuit_board"), 1);
        factory.tick(20 * Factory.TICKS_PER_SECOND);
        assertEquals(0, dock.totalShipped(), "no battery yet");
        assertEquals(MachineState.IDLE, assembler.state());

        assembler.restock(DATA.item("battery"), 1);
        ticksUntil(factory, 400, () -> dock.shippedCount("remote_control") == 1);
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
    void restockTakesOnlyWhatFits() {
        ProcessingMachine assembler = place(factory, "assembler_t1", 0, 0, Direction.EAST, ProcessingMachine.class);

        assertEquals(10, assembler.restock(DATA.item("hinge"), 15));
        assertEquals(0, assembler.restock(DATA.item("hinge"), 5), "slot is full");
        assertEquals(0, assembler.restock(DATA.item("battery"), 5), "phone stands don't use batteries");
        assertEquals(10, assembler.inputCount("hinge"));
    }

    @Test
    void recipeCanOnlyChangeWithNothingLoaded() {
        ProcessingMachine assembler = place(factory, "assembler_t1", 0, 0, Direction.EAST, ProcessingMachine.class);
        assembler.restock(DATA.item("hinge"), 7);
        assertFalse(assembler.setRecipe(DATA.recipe("assemble_remote")), "hinges are loaded");
        assertEquals("phone_stand", assembler.recipe().output());

        assertEquals(7, assembler.takeInput("hinge", 10));
        assertEquals(0, assembler.inputCount("hinge"));
        assertTrue(assembler.setRecipe(DATA.recipe("assemble_remote")));
        assertEquals("remote_control", assembler.recipe().output());
    }

    @Test
    void crateWithTheOldProductBlocksTheNewOne() {
        ProcessingMachine assembler = place(factory, "assembler_t1", 0, 0, Direction.EAST, ProcessingMachine.class);
        restockAll(assembler, "stand_base", "hinge", "rubber_pad");
        ticksUntil(factory, 400, () -> assembler.outputCount() == 1);
        assertTrue(assembler.setRecipe(DATA.recipe("assemble_remote")));

        restockAll(assembler, "plastic_casing", "circuit_board", "battery");
        factory.tick(400);
        assertEquals(MachineState.BLOCKED, assembler.state(), "a phone stand is still in the crate");
        assertEquals(1, assembler.outputCount());

        assembler.takeOutput(10);
        ticksUntil(factory, 50, () -> assembler.outputCount() == 1);
        assertEquals("remote_control", assembler.outputType().id());
    }

    private static void restockAll(ProcessingMachine machine, String... itemIds) {
        for (String id : itemIds) {
            machine.restock(DATA.item(id), 1);
        }
    }

    private static void assertBetween(int expected, int actual) {
        assertTrue(actual >= expected && actual <= expected + 2, "took " + actual + " ticks, expected ~" + expected);
    }
}
