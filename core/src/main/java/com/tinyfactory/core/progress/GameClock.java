package com.tinyfactory.core.progress;

/**
 * The in-game clock: which day it is and the time from 08:00 to 18:00.
 * It runs on simulation ticks, so a whole day can be played out in a unit test.
 */
public final class GameClock {

    public static final int START_MINUTE = 8 * 60;
    public static final int END_MINUTE = 18 * 60;

    private final int ticksPerDay;
    private int day = 1;
    private int tickOfDay;

    public GameClock(int ticksPerDay) {
        if (ticksPerDay <= 0) {
            throw new IllegalArgumentException("ticksPerDay must be positive");
        }
        this.ticksPerDay = ticksPerDay;
    }

    public void tick() {
        if (tickOfDay < ticksPerDay) {
            tickOfDay++;
        }
    }

    public boolean isDayOver() {
        return tickOfDay >= ticksPerDay;
    }

    public void nextDay() {
        day++;
        tickOfDay = 0;
    }

    public int day() {
        return day;
    }

    /** Minutes since midnight, from 480 (08:00) to 1080 (18:00). */
    public int minuteOfDay() {
        return START_MINUTE + (int) ((long) (END_MINUTE - START_MINUTE) * tickOfDay / ticksPerDay);
    }

    /** e.g. "13:05". */
    public String timeText() {
        int minute = minuteOfDay();
        return String.format("%02d:%02d", minute / 60, minute % 60);
    }

    /** 0 at 08:00, 1 at 18:00. */
    public float dayProgress() {
        return (float) tickOfDay / ticksPerDay;
    }
}
