package com.tinyfactory.core.sim;

import com.tinyfactory.core.FactoryGrid;
import com.tinyfactory.core.data.GameData;

/** Shared helpers for simulation tests. */
final class SimTestSupport {

    static final GameData DATA = GameData.loadDefault();

    private SimTestSupport() {
    }

    static Factory newFactory() {
        return new Factory(DATA, new FactoryGrid(12, 8));
    }

    static <T extends Building> T place(Factory factory, String machineId, int x, int z,
                                        Direction facing, Class<T> type) {
        Building building = factory.place(machineId, new GridPos(x, z), facing)
                .orElseThrow(() -> new AssertionError("could not place " + machineId + " at " + x + "," + z));
        return type.cast(building);
    }

    static Item item(Factory factory, String itemId) {
        return factory.createItem(DATA.item(itemId));
    }

    /** Ticks until the condition holds and returns how many ticks it took, or fails after maxTicks. */
    static int ticksUntil(Factory factory, int maxTicks, java.util.function.BooleanSupplier condition) {
        for (int i = 1; i <= maxTicks; i++) {
            factory.tick();
            if (condition.getAsBoolean()) {
                return i;
            }
        }
        throw new AssertionError("condition not met within " + maxTicks + " ticks");
    }
}
