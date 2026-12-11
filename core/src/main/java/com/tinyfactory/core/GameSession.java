package com.tinyfactory.core;

import com.tinyfactory.core.assembly.Workstation;
import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.logistics.Box;
import com.tinyfactory.core.logistics.Cart;
import com.tinyfactory.core.logistics.IdSource;
import com.tinyfactory.core.logistics.Shipping;
import com.tinyfactory.core.logistics.Supplier;
import com.tinyfactory.core.logistics.Wallet;
import com.tinyfactory.core.sim.Factory;
import com.tinyfactory.core.sim.FactoryListener;
import com.tinyfactory.core.sim.Item;
import com.tinyfactory.core.sim.OutputSource;
import com.tinyfactory.core.sim.ShippingDock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Everything about one playthrough that isn't graphics: the factory, workstations, money,
 * the supplier and shipping. Later milestones add the clock, contracts and levels here.
 * The game calls {@link #tick()} 20 times a second.
 */
public class GameSession {

    public static final int STARTING_MONEY = 300;
    /** Workstations make the same products as this machine. */
    public static final String HAND_RECIPES = "assembler_t1";

    private final GameData data;
    private final Factory factory;
    private final Wallet wallet;
    private final IdSource boxIds = new IdSource();
    private final Supplier supplier;
    private final Shipping shipping;
    private final List<Workstation> workstations = new ArrayList<>();

    public GameSession(GameData data, FactoryGrid grid) {
        this.data = data;
        this.factory = new Factory(data, grid);
        this.wallet = new Wallet(STARTING_MONEY);
        this.supplier = new Supplier(wallet, boxIds);
        this.shipping = new Shipping(wallet);
        // Products that reach a dock by belt (later in the game) are paid for too.
        factory.addListener(new FactoryListener() {
            @Override
            public void itemShipped(Item item, ShippingDock dock) {
                if (shipping.accepts(item.type())) {
                    shipping.ship(item.type(), 1);
                }
            }
        });
    }

    public void tick() {
        factory.tick();
        supplier.tick(factory.currentTick());
    }

    public Supplier.OrderResult order(String itemId) {
        return supplier.order(data.item(itemId), factory.currentTick());
    }

    /** Pays for and orders everything in the cart (all or nothing). */
    public Supplier.CheckoutResult checkout(Cart cart) {
        return supplier.checkout(cart, factory.currentTick());
    }

    public Workstation addWorkstation() {
        Workstation workstation = new Workstation(data, HAND_RECIPES);
        workstations.add(workstation);
        return workstation;
    }

    /** Empties up to one box worth from an output crate into a new box. */
    public Optional<Box> collect(OutputSource source) {
        ItemType type = source.outputType();
        if (type == null) {
            return Optional.empty();
        }
        int count = source.takeOutput(Box.STANDARD_SIZE);
        return count == 0 ? Optional.empty() : Optional.of(new Box(boxIds.next(), type, count));
    }

    /** Ships a box of products. Returns the payout, or empty if it isn't a box of products. */
    public Optional<Shipping.Shipment> ship(Box box) {
        return Optional.ofNullable(shipping.ship(box));
    }

    public GameData data() {
        return data;
    }

    public Factory factory() {
        return factory;
    }

    public Wallet wallet() {
        return wallet;
    }

    public Supplier supplier() {
        return supplier;
    }

    public Shipping shipping() {
        return shipping;
    }

    public List<Workstation> workstations() {
        return Collections.unmodifiableList(workstations);
    }
}
