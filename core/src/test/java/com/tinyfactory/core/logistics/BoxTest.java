package com.tinyfactory.core.logistics;

import com.tinyfactory.core.FactoryGrid;
import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.sim.Direction;
import com.tinyfactory.core.sim.Factory;
import com.tinyfactory.core.sim.GridPos;
import com.tinyfactory.core.sim.ProcessingMachine;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BoxTest {

    private static final GameData DATA = GameData.loadDefault();

    private ProcessingMachine newAssembler() {
        Factory factory = new Factory(DATA, new FactoryGrid(4, 4));
        return (ProcessingMachine) factory.place("assembler_t1", new GridPos(0, 0), Direction.EAST).orElseThrow();
    }

    @Test
    void unloadingMovesWhatFitsAndKeepsTheRest() {
        ProcessingMachine assembler = newAssembler();
        assembler.restock(DATA.item("hinge"), 6);
        Box box = new Box(1, DATA.item("hinge"), 10);

        assertEquals(4, box.unloadableInto(assembler));
        assertEquals(4, box.unloadInto(assembler));

        assertEquals(6, box.count());
        assertEquals(10, assembler.inputCount("hinge"));
    }

    @Test
    void unloadingTheWrongPartMovesNothing() {
        ProcessingMachine assembler = newAssembler();
        Box box = new Box(1, DATA.item("motor"), 10);

        assertEquals(0, box.unloadInto(assembler));
        assertEquals(10, box.count());
    }

    @Test
    void anEmptiedBoxSaysSo() {
        ProcessingMachine assembler = newAssembler();
        Box box = new Box(1, DATA.item("hinge"), 3);

        box.unloadInto(assembler);

        assertTrue(box.isEmpty());
        assertEquals("empty box", box.describe());
        assertEquals("Hinge box (5)", new Box(2, DATA.item("hinge"), 5).describe());
    }
}
