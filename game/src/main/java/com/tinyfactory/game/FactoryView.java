package com.tinyfactory.game;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.sim.Building;
import com.tinyfactory.core.sim.ConveyorBelt;
import com.tinyfactory.core.sim.Direction;
import com.tinyfactory.core.sim.Factory;
import com.tinyfactory.core.sim.FactoryListener;
import com.tinyfactory.core.sim.GridPos;
import com.tinyfactory.core.sim.MachineState;
import com.tinyfactory.core.sim.OutputSource;
import com.tinyfactory.core.sim.ProcessingMachine;
import com.tinyfactory.game.interact.Interactable;
import com.tinyfactory.game.interact.Interactables;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.Function;

/**
 * Draws the simulation. It listens for buildings being placed or removed, and after every
 * simulation tick records where each item on a belt is. Each frame it blends between the
 * previous and current tick positions, so items glide smoothly even though the simulation
 * only runs 20 times a second.
 */
public class FactoryView implements FactoryListener {

    private static final float BELT_TOP = 0.08f;
    private static final float ITEM_HALF = 0.12f;

    private static final ColorRGBA BELT_SURFACE = new ColorRGBA(0.18f, 0.19f, 0.21f, 1f);
    private static final ColorRGBA BELT_RAIL = new ColorRGBA(0.50f, 0.52f, 0.55f, 1f);
    private static final ColorRGBA BELT_ARROW = new ColorRGBA(0.80f, 0.82f, 0.85f, 1f);
    private static final ColorRGBA HOPPER = new ColorRGBA(0.20f, 0.45f, 0.85f, 1f);
    private static final ColorRGBA DOCK = new ColorRGBA(0.20f, 0.65f, 0.35f, 1f);
    private static final ColorRGBA SLOT = new ColorRGBA(0.10f, 0.10f, 0.12f, 1f);
    private static final Map<String, ColorRGBA> MACHINE_COLORS = Map.of(
            "printer", new ColorRGBA(0.93f, 0.49f, 0.16f, 1f),
            "press", new ColorRGBA(0.50f, 0.56f, 0.64f, 1f),
            "assembler_t1", new ColorRGBA(0.52f, 0.36f, 0.78f, 1f),
            "assembler_t2", new ColorRGBA(0.85f, 0.25f, 0.45f, 1f));
    private static final Map<MachineState, ColorRGBA> LIGHT_COLORS = Map.of(
            MachineState.IDLE, new ColorRGBA(1.00f, 0.75f, 0.10f, 1f),
            MachineState.WORKING, new ColorRGBA(0.20f, 0.90f, 0.30f, 1f),
            MachineState.BLOCKED, new ColorRGBA(0.95f, 0.20f, 0.20f, 1f));

    private final AssetManager assets;
    private final Factory factory;
    private final WorldCoords coords;
    private final Node root = new Node("Factory");

    private final Map<GridPos, BuildingVisual> buildings = new HashMap<>();
    private final Map<Long, ItemVisual> items = new HashMap<>();
    private final Map<String, Material> itemMaterials = new HashMap<>();
    private final Box itemMesh = new Box(ITEM_HALF, ITEM_HALF, ITEM_HALF);
    private long captureCount;

    private final Interactables interactables;
    private final Function<Building, Interactable> interactableFor;
    private final Function<OutputSource, Interactable> crateFor;

    /**
     * @param interactables   where machine models get registered so the player can aim at them
     * @param interactableFor decides what pressing E on a machine does
     * @param crateFor        decides what pressing E on a machine's output crate does
     */
    public FactoryView(AssetManager assets, Factory factory, WorldCoords coords,
                       Interactables interactables, Function<Building, Interactable> interactableFor,
                       Function<OutputSource, Interactable> crateFor) {
        this.assets = assets;
        this.factory = factory;
        this.coords = coords;
        this.interactables = interactables;
        this.interactableFor = interactableFor;
        this.crateFor = crateFor;
    }

    public Node root() {
        return root;
    }

    // ---- building visuals -------------------------------------------------------------

    @Override
    public void buildingPlaced(Building building) {
        BuildingVisual visual = switch (building.spec().kind()) {
            case BELT -> beltVisual();
            case HOPPER -> hopperVisual();
            case PROCESSOR -> processorVisual(building.spec().id());
            case DOCK -> dockVisual();
        };
        visual.node.setLocalTranslation(coords.tileCenter(building.pos().x(), building.pos().z(), 0));
        visual.node.setLocalRotation(new Quaternion().fromAngleAxis(yawOf(building.facing()), Vector3f.UNIT_Y));
        visual.building = building;
        root.attachChild(visual.node);
        buildings.put(building.pos(), visual);
        interactables.register(visual.node, interactableFor.apply(building));
        if (visual.crate != null && building instanceof OutputSource source) {
            // The crate is a child of the machine, so aiming at it finds this one first.
            interactables.register(visual.crate.node(), crateFor.apply(source));
        }
    }

    @Override
    public void buildingRemoved(Building building) {
        BuildingVisual visual = buildings.remove(building.pos());
        if (visual != null) {
            visual.node.removeFromParent();
            interactables.unregister(visual.node);
            if (visual.crate != null) {
                interactables.unregister(visual.crate.node());
            }
        }
    }

    /** Model space faces +Z; this turns it to face the building's direction. */
    private static float yawOf(Direction d) {
        return FastMath.atan2(d.dx(), d.dz());
    }

    private BuildingVisual beltVisual() {
        Node node = new Node("Belt");
        node.attachChild(box(0.48f, 0.04f, 0.48f, 0, 0.04f, 0, BELT_SURFACE));
        node.attachChild(box(0.03f, 0.06f, 0.48f, -0.47f, 0.06f, 0, BELT_RAIL));
        node.attachChild(box(0.03f, 0.06f, 0.48f, 0.47f, 0.06f, 0, BELT_RAIL));
        // A chevron pointing the way the belt moves
        Geometry left = box(0.025f, 0.005f, 0.106f, -0.075f, BELT_TOP + 0.005f, 0.045f, BELT_ARROW);
        left.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.QUARTER_PI, Vector3f.UNIT_Y));
        Geometry right = box(0.025f, 0.005f, 0.106f, 0.075f, BELT_TOP + 0.005f, 0.045f, BELT_ARROW);
        right.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.QUARTER_PI, Vector3f.UNIT_Y));
        node.attachChild(left);
        node.attachChild(right);
        return new BuildingVisual(node, null);
    }

    private BuildingVisual hopperVisual() {
        Node node = new Node("Hopper");
        node.attachChild(box(0.42f, 0.45f, 0.42f, 0, 0.45f, 0, HOPPER));
        node.attachChild(box(0.47f, 0.05f, 0.47f, 0, 0.92f, 0, HOPPER.mult(0.7f)));
        node.attachChild(box(0.18f, 0.08f, 0.03f, 0, 0.15f, 0.43f, SLOT));
        return withStatusLight(node, 1.02f);
    }

    private BuildingVisual processorVisual(String machineId) {
        Node node = new Node("Machine-" + machineId);
        ColorRGBA color = MACHINE_COLORS.getOrDefault(machineId, ColorRGBA.LightGray);
        // The body fills the back of the tile; the output crate sits on the floor in front.
        node.attachChild(box(0.44f, 0.5f, 0.27f, 0, 0.5f, -0.17f, color));
        node.attachChild(box(0.18f, 0.06f, 0.03f, 0, 0.2f, 0.11f, SLOT)); // output chute
        BuildingVisual visual = withStatusLight(node, 1.04f);
        visual.crate = new CrateModel(assets);
        visual.crate.node().setLocalTranslation(0, 0, 0.3f);
        node.attachChild(visual.crate.node());
        return visual;
    }

    private BuildingVisual dockVisual() {
        Node node = new Node("Dock");
        node.attachChild(box(0.46f, 0.25f, 0.46f, 0, 0.25f, 0, DOCK));
        node.attachChild(box(0.46f, 0.01f, 0.08f, 0, 0.51f, 0, FactoryScene.SAFETY_YELLOW));
        return new BuildingVisual(node, null);
    }

    private BuildingVisual withStatusLight(Node node, float y) {
        Material lightMat = Materials.unshaded(assets, LIGHT_COLORS.get(MachineState.IDLE));
        Geometry light = new Geometry("StatusLight", new Box(0.07f, 0.04f, 0.07f));
        light.setMaterial(lightMat);
        light.setLocalTranslation(0, y, -0.1f);
        node.attachChild(light);
        return new BuildingVisual(node, lightMat);
    }

    private Geometry box(float hx, float hy, float hz, float x, float y, float z, ColorRGBA color) {
        Geometry geom = new Geometry("Part", new Box(hx, hy, hz));
        geom.setMaterial(Materials.lit(assets, color));
        geom.setLocalTranslation(x, y, z);
        return geom;
    }

    // ---- items ------------------------------------------------------------------------

    /** Call right after each {@link Factory#tick()} to record where every visible item now is. */
    public void captureTick() {
        captureCount++;
        for (Building building : factory.buildings()) {
            if (!(building instanceof ConveyorBelt belt)) {
                continue;
            }
            for (ConveyorBelt.BeltItem beltItem : belt.items()) {
                Vector3f pos = positionOnBelt(belt, beltItem);
                ItemVisual visual = items.get(beltItem.item().id());
                if (visual == null) {
                    visual = new ItemVisual(createItemGeometry(beltItem.item().type()), pos);
                    root.attachChild(visual.geometry);
                    items.put(beltItem.item().id(), visual);
                } else {
                    visual.previous.set(visual.current);
                    visual.current.set(pos);
                }
                visual.lastSeen = captureCount;
            }
        }
        // Items that left the belts (went into a machine or got shipped) disappear.
        Iterator<ItemVisual> it = items.values().iterator();
        while (it.hasNext()) {
            ItemVisual visual = it.next();
            if (visual.lastSeen != captureCount) {
                visual.geometry.removeFromParent();
                it.remove();
            }
        }
    }

    private Vector3f positionOnBelt(ConveyorBelt belt, ConveyorBelt.BeltItem beltItem) {
        float along = (float) beltItem.progressTicks() / belt.ticksPerTile() - 0.5f;
        Direction d = belt.facing();
        Vector3f center = coords.tileCenter(belt.pos().x(), belt.pos().z(), BELT_TOP + ITEM_HALF);
        return center.addLocal(d.dx() * along, 0, d.dz() * along);
    }

    private Geometry createItemGeometry(ItemType type) {
        Geometry geom = new Geometry("Item-" + type.id(), itemMesh);
        geom.setMaterial(itemMaterials.computeIfAbsent(type.id(),
                id -> Materials.lit(assets, Materials.hex(type.color()))));
        return geom;
    }

    /**
     * Updates the scene for this frame.
     *
     * @param alpha how far we are between the last tick and the next one (0..1)
     */
    public void render(float alpha) {
        for (ItemVisual visual : items.values()) {
            visual.geometry.setLocalTranslation(
                    visual.scratch.interpolateLocal(visual.previous, visual.current, alpha));
        }
        for (BuildingVisual visual : buildings.values()) {
            if (visual.lightMaterial != null) {
                MachineState state = visual.building.state();
                if (state != visual.shownState) {
                    visual.lightMaterial.setColor("Color", LIGHT_COLORS.get(state));
                    visual.shownState = state;
                }
            }
            if (visual.crate != null && visual.building instanceof OutputSource source) {
                visual.crate.update(source, ProcessingMachine.OUTPUT_CAPACITY);
            }
        }
    }

    private static final class BuildingVisual {
        final Node node;
        final Material lightMaterial;
        Building building;
        CrateModel crate;
        MachineState shownState = MachineState.IDLE;

        BuildingVisual(Node node, Material lightMaterial) {
            this.node = node;
            this.lightMaterial = lightMaterial;
        }
    }

    private static final class ItemVisual {
        final Geometry geometry;
        final Vector3f previous;
        final Vector3f current;
        final Vector3f scratch = new Vector3f();
        long lastSeen;

        ItemVisual(Geometry geometry, Vector3f start) {
            this.geometry = geometry;
            this.previous = start.clone();
            this.current = start.clone();
            geometry.setLocalTranslation(start);
        }
    }
}
