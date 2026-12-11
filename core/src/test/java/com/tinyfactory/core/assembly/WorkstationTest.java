package com.tinyfactory.core.assembly;

import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.data.ItemType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorkstationTest {

    private static final GameData DATA = GameData.loadDefault();

    private Workstation bench;

    @BeforeEach
    void setUp() {
        bench = new Workstation(DATA, "assembler_t1");
        assertEquals("phone_stand", bench.product().id(), "phone stand is the first recipe");
    }

    private void stock(String itemId, int count) {
        assertEquals(count, bench.restock(DATA.item(itemId), count));
    }

    private void stockPhoneStandParts(int count) {
        stock("stand_base", count);
        stock("hinge", count);
        stock("rubber_pad", count);
    }

    private void finishStep() {
        assertTrue(bench.startStep());
        for (int i = 0; i < Workstation.STEP_TICKS; i++) {
            bench.tick();
        }
    }

    @Test
    void stepsAreMainComponentThenAttachments() {
        assertEquals(List.of("stand_base", "hinge", "rubber_pad"), bench.steps());
    }

    @Test
    void assemblesAPhoneStandInThreeSteps() {
        stockPhoneStandParts(1);

        finishStep();
        assertEquals(1, bench.stepsDone());
        assertEquals("hinge", bench.nextPart().id());
        finishStep();
        assertEquals(0, bench.outputCount());
        finishStep();

        assertEquals(1, bench.outputCount());
        assertEquals("phone_stand", bench.outputType().id());
        assertEquals(0, bench.stepsDone());
        assertEquals(0, bench.trayCount("stand_base"));
        assertEquals(0, bench.trayCount("rubber_pad"));
    }

    @Test
    void aStepTakesItsTimeAndCanNotBeDoubleStarted() {
        stockPhoneStandParts(2);
        assertTrue(bench.startStep());
        assertEquals(Workstation.Status.WORKING, bench.status());
        assertFalse(bench.startStep(), "already working on a step");

        for (int i = 0; i < Workstation.STEP_TICKS - 1; i++) {
            bench.tick();
        }
        assertEquals(0, bench.stepsDone());
        bench.tick();
        assertEquals(1, bench.stepsDone());
        assertEquals(1, bench.trayCount("stand_base"), "only one base was used");
    }

    @Test
    void waitsForMissingParts() {
        stock("stand_base", 1);
        stock("hinge", 1);
        finishStep();
        finishStep();
        assertEquals(Workstation.Status.MISSING_PART, bench.status());
        assertEquals("rubber_pad", bench.nextPart().id());
        assertFalse(bench.startStep());

        stock("rubber_pad", 1);
        assertEquals(Workstation.Status.READY, bench.status());
    }

    @Test
    void traysTakeOnlyPartsOfTheCurrentProductUpToTen() {
        ItemType hinge = DATA.item("hinge");
        assertEquals(10, bench.restock(hinge, 25));
        assertEquals(0, bench.spaceFor(hinge));
        assertEquals(0, bench.restock(DATA.item("motor"), 10), "phone stands don't use motors");
    }

    @Test
    void fullOutputCrateStopsNewProducts() {
        stockPhoneStandParts(10);
        for (int product = 0; product < Workstation.OUTPUT_CAPACITY; product++) {
            finishStep();
            finishStep();
            finishStep();
        }
        stockPhoneStandParts(1);
        assertEquals(Workstation.OUTPUT_CAPACITY, bench.outputCount());
        assertEquals(Workstation.Status.OUTPUT_FULL, bench.status());

        assertEquals(4, bench.takeOutput(4));
        assertEquals(6, bench.outputCount());
        assertEquals(Workstation.Status.READY, bench.status());
    }

    @Test
    void productCanOnlyChangeBetweenProducts() {
        stockPhoneStandParts(1);
        finishStep();
        assertFalse(bench.canChangeRecipe(), "a stand base is half-built");
        assertFalse(bench.selectNextRecipe());

        finishStep();
        finishStep();
        assertFalse(bench.canChangeRecipe(), "output crate still has a phone stand");
        bench.takeOutput(10);

        assertTrue(bench.selectNextRecipe());
        assertEquals("remote_control", bench.product().id());
    }

    @Test
    void partsStayInTheTraysWhenSwitchingProducts() {
        stock("hinge", 6);
        assertTrue(bench.selectNextRecipe());
        assertEquals(6, bench.trayCount("hinge"));
        while (!bench.product().id().equals("phone_stand")) {
            bench.selectNextRecipe();
        }
        assertEquals(6, bench.trayCount("hinge"));
    }

    @Test
    void secondsPerProductMatchesTheDesign() {
        assertEquals(4.5f, bench.secondsPerProduct(), 0.001f, "3 steps x 1.5 s");
    }
}
