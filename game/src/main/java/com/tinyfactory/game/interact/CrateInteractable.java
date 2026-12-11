package com.tinyfactory.game.interact;

import com.tinyfactory.core.GameSession;
import com.tinyfactory.core.logistics.Box;
import com.tinyfactory.core.sim.OutputSource;

import java.util.function.Consumer;

/** An output crate: press E with empty hands to take its products as a box. */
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
        if (source.outputCount() == 0) {
            return "Output crate (empty)";
        }
        String contents = source.outputCount() + " " + source.outputType().name();
        return hands.isEmpty()
                ? "E  Take " + contents
                : "Output crate: " + contents + "  (put your box down to take them)";
    }

    @Override
    public void interact(Hands hands) {
        if (!hands.isEmpty()) {
            return;
        }
        session.collect(source).ifPresent(box -> {
            giveToPlayer.accept(box);
            toast.accept("Took " + box.count() + " " + box.type().name() + ". Bring them to the shipping area.");
        });
    }
}
