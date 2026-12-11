package com.tinyfactory.core.data;

/**
 * A machine you can buy and place, loaded from data/machines.json.
 *
 * @param speed 1.0 is normal; 2.0 runs recipes or moves items twice as fast
 */
public record MachineSpec(String id, String name, MachineKind kind, int tier, int price, float speed) {
}
