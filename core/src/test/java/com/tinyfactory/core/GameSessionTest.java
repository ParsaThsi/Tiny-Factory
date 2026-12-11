package com.tinyfactory.core;

import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.logistics.Box;
import com.tinyfactory.core.logistics.Supplier;
import com.tinyfactory.core.sim.Direction;
import com.tinyfactory.core.sim.GridPos;
import com.tinyfactory.core.sim.ProcessingMachine;
import com.tinyfactory.core.sim.ShippingDock;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GameSessionTest {

    @Test
    void orderRestockAndProduceEndToEnd() {
        GameSession session = new GameSession(GameData.loadDefault(), new FactoryGrid(6, 6));
        List<Box> arrived = new ArrayList<>();
        session.supplier().onDelivery(arrived::add);
        ProcessingMachine assembler = (ProcessingMachine) session.factory()
                .place("assembler_t1", new GridPos(1, 1), Direction.EAST).orElseThrow();
        ShippingDock dock = (ShippingDock) session.factory()
                .place("dock", new GridPos(2, 1), Direction.EAST).orElseThrow();

        // Phone stand parts cost $40 + $30 + $20 per box of 10.
        assertEquals(Supplier.OrderResult.ORDERED, session.order("stand_base"));
        assertEquals(Supplier.OrderResult.ORDERED, session.order("hinge"));
        assertEquals(Supplier.OrderResult.ORDERED, session.order("rubber_pad"));
        assertEquals(GameSession.STARTING_MONEY - 90, session.wallet().balance());

        for (int i = 0; i < Supplier.DELIVERY_TICKS; i++) {
            session.tick();
        }
        assertEquals(3, arrived.size());

        arrived.forEach(box -> box.unloadInto(assembler));
        assertTrue(arrived.stream().allMatch(Box::isEmpty));

        for (int i = 0; i < 125 * 20; i++) {
            session.tick();
        }
        assertEquals(10, dock.shippedCount("phone_stand"));
    }
}
