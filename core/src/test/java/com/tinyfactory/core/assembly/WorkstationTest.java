package com.tinyfactory.core.assembly;

import com.tinyfactory.core.assembly.Workstation.PlaceResult;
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

    private void buildPhoneStand() {
        assertEquals(PlaceResult.PLACED, bench.place("stand_base"));
        assertEquals(PlaceResult.PLACED, bench.place("hinge"));
        assertEquals(PlaceResult.PLACED, bench.place("rubber_pad"));
        assertTrue(bench.pack());
    }

    @Test
    void partsAreMainComponentThenAttachments() {
        assertEquals(List.of("stand_base", "hinge", "rubber_pad"), bench.parts());
        assertEquals("stand_base", bench.mainPart().id());
    }

    @Test
    void assemblingAndPackingAPhoneStand() {
        stockPhoneStandParts(1);

        assertEquals(PlaceResult.PLACED, bench.place("stand_base"));
        assertTrue(bench.isMainPlaced());
        assertFalse(bench.isComplete());
        // Attachments can go on in any order
        assertEquals(PlaceResult.PLACED, bench.place("rubber_pad"));
        assertEquals(PlaceResult.PLACED, bench.place("hinge"));
        assertTrue(bench.isComplete());
        assertEquals(0, bench.outputCount(), "not in the crate until packed");

        assertTrue(bench.pack());
        assertEquals(1, bench.outputCount());
        assertEquals("phone_stand", bench.outputType().id());
        assertFalse(bench.isMainPlaced());
        assertTrue(bench.attached().isEmpty());
        assertEquals(0, bench.trayCount("hinge"));
        assertEquals(1, bench.totalAssembled());
    }

    @Test
    void mainComponentGoesOnFirst() {
        stockPhoneStandParts(1);
        assertEquals(PlaceResult.NEED_MAIN_FIRST, bench.place("hinge"));
        assertEquals(1, bench.trayCount("hinge"), "nothing taken from the tray");
    }

    @Test
    void wrongPartsAreRefused() {
        stockPhoneStandParts(2);
        assertEquals(PlaceResult.NOT_IN_RECIPE, bench.place("motor"));
        bench.place("stand_base");
        assertEquals(PlaceResult.ALREADY_ATTACHED, bench.place("stand_base"));
        bench.place("hinge");
        assertEquals(PlaceResult.ALREADY_ATTACHED, bench.place("hinge"));
        assertEquals(1, bench.trayCount("hinge"));
    }

    @Test
    void emptyTrayIsReported() {
        stock("stand_base", 1);
        bench.place("stand_base");
        assertEquals(PlaceResult.TRAY_EMPTY, bench.place("hinge"));
    }

    @Test
    void finishedProductMustBePackedBeforeTheNextOne() {
        stockPhoneStandParts(2);
        bench.place("stand_base");
        bench.place("hinge");
        bench.place("rubber_pad");
        assertEquals(PlaceResult.PRODUCT_WAITING, bench.place("stand_base"));
        assertTrue(bench.pack());
        assertFalse(bench.pack(), "nothing left to pack");
    }

    @Test
    void checkChangesNothing() {
        stockPhoneStandParts(1);
        assertEquals(PlaceResult.PLACED, bench.check("stand_base"));
        assertFalse(bench.isMainPlaced());
        assertEquals(1, bench.trayCount("stand_base"));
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
        for (int i = 0; i < Workstation.OUTPUT_CAPACITY; i++) {
            buildPhoneStand();
        }
        stockPhoneStandParts(1);
        assertEquals(PlaceResult.OUTPUT_FULL, bench.place("stand_base"));

        assertEquals(4, bench.takeOutput(4));
        assertEquals(6, bench.outputCount());
        assertEquals(PlaceResult.PLACED, bench.place("stand_base"));
    }

    @Test
    void productCanChangeWheneverTheMatIsClear() {
        stockPhoneStandParts(1);
        bench.place("stand_base");
        assertFalse(bench.canChangeRecipe(), "a stand base is on the mat");
        assertFalse(bench.selectNextRecipe());

        bench.place("hinge");
        bench.place("rubber_pad");
        bench.pack();
        assertTrue(bench.selectNextRecipe(), "a phone stand in the crate doesn't block switching");
        assertEquals("remote_control", bench.product().id());
    }

    @Test
    void crateWithAnotherProductMustBeEmptiedFirst() {
        stockPhoneStandParts(1);
        buildPhoneStand();
        bench.selectNextRecipe(); // remote control
        stock("plastic_casing", 1);
        assertEquals(PlaceResult.CRATE_HAS_OTHER, bench.place("plastic_casing"));
        bench.takeOutput(10);
        assertEquals(PlaceResult.PLACED, bench.place("plastic_casing"));
    }

    @Test
    void clearingTheMatPutsPartsBackInTheTrays() {
        stockPhoneStandParts(1);
        bench.place("stand_base");
        bench.place("hinge");
        assertEquals(2, bench.clearMat());
        assertFalse(bench.isMainPlaced());
        assertEquals(1, bench.trayCount("stand_base"));
        assertEquals(1, bench.trayCount("hinge"));
        assertTrue(bench.selectNextRecipe(), "mat is clear, so switching works");
    }

    @Test
    void partsCanBeTakenBackOutOfATray() {
        stock("hinge", 7);
        assertEquals(7, bench.takeFromTray("hinge", 10));
        assertEquals(0, bench.trayCount("hinge"));
        assertEquals(0, bench.takeFromTray("hinge", 10));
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
}
