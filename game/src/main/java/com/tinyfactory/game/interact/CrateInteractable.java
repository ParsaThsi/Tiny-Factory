package com.tinyfactory.game.interact;

import com.tinyfactory.core.GameSession;
import com.tinyfactory.core.logistics.Box;
import com.tinyfactory.core.sim.OutputSource;

import java.util.function.Consumer;

/**
 * An output crate. Press E to take its products as a box: with empty hands you get a new box,
 * an empty box you're holding gets swapped for a full one, and a box of the same product gets
 * topped up to 10.
 */
public final class CrateInteractable implements Interactable {

    private final OutputSource source;
    private final GameSession session;
    private final Consumer<Box> giveToPlayer;
    private final Consumer<String> toast;

    /** @param giveToPlayer puts a new box in the player's hands */
    public CrateInteractable(OutputSource source, GameSession session,
                             Consumer<Box> giveToPlayer, Consumer<String> toast) {
        this.source = source;
        this.session = session;
        this.giveToPlayer = giveToPlayer;
        this.toast = toast;
    }

    @Override
    public String prompt(Hands hands) {
        int count = source.outputCount();
        if (count == 0) {
            return "Output crate (empty)";
        }
        String name = source.outputType().name();
        if (hands.isEmpty() || hands.held().box().isEmpty()) {
            return "E  Take " + count + " " + name;
        }
        Box held = hands.held().box();
        if (held.type().equals(source.outputType()) && held.space() > 0) {
            return "E  Add " + Math.min(count, held.space()) + " " + name + " to your box";
        }
        return "Output crate: " + count + " " + name + "  (put your box down to take them)";
    }

    @Override
    public void interact(Hands hands) {
        if (source.outputCount() == 0) {
            return;
        }
        if (!hands.isEmpty() && !hands.held().box().isEmpty()) {
            int added = session.collectInto(source, hands.held().box());
            if (added > 0) {
                toast.accept("+" + added + " " + hands.held().box().type().name() + " in your box ("
                        + hands.held().box().count() + ")");
            }
            return;
        }
        if (!hands.isEmpty()) {
            hands.release(); // swap the empty box for a full one
        }
        session.collect(source).ifPresent(box -> {
            giveToPlayer.accept(box);
            toast.accept("Took " + box.count() + " " + box.type().name() + ". Bring them to the shipping area.");
        });
    }
}
