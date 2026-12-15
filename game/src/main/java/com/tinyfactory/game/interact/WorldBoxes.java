package com.tinyfactory.game.interact;

import com.jme3.asset.AssetManager;
import com.jme3.scene.Node;
import com.tinyfactory.core.FactoryGrid;
import com.tinyfactory.core.Vec2;
import com.tinyfactory.core.data.ItemCategory;
import com.tinyfactory.core.logistics.Box;
import com.tinyfactory.game.WorldCoords;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * Boxes lying around the factory floor. New deliveries appear just inside the loading door;
 * boxes put down near each other stack up.
 */
public final class WorldBoxes {

    /** Boxes closer than this (in metres) count as one stack. */
    private static final float STACK_RADIUS = 0.35f;

    private final AssetManager assets;
    private final WorldCoords coords;
    private final Interactables registry;
    private final Node root = new Node("Boxes");
    private final List<BoxEntity> boxes = new ArrayList<>();
    private final List<Vec2> doorSlots = new ArrayList<>();
    /** Sets up packed equipment (e.g. a locker); returns false if there's no room. */
    private Predicate<BoxEntity> equipmentSetUp = e -> false;

    public WorldBoxes(AssetManager assets, FactoryGrid grid, WorldCoords coords, Interactables registry) {
        this.assets = assets;
        this.coords = coords;
        this.registry = registry;
        float doorZ = grid.depth() - 1.9f;
        float centerX = grid.width() / 2f;
        for (float dx : new float[] {-0.3f, 0.3f, -0.9f, 0.9f, -1.5f, 1.5f}) {
            doorSlots.add(new Vec2(centerX + dx, doorZ));
        }
    }

    public Node root() {
        return root;
    }

    /** Puts a newly delivered box on the shortest stack by the loading door. */
    public BoxEntity spawnDelivered(Box box) {
        BoxEntity entity = new BoxEntity(assets, box);
        Vec2 slot = doorSlots.stream()
                .min(Comparator.comparingInt(s -> countNear(s.x(), s.z())))
                .orElseThrow();
        place(entity, slot.x(), slot.z());
        return entity;
    }

    /** Sets a box down on the floor (or on top of boxes already there). */
    public void place(BoxEntity entity, float gridX, float gridZ) {
        int below = countNear(gridX, gridZ);
        entity.setGridPosition(gridX, gridZ);
        entity.node().setLocalRotation(com.jme3.math.Quaternion.IDENTITY);
        entity.node().setLocalTranslation(
                coords.gridToWorld(gridX, gridZ, below * BoxEntity.HEIGHT + BoxEntity.HALF_H));
        root.attachChild(entity.node());
        boxes.add(entity);
        registry.register(entity.node(), new Interactable() {
            @Override
            public String prompt(Hands hands) {
                String what = entity.box().describe();
                if (isEquipment(entity)) {
                    return "E  Set up " + entity.box().type().name();
                }
                return hands.isEmpty() ? "E  Pick up " + what : what;
            }

            @Override
            public void interact(Hands hands) {
                if (isEquipment(entity)) {
                    if (equipmentSetUp.test(entity)) {
                        take(entity); // the crate is used up
                    }
                } else if (hands.isEmpty()) {
                    take(entity);
                    hands.hold(entity);
                }
            }
        });
    }

    /**
     * What happens when the player presses E on a packed piece of equipment. Until the placement
     * system (M7), it is set up at a fixed free spot.
     */
    public void setEquipmentHandler(Predicate<BoxEntity> handler) {
        this.equipmentSetUp = handler;
    }

    private static boolean isEquipment(BoxEntity entity) {
        return entity.box().type().category() == ItemCategory.EQUIPMENT;
    }

    /** Removes a box from the floor; boxes stacked on it drop down. */
    private void take(BoxEntity entity) {
        boxes.remove(entity);
        registry.unregister(entity.node());
        entity.node().removeFromParent();
        settle(entity.gridX(), entity.gridZ());
    }

    private void settle(float gridX, float gridZ) {
        List<BoxEntity> stack = boxes.stream()
                .filter(b -> isNear(b, gridX, gridZ))
                .sorted(Comparator.comparingDouble(b -> b.node().getLocalTranslation().y))
                .toList();
        for (int i = 0; i < stack.size(); i++) {
            BoxEntity b = stack.get(i);
            b.node().setLocalTranslation(
                    coords.gridToWorld(b.gridX(), b.gridZ(), i * BoxEntity.HEIGHT + BoxEntity.HALF_H));
        }
    }

    private int countNear(float gridX, float gridZ) {
        return (int) boxes.stream().filter(b -> isNear(b, gridX, gridZ)).count();
    }

    private static boolean isNear(BoxEntity b, float gridX, float gridZ) {
        float dx = b.gridX() - gridX;
        float dz = b.gridZ() - gridZ;
        return dx * dx + dz * dz < STACK_RADIUS * STACK_RADIUS;
    }

    public int count() {
        return boxes.size();
    }
}
