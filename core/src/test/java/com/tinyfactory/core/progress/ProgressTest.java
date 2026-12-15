package com.tinyfactory.core.progress;

import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.data.LevelSpec;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProgressTest {

    private static final GameData DATA = GameData.loadDefault();
    private static final ItemType STAND = DATA.item("phone_stand");
    private static final ItemType REMOTE = DATA.item("remote_control");

    @Test
    void clockRunsFromEightToSix() {
        GameClock clock = new GameClock(600);
        assertEquals("08:00", clock.timeText());
        for (int i = 0; i < 300; i++) {
            clock.tick();
        }
        assertEquals("13:00", clock.timeText());
        assertFalse(clock.isDayOver());
        for (int i = 0; i < 400; i++) {
            clock.tick(); // stops at the end
        }
        assertEquals("18:00", clock.timeText());
        assertTrue(clock.isDayOver());

        clock.nextDay();
        assertEquals(2, clock.day());
        assertEquals("08:00", clock.timeText());
    }

    @Test
    void aDayIsTenRealMinutes() {
        assertEquals(10 * 60 * 20, Balance.DAY_TICKS);
    }

    @Test
    void rentRisesEveryThreeDaysAfterAFreeFirstDay() {
        assertEquals(0, Balance.rentForDay(1));
        assertEquals(50, Balance.rentForDay(2));
        assertEquals(50, Balance.rentForDay(4));
        assertEquals(100, Balance.rentForDay(5));
        assertEquals(100, Balance.rentForDay(7));
        assertEquals(150, Balance.rentForDay(8));
    }

    @Test
    void levelsUnlockProductsAndMachines() {
        Progression p = new Progression(DATA);
        assertEquals(1, p.level());
        assertTrue(p.isUnlocked("phone_stand"));
        assertFalse(p.isUnlocked("desk_fan"));
        assertEquals(List.of(STAND, REMOTE), p.unlockedProducts());
        assertEquals(100, p.xpForNextLevel());

        assertTrue(p.addXp(99).isEmpty());
        List<LevelSpec> reached = p.addXp(1);
        assertEquals(1, reached.size());
        assertEquals(List.of("desk_fan", "assembler_t1"), reached.get(0).unlocks());
        assertTrue(p.isUnlocked("desk_fan"));
        assertTrue(p.isUnlocked("phone_stand"), "earlier unlocks stay");

        assertEquals(4, p.addXp(1000).size(), "one big gain can jump from level 2 to the top (6)");
        assertEquals(6, p.level());
        assertEquals(-1, p.xpForNextLevel());
    }

    @Test
    void contractsFollowTheRewardFormula() {
        ContractBoard board = new ContractBoard(7);
        board.newDay(List.of(STAND), 1, null);
        assertEquals(Balance.CONTRACTS_PER_DAY, board.contracts().size());
        for (Contract c : board.contracts()) {
            assertTrue(c.quantity() >= 6 && c.quantity() <= 10, "phone stands come in 6-10 at level 1");
            assertEquals(ContractBoard.roundTo5(c.quantity() * 15 * 1.5), c.reward());
            assertEquals(c.quantity() * 3, c.xp());
            assertEquals(Contract.State.OFFERED, c.state());
        }
    }

    @Test
    void specialContractsPayFiftyPercentMore() {
        ContractBoard normal = new ContractBoard(7);
        ContractBoard special = new ContractBoard(7);
        normal.newDay(List.of(STAND), 1, null);
        special.newDay(List.of(STAND), 1, STAND);
        Contract a = normal.contracts().get(0);
        Contract b = special.contracts().get(0);
        assertEquals(a.quantity(), b.quantity(), "same seed, same quantity");
        assertEquals(ContractBoard.roundTo5(a.quantity() * 15 * 1.5 * 1.5), b.reward());
    }

    @Test
    void shipmentsFillTheOldestAcceptedContractFirst() {
        ContractBoard board = new ContractBoard(1);
        board.newDay(List.of(STAND), 1, null);
        Contract first = board.contracts().get(0);
        Contract second = board.contracts().get(1);
        Contract ignored = board.contracts().get(2);
        assertTrue(board.accept(first));
        assertTrue(board.accept(second));
        assertFalse(board.accept(first), "already accepted");

        List<Contract> done = board.recordShipment(STAND, first.quantity() + 1);
        assertEquals(List.of(first), done);
        assertEquals(Contract.State.COMPLETED, first.state());
        assertEquals(1, second.delivered(), "the extra one goes to the next contract");
        assertEquals(0, ignored.delivered(), "offers that weren't accepted don't count");

        assertEquals(List.of(second), board.endDay());
        assertEquals(Contract.State.FAILED, second.state());
        assertEquals(Contract.State.OFFERED, ignored.state());
    }

    @Test
    void otherProductsDoNotCount() {
        ContractBoard board = new ContractBoard(1);
        board.newDay(List.of(STAND), 1, null);
        board.accept(board.contracts().get(0));
        assertTrue(board.recordShipment(REMOTE, 50).isEmpty());
        assertEquals(0, board.contracts().get(0).delivered());
    }
}
