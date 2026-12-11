package com.tinyfactory.core.sim;

import com.tinyfactory.core.FactoryGrid;
import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.data.MachineKind;
import com.tinyfactory.core.data.MachineSpec;
import com.tinyfactory.core.data.Recipe;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The whole factory simulation: which buildings are where, and a fixed-rate clock that
 * advances them. It knows nothing about graphics; the game reads its state every frame.
 */
public class Factory {

    public static final int TICKS_PER_SECOND = 20;

    private final GameData data;
    private final FactoryGrid grid;
    /** Insertion order keeps the update order stable, so runs are repeatable. */
    private final Map<GridPos, Building> buildings = new LinkedHashMap<>();
    private final List<FactoryListener> listeners = new ArrayList<>();
    private long currentTick;
    private long nextItemId = 1;

    public Factory(GameData data, FactoryGrid grid) {
        this.data = data;
        this.grid = grid;
    }

    /**
     * Builds a machine on a free tile.
     *
     * @return the new building, or empty if the tile is outside the floor or taken
     */
    public Optional<Building> place(String machineId, GridPos pos, Direction facing) {
        MachineSpec spec = data.machine(machineId);
        if (!grid.isFree(pos.x(), pos.z())) {
            return Optional.empty();
        }
        Building building = create(spec, pos, facing);
        grid.place(pos.x(), pos.z(), spec.kind() != MachineKind.BELT);
        buildings.put(pos, building);
        listeners.forEach(l -> l.buildingPlaced(building));
        return Optional.of(building);
    }

    /** Removes the building on a tile. Items inside it are lost. */
    public boolean remove(GridPos pos) {
        Building removed = buildings.remove(pos);
        if (removed == null) {
            return false;
        }
        grid.remove(pos.x(), pos.z());
        listeners.forEach(l -> l.buildingRemoved(removed));
        return true;
    }

    /** Advances the simulation by one step (1/20 s). */
    public void tick() {
        currentTick++;
        for (Building building : List.copyOf(buildings.values())) {
            building.tick(currentTick);
        }
    }

    public void tick(int count) {
        for (int i = 0; i < count; i++) {
            tick();
        }
    }

    public Optional<Building> buildingAt(GridPos pos) {
        return Optional.ofNullable(buildings.get(pos));
    }

    public Collection<Building> buildings() {
        return Collections.unmodifiableCollection(buildings.values());
    }

    public long currentTick() {
        return currentTick;
    }

    public GameData data() {
        return data;
    }

    public FactoryGrid grid() {
        return grid;
    }

    public void addListener(FactoryListener listener) {
        listeners.add(listener);
    }

    Item createItem(ItemType type) {
        return new Item(nextItemId++, type);
    }

    void fireItemShipped(Item item, ShippingDock dock) {
        listeners.forEach(l -> l.itemShipped(item, dock));
    }

    private Building create(MachineSpec spec, GridPos pos, Direction facing) {
        return switch (spec.kind()) {
            case BELT -> new ConveyorBelt(this, spec, pos, facing);
            case HOPPER -> new InputHopper(this, spec, pos, facing);
            case DOCK -> new ShippingDock(this, spec, pos, facing);
            case PROCESSOR -> {
                List<Recipe> recipes = data.recipesFor(spec.id());
                yield new ProcessingMachine(this, spec, pos, facing, recipes.isEmpty() ? null : recipes.get(0));
            }
        };
    }
}
