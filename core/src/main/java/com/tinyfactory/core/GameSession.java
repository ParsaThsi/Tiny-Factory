package com.tinyfactory.core;

import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.logistics.Supplier;
import com.tinyfactory.core.logistics.Wallet;
import com.tinyfactory.core.sim.Factory;

/**
 * Everything about one playthrough that isn't graphics: the factory, money and the supplier.
 * Later milestones add the clock, contracts and levels here. The game calls {@link #tick()}
 * 20 times a second.
 */
public class GameSession {

    public static final int STARTING_MONEY = 300;

    private final GameData data;
    private final Factory factory;
    private final Wallet wallet;
    private final Supplier supplier;

    public GameSession(GameData data, FactoryGrid grid) {
        this.data = data;
        this.factory = new Factory(data, grid);
        this.wallet = new Wallet(STARTING_MONEY);
        this.supplier = new Supplier(wallet);
    }

    public void tick() {
        factory.tick();
        supplier.tick(factory.currentTick());
    }

    public Supplier.OrderResult order(String itemId) {
        return supplier.order(data.item(itemId), factory.currentTick());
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
}
