package com.tinyfactory.core.sim;

import com.tinyfactory.core.data.MachineSpec;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Accepts any item from any side and ships it. Contracts and money hook in here in M4. */
public class ShippingDock extends Building {

    private final Map<String, Integer> shipped = new LinkedHashMap<>();

    ShippingDock(Factory factory, MachineSpec spec, GridPos pos, Direction facing) {
        super(factory, spec, pos, facing);
    }

    @Override
    public boolean accept(Item item, Direction fromSide) {
        shipped.merge(item.type().id(), 1, Integer::sum);
        factory.fireItemShipped(item, this);
        return true;
    }

    @Override
    protected void tick(long tick) {
        // Shipping happens instantly in accept().
    }

    public int shippedCount(String itemId) {
        return shipped.getOrDefault(itemId, 0);
    }

    public int totalShipped() {
        return shipped.values().stream().mapToInt(Integer::intValue).sum();
    }

    public Map<String, Integer> shipped() {
        return Collections.unmodifiableMap(shipped);
    }
}
