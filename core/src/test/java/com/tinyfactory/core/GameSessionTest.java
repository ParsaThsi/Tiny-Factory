package com.tinyfactory.core;

import com.tinyfactory.core.assembly.Workstation;
import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.logistics.Box;
import com.tinyfactory.core.logistics.Supplier;
import com.tinyfactory.core.sim.Direction;
import com.tinyfactory.core.sim.GridPos;
import com.tinyfactory.core.sim.ProcessingMachine;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GameSessionTest {

    private static final GameData DATA = GameData.loadDefault();

    private static void run(GameSession session, int ticks) {
        for (int i = 0; i < ticks; i++) {
            session.tick();
        }
    }

    /** Order parts, wait for delivery; returns the three phone-stand part boxes. */
    private static List<Box> orderPhoneStandParts(GameSession session) {
        List<Box> arrived = new ArrayList<>();
        session.supplier().onDelivery(arrived::add);
        // $40 + $30 + $20 per box of 10
        assertEquals(Supplier.OrderResult.ORDERED, session.order("stand_base"));
        assertEquals(Supplier.OrderResult.ORDERED, session.order("hinge"));
        assertEquals(Supplier.OrderResult.ORDERED, session.order("rubber_pad"));
        assertEquals(GameSession.STARTING_MONEY - 90, session.wallet().balance());
        run(session, Supplier.DELIVERY_TICKS);
        assertEquals(3, arrived.size());
        return arrived;
    }

    @Test
    void machineFillsItsCrateWhichIsCollectedAndShippedForMoney() {
        GameSession session = new GameSession(DATA, new FactoryGrid(6, 6));
        ProcessingMachine assembler = (ProcessingMachine) session.factory()
                .place("assembler_t1", new GridPos(1, 1), Direction.EAST).orElseThrow();

        List<Box> parts = orderPhoneStandParts(session);
        parts.forEach(box -> box.unloadInto(assembler));
        assertTrue(parts.stream().allMatch(Box::isEmpty));

        run(session, 125 * 20); // 10 x 12 s
        assertEquals(10, assembler.outputCount(), "products wait in the crate");

        Box crate = session.collect(assembler).orElseThrow();
        assertEquals("phone_stand", crate.type().id());
        assertEquals(10, crate.count());
        assertEquals(0, assembler.outputCount());

        assertEquals(150, session.ship(crate).orElseThrow().payment());
        assertEquals(GameSession.STARTING_MONEY - 90 + 150, session.wallet().balance());
    }

    @Test
    void handAssemblyAtTheWorkstation() {
        GameSession session = new GameSession(DATA, new FactoryGrid(6, 6));
        Workstation bench = session.addWorkstation();
        orderPhoneStandParts(session).forEach(box -> box.unloadInto(bench));

        bench.place("stand_base");
        bench.place("hinge");
        bench.place("rubber_pad");
        assertTrue(bench.pack());
        Box crate = session.collect(bench).orElseThrow();
        assertEquals(1, crate.count());
        assertEquals(15, session.ship(crate).orElseThrow().payment());
    }

    @Test
    void productsReachingADockByBeltArePaidFor() {
        GameSession session = new GameSession(DATA, new FactoryGrid(6, 6));
        ProcessingMachine assembler = (ProcessingMachine) session.factory()
                .place("assembler_t1", new GridPos(1, 1), Direction.EAST).orElseThrow();
        session.factory().place("dock", new GridPos(2, 1), Direction.EAST).orElseThrow();
        orderPhoneStandParts(session).forEach(box -> box.unloadInto(assembler));

        run(session, 13 * 20);
        assertEquals(1, session.shipping().shippedCount("phone_stand"));
        assertEquals(GameSession.STARTING_MONEY - 90 + 15, session.wallet().balance());
    }

    @Test
    void aHeldBoxIsToppedUpWithTheSameProductOnly() {
        GameSession session = new GameSession(DATA, new FactoryGrid(6, 6));
        Workstation bench = session.addWorkstation();
        for (String part : new String[] {"stand_base", "hinge", "rubber_pad"}) {
            bench.restock(DATA.item(part), 10);
        }
        for (int i = 0; i < 4; i++) {
            bench.place("stand_base");
            bench.place("hinge");
            bench.place("rubber_pad");
            bench.pack();
        }
        Box held = new Box(1, DATA.item("phone_stand"), 8);
        assertEquals(2, session.collectInto(bench, held), "only 2 more fit");
        assertEquals(10, held.count());
        assertEquals(2, bench.outputCount());

        Box remotes = new Box(2, DATA.item("remote_control"), 1);
        assertEquals(0, session.collectInto(bench, remotes), "different product");
    }

    @Test
    void collectingAnEmptyCrateGivesNothing() {
        GameSession session = new GameSession(DATA, new FactoryGrid(6, 6));
        assertTrue(session.collect(session.addWorkstation()).isEmpty());
    }
}
