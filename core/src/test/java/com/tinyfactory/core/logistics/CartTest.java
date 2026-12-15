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
    private static final ItemType HINGE = DATA.item("hinge");            // $3 each
    private static final ItemType PAD = DATA.item("rubber_pad");         // $2 each
    private static final ItemType LOCKER = DATA.item("storage_locker");  // $150

    private Cart cart;
    private Wallet wallet;
    private Supplier supplier;
    private final List<Box> delivered = new ArrayList<>();

    @BeforeEach
    void setUp() {
        cart = new Cart();
        wallet = new Wallet(500);
        supplier = new Supplier(wallet);
        supplier.onDelivery(delivered::add);
    }

    @Test
    void quantitiesAreSinglePartsPricedEach() {
        cart.add(HINGE, 8);
        cart.add(PAD);
        assertEquals(8, cart.quantity(HINGE));
        assertEquals(8 * 3 + 2, supplier.total(cart));

        assertTrue(cart.remove(PAD));
        assertFalse(cart.remove(PAD), "already zero");
        assertEquals(List.of(HINGE), List.copyOf(cart.lines().keySet()), "zero lines disappear");
        assertEquals(3, cart.remove(HINGE, 3));
        assertEquals(5, cart.quantity(HINGE));
    }

    @Test
    void quantityIsCapped() {
        assertEquals(Cart.MAX_PARTS_PER_ITEM, cart.add(HINGE, 100));
        assertFalse(cart.add(HINGE));
        assertEquals(Cart.MAX_EQUIPMENT_PER_ITEM, cart.add(LOCKER, 10));
    }

    @Test
    void anOrderOfEightArrivesAsOneBoxOfEight() {
        cart.add(HINGE, 8);
        assertEquals(Supplier.CheckoutResult.ORDERED, supplier.checkout(cart, 0));
        supplier.tick(Supplier.DELIVERY_TICKS);
        assertEquals(1, delivered.size());
        assertEquals(8, delivered.get(0).count());
        assertEquals(500 - 24, wallet.balance());
    }

    @Test
    void bigOrdersAreSplitIntoBoxesOfTen() {
        cart.add(HINGE, 23);
        assertEquals(3, cart.totalBoxes());
        supplier.checkout(cart, 0);
        supplier.tick(Supplier.DELIVERY_TICKS);
        assertEquals(List.of(10, 10, 3), delivered.stream().map(Box::count).toList());
    }

    @Test
    void equipmentComesOnePerCrate() {
        cart.add(LOCKER, 2);
        assertEquals(2, cart.totalBoxes());
        assertEquals(Supplier.CheckoutResult.ORDERED, supplier.checkout(cart, 0));
        supplier.tick(Supplier.DELIVERY_TICKS);
        assertEquals(2, delivered.size());
        assertTrue(delivered.stream().allMatch(b -> b.count() == 1 && b.type() == LOCKER));
        assertEquals(200, wallet.balance());
    }

    @Test
    void checkoutIsAllOrNothing() {
        cart.add(LOCKER, 3); // $450
        cart.add(HINGE, 30); // $90
        assertEquals(Supplier.CheckoutResult.NOT_ENOUGH_MONEY, supplier.checkout(cart, 0));
        assertEquals(500, wallet.balance());
        assertEquals(0, supplier.pendingCount());
        assertEquals(30, cart.quantity(HINGE), "cart kept so the player can adjust it");
    }

    @Test
    void emptyCartAndProductsAreRefused() {
        assertEquals(Supplier.CheckoutResult.EMPTY_CART, supplier.checkout(cart, 0));
        cart.add(DATA.item("phone_stand"));
        assertEquals(Supplier.CheckoutResult.NOT_FOR_SALE, supplier.checkout(cart, 0));
        assertEquals(500, wallet.balance());
    }

    @Test
    void lockerHoldsEightNonEmptyBoxes() {
        Locker locker = new Locker();
        assertFalse(locker.store(new Box(1, HINGE, 0)), "empty boxes go in the bin");
        for (int i = 0; i < Locker.CAPACITY; i++) {
            assertTrue(locker.store(new Box(i + 2, HINGE, 5)));
        }
        assertTrue(locker.isFull());
        assertFalse(locker.store(new Box(99, PAD, 10)));
        Box taken = locker.take(0);
        assertEquals(5, taken.count());
        assertEquals(Locker.CAPACITY - 1, locker.size());
    }
}
