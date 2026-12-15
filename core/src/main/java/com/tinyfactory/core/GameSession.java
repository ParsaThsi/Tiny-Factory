package com.tinyfactory.core;

import com.tinyfactory.core.assembly.Workstation;
import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.data.ItemCategory;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.data.LevelSpec;
import com.tinyfactory.core.logistics.Box;
import com.tinyfactory.core.logistics.Cart;
import com.tinyfactory.core.logistics.IdSource;
import com.tinyfactory.core.logistics.Locker;
import com.tinyfactory.core.logistics.Shipping;
import com.tinyfactory.core.logistics.Supplier;
import com.tinyfactory.core.logistics.Wallet;
import com.tinyfactory.core.progress.Balance;
import com.tinyfactory.core.progress.Contract;
import com.tinyfactory.core.progress.ContractBoard;
import com.tinyfactory.core.progress.DaySummary;
import com.tinyfactory.core.progress.GameClock;
import com.tinyfactory.core.progress.Progression;
import com.tinyfactory.core.sim.Factory;
import com.tinyfactory.core.sim.FactoryListener;
import com.tinyfactory.core.sim.Item;
import com.tinyfactory.core.sim.OutputSource;
import com.tinyfactory.core.sim.ShippingDock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Everything about one playthrough that isn't graphics: the factory, workstations, money,
 * supplier, shipping, and the day cycle with contracts, levels and rent.
 * The game calls {@link #tick()} 20 times a second; the simulation only runs during work hours.
 *
 * <p>A day: morning offers and a daily special, work until 18:00 (or clocking out), then
 * unfinished contracts fail, rent is charged and a {@link DaySummary} is published. The game
 * shows it and calls {@link #startNextDay()}.
 */
public class GameSession {

    public static final int STARTING_MONEY = 300;
    /** Workstations make the same products as this machine. */
    public static final String HAND_RECIPES = "assembler_t1";

    public enum Phase {
        /** 08:00 to 18:00: the factory runs. */
        WORKING,
        /** The day is over and its summary is showing. */
        DAY_OVER,
        /** The factory was closed for debt. */
        RUN_LOST
    }

    private final GameData data;
    private final Factory factory;
    private final Wallet wallet;
    private final IdSource boxIds = new IdSource();
    private final Supplier supplier;
    private final Shipping shipping;
    private final List<Workstation> workstations = new ArrayList<>();
    private final List<Locker> lockers = new ArrayList<>();

    private final GameClock clock = new GameClock(Balance.DAY_TICKS);
    private final ContractBoard contracts;
    private final Progression progression;
    private final Random specialRandom;
    private Phase phase = Phase.WORKING;
    private int daysInDebt;

    // Today's tallies for the summary
    private final List<Contract> completedToday = new ArrayList<>();
    private int xpToday;
    private int levelAtStartOfDay;
    private final List<String> unlockedToday = new ArrayList<>();

    private final List<Consumer<DaySummary>> dayEndListeners = new ArrayList<>();
    private final List<Consumer<LevelSpec>> levelUpListeners = new ArrayList<>();
    private DaySummary lastSummary;

    public GameSession(GameData data, FactoryGrid grid) {
        this(data, grid, new Random().nextLong());
    }

    /** @param seed makes contracts and specials repeatable (tests use a fixed seed) */
    public GameSession(GameData data, FactoryGrid grid, long seed) {
        this.data = data;
        this.factory = new Factory(data, grid);
        this.wallet = new Wallet(STARTING_MONEY);
        this.supplier = new Supplier(wallet, boxIds);
        this.shipping = new Shipping(wallet);
        this.contracts = new ContractBoard(seed);
        this.progression = new Progression(data);
        this.specialRandom = new Random(seed ^ 0x5DEECE66DL);

        shipping.onShipment(this::countTowardContracts);
        // Products that reach a dock by belt (later in the game) are paid for too.
        factory.addListener(new FactoryListener() {
            @Override
            public void itemShipped(Item item, ShippingDock dock) {
                if (shipping.accepts(item.type())) {
                    shipping.ship(item.type(), 1);
                }
            }
        });
        startDay();
    }

    // ---- the day cycle -----------------------------------------------------------------

    public void tick() {
        if (phase != Phase.WORKING) {
            return;
        }
        factory.tick();
        supplier.tick(factory.currentTick());
        clock.tick();
        if (clock.isDayOver()) {
            endDay();
        }
    }

    /** Ends the working day early (the time clock by the door). */
    public void clockOut() {
        if (phase == Phase.WORKING) {
            endDay();
        }
    }

    private void startDay() {
        wallet.resetDayTotals();
        completedToday.clear();
        unlockedToday.clear();
        xpToday = 0;
        levelAtStartOfDay = progression.level();

        // Day 1 is for learning: no special yet (and no rent).
        ItemType special = null;
        List<ItemType> products = progression.unlockedProducts();
        if (clock.day() > 1 && !products.isEmpty()) {
            special = products.get(specialRandom.nextInt(products.size()));
        }
        shipping.setSpecial(special);
        contracts.newDay(products, progression.level(), special);
    }

    private void endDay() {
        List<Contract> failed = contracts.endDay();
        int rent = Balance.rentForDay(clock.day());
        wallet.charge(rent);
        daysInDebt = wallet.balance() < 0 ? daysInDebt + 1 : 0;
        boolean lost = daysInDebt >= Balance.DEBT_DAYS_TO_LOSE;
        phase = lost ? Phase.RUN_LOST : Phase.DAY_OVER;

        lastSummary = new DaySummary(clock.day(), wallet.earnedToday(), wallet.spentToday(), rent,
                wallet.balance(), completedToday, failed, xpToday, levelAtStartOfDay, progression.level(),
                unlockedToday, daysInDebt, lost);
        dayEndListeners.forEach(l -> l.accept(lastSummary));
    }

    /**
     * Starts the next morning after the summary. Boxes ordered late arrive now.
     *
     * @return false if the day isn't over or the run is lost
     */
    public boolean startNextDay() {
        if (phase != Phase.DAY_OVER) {
            return false;
        }
        clock.nextDay();
        supplier.deliverAllNow();
        phase = Phase.WORKING;
        startDay();
        return true;
    }

    // ---- contracts and XP --------------------------------------------------------------

    public boolean acceptContract(Contract contract) {
        return phase == Phase.WORKING && contracts.accept(contract);
    }

    private void countTowardContracts(Shipping.Shipment shipment) {
        for (Contract done : contracts.recordShipment(shipment.type(), shipment.count())) {
            completedToday.add(done);
            wallet.earn(done.reward());
            xpToday += done.xp();
            for (LevelSpec reached : progression.addXp(done.xp())) {
                unlockedToday.addAll(reached.unlocks());
                levelUpListeners.forEach(l -> l.accept(reached));
            }
        }
    }

    // ---- actions -----------------------------------------------------------------------

    public Supplier.OrderResult order(String itemId) {
        return supplier.order(data.item(itemId), factory.currentTick());
    }

    /** Pays for and orders everything in the cart (all or nothing). Locked items are refused. */
    public Supplier.CheckoutResult checkout(Cart cart) {
        if (cart.lines().keySet().stream().anyMatch(i -> i.category() != ItemCategory.PRODUCT && !progression.canBuy(i))) {
            return Supplier.CheckoutResult.LOCKED;
        }
        return supplier.checkout(cart, factory.currentTick());
    }

    /** Sets up a new locker (from a delivered locker crate). */
    public Locker addLocker() {
        Locker locker = new Locker();
        lockers.add(locker);
        return locker;
    }

    public List<Locker> lockers() {
        return Collections.unmodifiableList(lockers);
    }

    public Workstation addWorkstation() {
        Workstation workstation = new Workstation(data, HAND_RECIPES);
        workstation.setProductFilter(progression::isUnlocked);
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

    /**
     * Tops up a box the player is holding from an output crate: only with the same product,
     * and only as many as fit.
     *
     * @return how many went into the box
     */
    public int collectInto(OutputSource source, Box held) {
        if (source.outputType() == null || !source.outputType().equals(held.type())) {
            return 0;
        }
        int taken = source.takeOutput(held.space());
        held.add(taken);
        return taken;
    }

    /** A new box holding items taken back out of a station (empty if count is 0). */
    public Optional<Box> boxOf(ItemType type, int count) {
        return count <= 0 ? Optional.empty() : Optional.of(new Box(boxIds.next(), type, count));
    }

    /** Machines can only be set to make products the player has unlocked (parts are always fine). */
    public boolean isRecipeAvailable(com.tinyfactory.core.data.Recipe recipe) {
        ItemType output = data.item(recipe.output());
        return output.category() != com.tinyfactory.core.data.ItemCategory.PRODUCT
                || progression.isUnlocked(output.id());
    }

    /** Ships a box of products. Returns the payout, or empty if it isn't a box of products. */
    public Optional<Shipping.Shipment> ship(Box box) {
        return Optional.ofNullable(shipping.ship(box));
    }

    // ---- listeners and getters ---------------------------------------------------------

    /** Called at the end of every day (also when the run is lost). */
    public void onDayEnd(Consumer<DaySummary> listener) {
        dayEndListeners.add(listener);
    }

    /** Called for every level reached. */
    public void onLevelUp(Consumer<LevelSpec> listener) {
        levelUpListeners.add(listener);
    }

    public Phase phase() {
        return phase;
    }

    public GameClock clock() {
        return clock;
    }

    public ContractBoard contracts() {
        return contracts;
    }

    public Progression progression() {
        return progression;
    }

    /** Today's special, or null on day 1. */
    public ItemType special() {
        return shipping.special();
    }

    public DaySummary lastSummary() {
        return lastSummary;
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
