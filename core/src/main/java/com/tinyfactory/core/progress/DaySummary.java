package com.tinyfactory.core.progress;

import java.util.List;

/**
 * What happened on one day, for the end-of-day screen.
 *
 * @param income      money earned (shipping and contract rewards)
 * @param spending    money spent on orders
 * @param rent        rent charged this evening
 * @param balance     money after rent
 * @param unlocks     ids unlocked by level-ups today
 * @param daysInDebt  evenings in a row ending below $0
 * @param runLost     true if the factory was closed for debt
 */
public record DaySummary(int day, int income, int spending, int rent, int balance,
                         List<Contract> completed, List<Contract> failed, int xpGained,
                         int levelBefore, int levelAfter, List<String> unlocks,
                         int daysInDebt, boolean runLost) {

    public DaySummary {
        completed = List.copyOf(completed);
        failed = List.copyOf(failed);
        unlocks = List.copyOf(unlocks);
    }

    public int profit() {
        return income - spending - rent;
    }
}
