package com.tinyfactory.core.logistics;

import com.tinyfactory.core.data.GameData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ShippingTest {

    private static final GameData DATA = GameData.loadDefault();

    private Wallet wallet;
    private Shipping shipping;

    @BeforeEach
    void setUp() {
        wallet = new Wallet(0);
        shipping = new Shipping(wallet);
    }

    @Test
    void shippingABoxPaysBasePriceAndEmptiesIt() {
        Box box = new Box(1, DATA.item("phone_stand"), 10);
        Shipping.Shipment shipment = shipping.ship(box);

        assertEquals(150, shipment.payment(), "10 x $15");
        assertEquals(150, wallet.balance());
        assertTrue(box.isEmpty());
        assertEquals(10, shipping.shippedCount("phone_stand"));
        assertEquals(150, shipping.totalEarned());
    }

    @Test
    void partsCanNotBeShipped() {
        Box hinges = new Box(1, DATA.item("hinge"), 10);
        assertNull(shipping.ship(hinges));
        assertEquals(10, hinges.count(), "the box is untouched");
        assertEquals(0, wallet.balance());
        assertThrows(IllegalArgumentException.class, () -> shipping.ship(DATA.item("hinge"), 1));
    }

    @Test
    void emptyBoxShipsNothing() {
        assertNull(shipping.ship(new Box(1, DATA.item("phone_stand"), 0)));
    }

    @Test
    void listenersHearAboutShipments() {
        List<Shipping.Shipment> heard = new ArrayList<>();
        shipping.onShipment(heard::add);
        shipping.ship(DATA.item("remote_control"), 3);
        assertEquals(1, heard.size());
        assertEquals(105, heard.get(0).payment(), "3 x $35");
    }
}
