package com.tinyfactory.core.logistics;

/** The player's money, in whole dollars. */
public final class Wallet {

    private int balance;
    private int earnedToday;
    private int spentToday;

    public Wallet(int startingBalance) {
        this.balance = startingBalance;
    }

    /** Takes money even if that leaves the balance below zero (used for rent). */
    public void charge(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("amount can't be negative: " + amount);
        }
        balance -= amount;
    }

    public int earnedToday() {
        return earnedToday;
    }

    public int spentToday() {
        return spentToday;
    }

    /** Starts counting a new day's income and spending from zero. */
    public void resetDayTotals() {
        earnedToday = 0;
        spentToday = 0;
    }

    public int balance() {
        return balance;
    }

    /** Spends the amount if there's enough money. Returns false (and spends nothing) otherwise. */
    public boolean trySpend(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("amount can't be negative: " + amount);
        }
        if (amount > balance) {
            return false;
        }
        balance -= amount;
        spentToday += amount;
        return true;
    }

    public void earn(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("amount can't be negative: " + amount);
        }
        balance += amount;
        earnedToday += amount;
    }
}
