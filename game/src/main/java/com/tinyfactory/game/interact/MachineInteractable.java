package com.tinyfactory.game.interact;

import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.logistics.Box;
import com.tinyfactory.core.sim.Building;
import com.tinyfactory.core.sim.MachineState;
import com.tinyfactory.core.sim.ProcessingMachine;
import com.tinyfactory.core.sim.Restockable;
import com.tinyfactory.core.sim.ShippingDock;

import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Looking at a machine shows what it makes and what it has in stock. Pressing E while holding
 * a box of something it uses unloads as much as fits.
 */
public final class MachineInteractable implements Interactable {

    private final Building building;
    private final GameData data;
    private final Consumer<String> toast;
    private final Consumer<ProcessingMachine> openMenu;

    /** @param openMenu opens the machine menu (choose product, unload parts) */
    public MachineInteractable(Building building, GameData data, Consumer<String> toast,
                               Consumer<ProcessingMachine> openMenu) {
        this.building = building;
        this.data = data;
        this.toast = toast;
        this.openMenu = openMenu;
    }

    private boolean opensMenu(Hands hands) {
        return building instanceof ProcessingMachine && (hands.isEmpty() || hands.held().box().isEmpty());
    }

    @Override
    public String prompt(Hands hands) {
        StringBuilder text = new StringBuilder();
        String action = restockAction(hands);
        if (action != null) {
            text.append(action).append('\n');
        } else if (opensMenu(hands)) {
            text.append("E  Machine menu  (change product, take parts out)\n");
        }
        text.append(building.spec().name());
        if (building instanceof ProcessingMachine machine && machine.recipe() != null) {
            text.append("  -  making ").append(data.item(machine.recipe().output()).name())
                    .append("  -  ").append(stateText(machine.state()))
                    .append('\n')
                    .append(machine.recipe().inputs().keySet().stream()
                            .map(id -> data.item(id).name() + " " + machine.inputCount(id) + "/"
                                    + ProcessingMachine.INPUT_CAPACITY)
                            .collect(Collectors.joining("    ")))
                    .append("    Crate ").append(machine.outputCount()).append('/')
                    .append(ProcessingMachine.OUTPUT_CAPACITY);
        } else if (building instanceof ShippingDock dock) {
            text.append("  -  shipped ").append(dock.totalShipped());
        }
        return text.toString();
    }

    private String restockAction(Hands hands) {
        if (hands.isEmpty() || !(building instanceof Restockable target)) {
            return null;
        }
        Box box = hands.held().box();
        if (box.isEmpty()) {
            return null;
        }
        int amount = box.unloadableInto(target);
        if (amount > 0) {
            return "E  Restock with " + box.type().name() + " (" + amount + ")";
        }
        return usesItem(box.type()) ? box.type().name() + " slot is full" : "Doesn't use " + box.type().name();
    }

    private boolean usesItem(ItemType type) {
        return building instanceof ProcessingMachine machine
                && machine.recipe() != null
                && machine.recipe().inputs().containsKey(type.id());
    }

    @Override
    public void interact(Hands hands) {
        if (opensMenu(hands)) {
            openMenu.accept((ProcessingMachine) building);
            return;
        }
        if (hands.isEmpty() || !(building instanceof Restockable target)) {
            return;
        }
        BoxEntity held = hands.held();
        int moved = held.box().unloadInto(target);
        if (moved > 0) {
            held.refresh();
            toast.accept("+" + moved + " " + held.box().type().name()
                    + (held.box().isEmpty() ? "  (box empty)" : "  (" + held.box().count() + " left in box)"));
        }
    }

    private static String stateText(MachineState state) {
        return switch (state) {
            case IDLE -> "waiting for parts";
            case WORKING -> "working";
            case BLOCKED -> "stopped: empty the output crate";
        };
    }
}
