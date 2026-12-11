package com.tinyfactory.core.logistics;

/** The player's money, in whole dollars. */
public final class Wallet {

    private int balance;

    public Wallet(int startingBalance) {
        this.balance = startingBalance;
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
        return true;
    }

    public void earn(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("amount can't be negative: " + amount);
        }
        balance += amount;
    }
}
