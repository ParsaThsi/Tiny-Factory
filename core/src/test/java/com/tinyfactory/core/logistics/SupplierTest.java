package com.tinyfactory.core.logistics;

import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.data.ItemType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SupplierTest {

    private static final GameData DATA = GameData.loadDefault();

    private Wallet wallet;
    private Supplier supplier;
    private final List<Box> delivered = new ArrayList<>();

    @BeforeEach
    void setUp() {
        wallet = new Wallet(100);
        supplier = new Supplier(wallet);
        supplier.onDelivery(delivered::add);
    }

    @Test
    void orderingChargesTheBoxPriceUpFront() {
        ItemType hinge = DATA.item("hinge");

        assertEquals(Supplier.OrderResult.ORDERED, supplier.order(hinge, 0));

        assertEquals(30, supplier.boxPrice(hinge));
        assertEquals(70, wallet.balance());
        assertEquals(1, supplier.pendingCount());
    }

    @Test
    void boxArrivesAfterTheDeliveryTime() {
        supplier.order(DATA.item("hinge"), 0);

        supplier.tick(Supplier.DELIVERY_TICKS - 1);
        assertTrue(delivered.isEmpty());

        supplier.tick(Supplier.DELIVERY_TICKS);
        assertEquals(1, delivered.size());
        Box box = delivered.get(0);
        assertEquals("hinge", box.type().id());
        assertEquals(Box.STANDARD_SIZE, box.count());
        assertEquals(0, supplier.pendingCount());
    }

    @Test
    void cannotOrderWithoutEnoughMoney() {
        ItemType motor = DATA.item("motor"); // $150 a box

        assertEquals(Supplier.OrderResult.NOT_ENOUGH_MONEY, supplier.order(motor, 0));
        assertEquals(100, wallet.balance());
        assertEquals(0, supplier.pendingCount());
    }

    @Test
    void productsAreNotForSale() {
        assertEquals(Supplier.OrderResult.NOT_FOR_SALE, supplier.order(DATA.item("desk_fan"), 0));
    }

    @Test
    void reportsTimeUntilTheNextDelivery() {
        assertEquals(-1, supplier.ticksUntilNextDelivery(0));
        supplier.order(DATA.item("hinge"), 0);
        supplier.order(DATA.item("rubber_pad"), 100);

        assertEquals(Supplier.DELIVERY_TICKS - 50, supplier.ticksUntilNextDelivery(50));
    }

    @Test
    void walletNeverGoesNegative() {
        assertFalse(wallet.trySpend(101));
        assertTrue(wallet.trySpend(100));
        assertEquals(0, wallet.balance());
        wallet.earn(25);
        assertEquals(25, wallet.balance());
    }
}
