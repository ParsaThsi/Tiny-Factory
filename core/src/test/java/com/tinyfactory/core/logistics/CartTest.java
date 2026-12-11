package com.tinyfactory.core.logistics;

import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.data.ItemType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CartTest {

    private static final GameData DATA = GameData.loadDefault();
    private static final ItemType HINGE = DATA.item("hinge");       // $30 a box
    private static final ItemType PAD = DATA.item("rubber_pad");    // $20 a box

    private Cart cart;
    private Wallet wallet;
    private Supplier supplier;
    private final List<Box> delivered = new ArrayList<>();

    @BeforeEach
    void setUp() {
        cart = new Cart();
        wallet = new Wallet(100);
        supplier = new Supplier(wallet);
        supplier.onDelivery(delivered::add);
    }

    @Test
    void plusAndMinusChangeQuantities() {
        cart.add(HINGE);
        cart.add(HINGE);
        cart.add(PAD);
        assertEquals(2, cart.quantity(HINGE));
        assertEquals(3, cart.totalBoxes());
        assertEquals(80, supplier.total(cart));

        assertTrue(cart.remove(HINGE));
        assertTrue(cart.remove(PAD));
        assertFalse(cart.remove(PAD), "already zero");
        assertEquals(List.of(HINGE), List.copyOf(cart.lines().keySet()), "zero lines disappear");
    }

    @Test
    void quantityIsCapped() {
        for (int i = 0; i < Cart.MAX_BOXES_PER_ITEM; i++) {
            assertTrue(cart.add(HINGE));
        }
        assertFalse(cart.add(HINGE));
        assertEquals(Cart.MAX_BOXES_PER_ITEM, cart.quantity(HINGE));
    }

    @Test
    void checkoutPaysOnceAndDeliversEveryBox() {
        cart.add(HINGE);
        cart.add(HINGE);
        cart.add(PAD);
        assertEquals(Supplier.CheckoutResult.ORDERED, supplier.checkout(cart, 0));
        assertEquals(20, wallet.balance(), "100 - 80");
        assertTrue(cart.isEmpty());
        assertEquals(3, supplier.pendingCount());

        supplier.tick(Supplier.DELIVERY_TICKS);
        assertEquals(3, delivered.size());
        assertEquals(2, delivered.stream().filter(b -> b.type() == HINGE).count());
    }

    @Test
    void checkoutIsAllOrNothing() {
        for (int i = 0; i < 4; i++) {
            cart.add(HINGE); // $120 > $100
        }
        assertEquals(Supplier.CheckoutResult.NOT_ENOUGH_MONEY, supplier.checkout(cart, 0));
        assertEquals(100, wallet.balance());
        assertEquals(0, supplier.pendingCount());
        assertEquals(4, cart.quantity(HINGE), "cart kept so the player can adjust it");
    }

    @Test
    void emptyCartAndProductsAreRefused() {
        assertEquals(Supplier.CheckoutResult.EMPTY_CART, supplier.checkout(cart, 0));
        cart.add(DATA.item("phone_stand"));
        assertEquals(Supplier.CheckoutResult.NOT_FOR_SALE, supplier.checkout(cart, 0));
        assertEquals(100, wallet.balance());
    }
}
