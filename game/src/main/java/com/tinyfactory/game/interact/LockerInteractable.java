package com.tinyfactory.game.interact;

import com.tinyfactory.core.logistics.Box;
import com.tinyfactory.core.logistics.Locker;

import java.util.function.Consumer;

/**
 * A storage locker in the world. Holding a box: E stores it. Empty hands: E opens the locker
 * to take a box back out.
 */
public final class LockerInteractable implements Interactable {

    private final Locker locker;
    private final Consumer<Locker> openMenu;
    private final Consumer<String> toast;

    public LockerInteractable(Locker locker, Consumer<Locker> openMenu, Consumer<String> toast) {
        this.locker = locker;
        this.openMenu = openMenu;
        this.toast = toast;
    }

    @Override
    public String prompt(Hands hands) {
        String fill = "  (" + locker.size() + "/" + Locker.CAPACITY + ")";
        if (hands.isEmpty()) {
            return "E  Open locker" + fill;
        }
        Box box = hands.held().box();
        if (box.isEmpty()) {
            return "Storage locker" + fill + "\nEmpty boxes go in the bin";
        }
        return locker.isFull() ? "Locker is full" + fill : "E  Store " + box.describe() + fill;
    }

    @Override
    public void interact(Hands hands) {
        if (hands.isEmpty()) {
            openMenu.accept(locker);
            return;
        }
        Box box = hands.held().box();
        if (locker.store(box)) {
            hands.release();
            toast.accept("Stored " + box.describe() + " in the locker");
        }
    }
}
