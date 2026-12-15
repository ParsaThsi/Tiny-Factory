package com.tinyfactory.core;

import com.tinyfactory.core.assembly.Workstation;
import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.logistics.Box;
import com.tinyfactory.core.logistics.Cart;
import com.tinyfactory.core.progress.Balance;
import com.tinyfactory.core.progress.Contract;
import com.tinyfactory.core.progress.DaySummary;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DayCycleTest {

    private static final GameData DATA = GameData.loadDefault();

    private static GameSession newSession() {
        return new GameSession(DATA, new FactoryGrid(6, 6), 1234);
    }

    private static void runDay(GameSession session) {
        for (int i = 0; i < Balance.DAY_TICKS; i++) {
            session.tick();
        }
    }

    /** Ships products straight from a made-up box, as if the player made them. */
    private static void ship(GameSession session, String productId, int count) {
        session.ship(new Box(999, DATA.item(productId), count)).orElseThrow();
    }

    @Test
    void dayEndsAtSixWithASummaryAndPausesTheGame() {
        GameSession session = newSession();
        List<DaySummary> summaries = new ArrayList<>();
        session.onDayEnd(summaries::add);

        for (int i = 0; i < Balance.DAY_TICKS - 1; i++) {
            session.tick();
        }
        assertEquals(GameSession.Phase.WORKING, session.phase());
        session.tick();
        assertEquals(GameSession.Phase.DAY_OVER, session.phase());
        assertEquals("18:00", session.clock().timeText());
        assertEquals(1, summaries.size());
        assertEquals(1, summaries.get(0).day());
        assertEquals(0, summaries.get(0).rent(), "day 1 is rent-free");

        long tickBefore = session.factory().currentTick();
        session.tick();
        assertEquals(tickBefore, session.factory().currentTick(), "nothing runs during the summary");

        assertTrue(session.startNextDay());
        assertEquals(2, session.clock().day());
        assertEquals("08:00", session.clock().timeText());
        assertEquals(GameSession.Phase.WORKING, session.phase());
    }

    @Test
    void clockingOutEndsTheDayEarly() {
        GameSession session = newSession();
        session.tick();
        session.clockOut();
        assertEquals(GameSession.Phase.DAY_OVER, session.phase());
        assertNotNull(session.lastSummary());
    }

    @Test
    void completingAContractPaysItsRewardOnTopAndGivesXp() {
        GameSession session = newSession();
        Contract contract = session.contracts().contracts().get(0);
        assertTrue(session.acceptContract(contract));
        int before = session.wallet().balance();

        ItemType product = contract.product();
        ship(session, product.id(), contract.quantity());

        int sales = product.price() * contract.quantity();
        assertEquals(before + sales + contract.reward(), session.wallet().balance());
        assertEquals(contract.xp(), session.progression().xp());

        session.clockOut();
        DaySummary summary = session.lastSummary();
        assertEquals(List.of(contract), summary.completed());
        assertEquals(contract.xp(), summary.xpGained());
        assertEquals(sales + contract.reward(), summary.income());
    }

    @Test
    void unfinishedContractsFailAndPayNothing() {
        GameSession session = newSession();
        Contract contract = session.contracts().contracts().get(0);
        session.acceptContract(contract);
        ship(session, contract.product().id(), contract.quantity() - 1);
        session.clockOut();
        assertEquals(List.of(contract), session.lastSummary().failed());
        assertEquals(0, session.progression().xp());
    }

    @Test
    void reachingLevelTwoUnlocksTheDeskFanAtTheBench() {
        GameSession session = newSession();
        Workstation bench = session.addWorkstation();
        List<String> unlocked = new ArrayList<>();
        session.onLevelUp(level -> unlocked.addAll(level.unlocks()));

        // Level 1: phone stand <-> remote only
        assertTrue(bench.selectNextRecipe());
        assertEquals("remote_control", bench.product().id());
        assertTrue(bench.selectNextRecipe());
        assertEquals("phone_stand", bench.product().id(), "the desk fan is skipped while locked");

        // Fill contracts until level 2 (100 XP)
        while (session.progression().level() < 2) {
            for (Contract c : session.contracts().contracts()) {
                session.acceptContract(c);
                ship(session, c.product().id(), c.remaining());
            }
            if (session.progression().level() < 2) {
                session.clockOut();
                session.startNextDay();
            }
        }
        assertTrue(unlocked.contains("desk_fan"));
        assertTrue(unlocked.contains("assembler_t1"));
        bench.selectNextRecipe();
        bench.selectNextRecipe();
        assertEquals("desk_fan", bench.product().id());
    }

    @Test
    void rentIsChargedFromDayTwo() {
        GameSession session = newSession();
        runDay(session);
        session.startNextDay();
        int before = session.wallet().balance();
        runDay(session);
        assertEquals(50, session.lastSummary().rent());
        assertEquals(before - 50, session.wallet().balance());
    }

    @Test
    void twoDaysInDebtLosesTheRun() {
        GameSession session = newSession();
        spendEverything(session);
        assertEquals(0, session.wallet().balance());

        session.clockOut();                // day 1: no rent, balance 0
        assertFalse(session.lastSummary().runLost());
        session.startNextDay();
        session.clockOut();                // day 2: rent $50 -> -50, first day in debt
        assertEquals(-50, session.wallet().balance());
        assertEquals(1, session.lastSummary().daysInDebt());
        assertFalse(session.lastSummary().runLost());
        session.startNextDay();
        session.clockOut();                // day 3: still in debt -> closed
        assertTrue(session.lastSummary().runLost());
        assertEquals(GameSession.Phase.RUN_LOST, session.phase());
        assertFalse(session.startNextDay());
    }

    @Test
    void gettingOutOfDebtResetsTheCount() {
        GameSession session = newSession();
        spendEverything(session);
        session.clockOut();
        session.startNextDay();
        session.clockOut();                      // -50, one day in debt
        session.startNextDay();
        ship(session, "remote_control", 5);      // +$175 (or more if it's the special)
        session.clockOut();
        assertEquals(0, session.lastSummary().daysInDebt());
        assertFalse(session.lastSummary().runLost());
    }

    /** Spends all $300: 30 plastic casings ($180) + 12 circuit boards ($120). */
    private static void spendEverything(GameSession session) {
        Cart cart = new Cart();
        cart.add(DATA.item("plastic_casing"), 30);
        cart.add(DATA.item("circuit_board"), 12);
        assertEquals(com.tinyfactory.core.logistics.Supplier.CheckoutResult.ORDERED, session.checkout(cart));
    }

    @Test
    void theShopOnlySellsPartsForUnlockedProducts() {
        GameSession session = newSession();
        assertTrue(session.progression().canBuy(DATA.item("hinge")), "phone stand part");
        assertTrue(session.progression().canBuy(DATA.item("battery")), "remote control part");
        assertTrue(session.progression().canBuy(DATA.item("storage_locker")));
        assertFalse(session.progression().canBuy(DATA.item("motor")), "only desk fans use motors at first");
        assertEquals(2, session.progression().levelToBuy(DATA.item("motor")));
        assertEquals(3, session.progression().levelToBuy(DATA.item("led")));
        assertFalse(session.progression().canBuy(DATA.item("phone_stand")), "products are never sold");

        Cart cart = new Cart();
        cart.add(DATA.item("motor"));
        assertEquals(com.tinyfactory.core.logistics.Supplier.CheckoutResult.LOCKED, session.checkout(cart));
        assertEquals(GameSession.STARTING_MONEY, session.wallet().balance());
    }

    @Test
    void cannotBuyWhileInDebt() {
        GameSession session = newSession();
        session.wallet().charge(400);
        Cart cart = new Cart();
        cart.add(DATA.item("rubber_pad"));
        assertEquals(com.tinyfactory.core.logistics.Supplier.CheckoutResult.NOT_ENOUGH_MONEY, session.checkout(cart));
    }

    @Test
    void lateOrdersArriveNextMorning() {
        GameSession session = newSession();
        List<Box> arrived = new ArrayList<>();
        session.supplier().onDelivery(arrived::add);
        session.order("hinge");
        session.clockOut();
        assertTrue(arrived.isEmpty());
        session.startNextDay();
        assertEquals(1, arrived.size());
    }

    @Test
    void theDailySpecialStartsOnDayTwoAndSellsForMore() {
        GameSession session = newSession();
        assertNull(session.special(), "no special on day 1");
        session.clockOut();
        session.startNextDay();
        ItemType special = session.special();
        assertNotNull(special);
        assertTrue(session.progression().isUnlocked(special.id()));

        int before = session.wallet().balance();
        ship(session, special.id(), 2);
        assertEquals(before + Math.round(special.price() * 2 * 1.5f), session.wallet().balance());
    }

    @Test
    void sameSeedSameDays() {
        GameSession a = newSession();
        GameSession b = newSession();
        for (int i = 0; i < Balance.CONTRACTS_PER_DAY; i++) {
            Contract ca = a.contracts().contracts().get(i);
            Contract cb = b.contracts().contracts().get(i);
            assertEquals(ca.product(), cb.product());
            assertEquals(ca.quantity(), cb.quantity());
        }
    }
}
