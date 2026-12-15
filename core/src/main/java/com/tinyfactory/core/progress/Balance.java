package com.tinyfactory.core.progress;

import com.tinyfactory.core.sim.Factory;

/** Tunable numbers for days, contracts and money, in one place for easy balancing. */
public final class Balance {

    /** A working day (08:00 to 18:00) lasts 10 real minutes. */
    public static final int DAY_TICKS = 10 * 60 * Factory.TICKS_PER_SECOND;
    public static final int CONTRACTS_PER_DAY = 3;
    /** Contract reward = quantity x base price x this. */
    public static final double CONTRACT_REWARD_MULTIPLIER = 1.5;
    /** The daily special earns this much extra (0.5 = +50%). */
    public static final double SPECIAL_BONUS = 0.5;
    /** Rent starts on day 2 at this amount and goes up by the same amount every few days. */
    public static final int RENT_STEP = 50;
    public static final int RENT_PERIOD_DAYS = 3;
    /** Ending this many days in a row with a negative balance loses the run. */
    public static final int DEBT_DAYS_TO_LOSE = 2;

    private Balance() {
    }

    /** Rent charged on the evening of the given day: day 1 free, $50 for days 2-4, $100 for 5-7... */
    public static int rentForDay(int day) {
        if (day <= 1) {
            return 0;
        }
        return RENT_STEP * (1 + (day - 2) / RENT_PERIOD_DAYS);
    }
}
