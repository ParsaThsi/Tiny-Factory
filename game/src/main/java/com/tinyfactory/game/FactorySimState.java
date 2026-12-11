package com.tinyfactory.game;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.tinyfactory.core.GameSession;
import com.tinyfactory.core.sim.Factory;

/**
 * Runs the game session at a fixed 20 ticks per second, whatever the frame rate.
 *
 * <p>Each frame adds the frame time to an accumulator and runs as many whole ticks as fit.
 * The leftover fraction tells the view how far to blend between the last two ticks.
 */
public class FactorySimState extends BaseAppState {

    private static final float STEP = 1f / Factory.TICKS_PER_SECOND;
    /** After a long freeze, skip ahead instead of running hundreds of ticks in one frame. */
    private static final int MAX_STEPS_PER_FRAME = 5;

    private final GameSession session;
    private final FactoryView view;
    private float accumulator;

    public FactorySimState(GameSession session, FactoryView view) {
        this.session = session;
        this.view = view;
    }

    @Override
    public void update(float tpf) {
        accumulator += tpf;
        int steps = 0;
        while (accumulator >= STEP && steps < MAX_STEPS_PER_FRAME) {
            session.tick();
            view.captureTick();
            accumulator -= STEP;
            steps++;
        }
        if (steps == MAX_STEPS_PER_FRAME) {
            accumulator = 0f;
        }
        view.render(accumulator / STEP);
    }

    @Override
    protected void initialize(Application app) {
    }

    @Override
    protected void cleanup(Application app) {
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
