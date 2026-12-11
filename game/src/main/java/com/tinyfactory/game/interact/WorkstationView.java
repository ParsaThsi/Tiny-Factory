package com.tinyfactory.game.interact;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial.CullHint;
import com.jme3.scene.shape.Box;
import com.tinyfactory.core.GameSession;
import com.tinyfactory.core.assembly.Workstation;
import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.data.Recipe;
import com.tinyfactory.game.CrateModel;
import com.tinyfactory.game.Materials;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The workstation in the 3D world: a two-tile workbench with a product screen on the left,
 * part trays along the back, an assembly spot in the middle and an output crate on the right.
 * Each of those three areas has its own E action.
 *
 * <p>Model space: the player stands on the +Z side; X runs along the bench.
 */
public final class WorkstationView {

    private static final float TOP_Y = 0.9f;
    private static final int MAX_TRAYS = 4;
    private static final float TRAY_FILL_MAX = 0.1f;
    private static final ColorRGBA STEEL = new ColorRGBA(0.55f, 0.58f, 0.62f, 1f);
    private static final ColorRGBA TOP = new ColorRGBA(0.80f, 0.66f, 0.45f, 1f);
    private static final ColorRGBA DARK = new ColorRGBA(0.15f, 0.16f, 0.18f, 1f);
    private static final ColorRGBA SCREEN = new ColorRGBA(0.35f, 0.65f, 0.95f, 1f);

    private final AssetManager assets;
    private final Workstation bench;
    private final GameData data;
    private final Node node = new Node("Workstation");
    private final CrateModel crate;
    private final List<Geometry> trayFills = new ArrayList<>();
    private final List<Node> trays = new ArrayList<>();
    private final List<Geometry> placedParts = new ArrayList<>();
    private final Geometry progressBar;

    private Recipe shownRecipe;
    private final int[] shownTrayCounts = new int[MAX_TRAYS];

    public WorkstationView(AssetManager assets, GameSession session, Workstation bench,
                           Interactables registry, Consumer<String> toast,
                           Consumer<com.tinyfactory.core.logistics.Box> giveToPlayer) {
        this.assets = assets;
        this.bench = bench;
        this.data = session.data();

        // Bench frame and top
        node.attachChild(part(0.95f, 0.03f, 0.42f, 0, TOP_Y - 0.03f, 0, TOP));
        for (float x : new float[] {-0.88f, 0.88f}) {
            for (float z : new float[] {-0.35f, 0.35f}) {
                node.attachChild(part(0.03f, (TOP_Y - 0.06f) / 2, 0.03f, x, (TOP_Y - 0.06f) / 2, z, STEEL));
            }
        }
        node.attachChild(part(0.92f, 0.02f, 0.38f, 0, 0.18f, 0, STEEL)); // lower shelf
        node.attachChild(part(0.95f, 0.25f, 0.02f, 0, TOP_Y + 0.25f, -0.42f, STEEL)); // back panel

        // Product screen on the left
        Node screen = new Node("ProductScreen");
        screen.attachChild(part(0.04f, 0.06f, 0.04f, 0, TOP_Y + 0.06f, 0, DARK));
        screen.attachChild(part(0.17f, 0.12f, 0.02f, 0, TOP_Y + 0.24f, 0, DARK));
        Geometry glass = new Geometry("Glass", new Box(0.15f, 0.1f, 0.004f));
        glass.setMaterial(Materials.unshaded(assets, SCREEN));
        glass.setLocalTranslation(0, TOP_Y + 0.24f, 0.022f);
        screen.attachChild(glass);
        screen.setLocalTranslation(-0.72f, 0, -0.22f);
        node.attachChild(screen);

        // Part trays along the back
        for (int i = 0; i < MAX_TRAYS; i++) {
            Node tray = new Node("Tray" + i);
            tray.attachChild(part(0.09f, 0.012f, 0.09f, 0, TOP_Y + 0.012f, 0, DARK));
            Material fillMat = Materials.lit(assets, ColorRGBA.White);
            Geometry fill = new Geometry("TrayFill", new Box(0.075f, 0.5f, 0.075f));
            fill.setMaterial(fillMat);
            tray.attachChild(fill);
            tray.setLocalTranslation(-0.4f + i * 0.24f, 0, -0.26f);
            node.attachChild(tray);
            trays.add(tray);
            trayFills.add(fill);
        }

        // Parts placed on the assembly spot: the main component plus up to 3 attachments
        float[][] spots = {{0, 0}, {-0.13f, 0}, {0.13f, 0}, {0, -0.12f}};
        for (float[] spot : spots) {
            Geometry placed = new Geometry("Placed", new Box(0.055f, 0.055f, 0.055f));
            placed.setMaterial(Materials.lit(assets, ColorRGBA.White));
            placed.setLocalTranslation(spot[0] - 0.05f, TOP_Y + 0.055f, spot[1] + 0.12f);
            placed.setCullHint(CullHint.Always);
            node.attachChild(placed);
            placedParts.add(placed);
        }
        progressBar = new Geometry("Progress", new Box(0.5f, 0.008f, 0.012f));
        progressBar.setMaterial(Materials.unshaded(assets, new ColorRGBA(0.3f, 0.9f, 0.4f, 1f)));
        node.attachChild(progressBar);

        // Output crate on the right
        crate = new CrateModel(assets);
        crate.node().setLocalTranslation(0.68f, TOP_Y, 0.1f);
        node.attachChild(crate.node());

        registry.register(node, new BenchInteractable(toast));
        registry.register(screen, new ScreenInteractable(toast));
        registry.register(crate.node(), new CrateInteractable(bench, session, giveToPlayer, toast));
    }

    private Geometry part(float hx, float hy, float hz, float x, float y, float z, ColorRGBA color) {
        Geometry geom = new Geometry("BenchPart", new Box(hx, hy, hz));
        geom.setMaterial(Materials.lit(assets, color));
        geom.setLocalTranslation(x, y, z);
        return geom;
    }

    public Node node() {
        return node;
    }

    /** Call each frame. */
    public void update() {
        List<String> steps = bench.steps();
        if (bench.recipe() != shownRecipe) {
            shownRecipe = bench.recipe();
            for (int i = 0; i < MAX_TRAYS; i++) {
                boolean used = i < steps.size();
                trays.get(i).setCullHint(used ? CullHint.Inherit : CullHint.Always);
                if (used) {
                    setColor(trayFills.get(i), data.item(steps.get(i)));
                    setColor(placedParts.get(i), data.item(steps.get(i)));
                }
                shownTrayCounts[i] = -1;
            }
        }

        for (int i = 0; i < steps.size(); i++) {
            int count = bench.trayCount(steps.get(i));
            if (count != shownTrayCounts[i]) {
                shownTrayCounts[i] = count;
                Geometry fill = trayFills.get(i);
                float height = TRAY_FILL_MAX * count / Workstation.TRAY_CAPACITY;
                fill.setCullHint(count == 0 ? CullHint.Always : CullHint.Inherit);
                fill.setLocalScale(1, Math.max(0.001f, height), 1);
                fill.setLocalTranslation(0, TOP_Y + 0.024f + height / 2, 0);
            }
        }

        // Finished steps show full size; the part being attached grows in.
        boolean working = bench.status() == Workstation.Status.WORKING;
        for (int i = 0; i < MAX_TRAYS; i++) {
            Geometry placed = placedParts.get(i);
            if (i < bench.stepsDone()) {
                placed.setCullHint(CullHint.Inherit);
                placed.setLocalScale(i == 0 ? 1.4f : 1f);
            } else if (i == bench.stepsDone() && working) {
                placed.setCullHint(CullHint.Inherit);
                placed.setLocalScale(Math.max(0.05f, bench.stepProgress()) * (i == 0 ? 1.4f : 1f));
            } else {
                placed.setCullHint(CullHint.Always);
            }
        }

        if (working) {
            float p = bench.stepProgress();
            progressBar.setCullHint(CullHint.Inherit);
            progressBar.setLocalScale(Math.max(0.01f, p) * 0.5f, 1, 1);
            progressBar.setLocalTranslation(-0.3f + p * 0.25f, TOP_Y + 0.01f, 0.38f);
        } else {
            progressBar.setCullHint(CullHint.Always);
        }

        crate.update(bench, Workstation.OUTPUT_CAPACITY);
    }

    private static void setColor(Geometry geom, ItemType type) {
        ColorRGBA color = Materials.hex(type.color());
        geom.getMaterial().setColor("Diffuse", color);
        geom.getMaterial().setColor("Ambient", color);
    }

    private String trayText() {
        return bench.steps().stream()
                .map(id -> data.item(id).name() + " " + bench.trayCount(id) + "/" + Workstation.TRAY_CAPACITY)
                .collect(Collectors.joining("    "));
    }

    /** The bench top: restock trays from a box, or do the next assembly step. */
    private final class BenchInteractable implements Interactable {

        private final Consumer<String> toast;

        BenchInteractable(Consumer<String> toast) {
            this.toast = toast;
        }

        @Override
        public String prompt(Hands hands) {
            String action = restockPrompt(hands);
            if (action == null) {
                action = assemblyPrompt();
            }
            return action + "\nWorkstation  -  " + bench.product().name()
                    + " (" + bench.stepsDone() + "/" + bench.steps().size() + " parts)\n" + trayText();
        }

        private String restockPrompt(Hands hands) {
            if (hands.isEmpty() || hands.held().box().isEmpty()) {
                return null;
            }
            com.tinyfactory.core.logistics.Box box = hands.held().box();
            int amount = box.unloadableInto(bench);
            if (amount > 0) {
                return "E  Restock " + box.type().name() + " tray (" + amount + ")";
            }
            if (bench.recipe().inputs().containsKey(box.type().id())) {
                return box.type().name() + " tray is full";
            }
            return bench.product().name() + " doesn't use " + box.type().name();
        }

        private String assemblyPrompt() {
            String part = bench.nextPart().name();
            return switch (bench.status()) {
                case READY -> (bench.stepsDone() == 0 ? "E  Place " : "E  Attach ") + part;
                case WORKING -> (bench.stepsDone() == 0 ? "Placing " : "Attaching ") + part + "...";
                case MISSING_PART -> "Out of " + part + ": restock the tray from a box";
                case OUTPUT_FULL -> "Output crate is full: take the products out";
            };
        }

        @Override
        public void interact(Hands hands) {
            if (restockPrompt(hands) != null) {
                com.tinyfactory.core.logistics.Box box = hands.held().box();
                int moved = box.unloadInto(bench);
                if (moved > 0) {
                    hands.held().refresh();
                    toast.accept("+" + moved + " " + box.type().name()
                            + (box.isEmpty() ? "  (box empty)" : "  (" + box.count() + " left in box)"));
                }
                return;
            }
            bench.startStep(); // the prompt already explains why if it can't start
        }
    }

    /** The little screen: switch which product to assemble. */
    private final class ScreenInteractable implements Interactable {

        private final Consumer<String> toast;

        ScreenInteractable(Consumer<String> toast) {
            this.toast = toast;
        }

        @Override
        public String prompt(Hands hands) {
            Recipe r = bench.recipe();
            String recipeText = bench.product().name() + " = " + bench.steps().stream()
                    .map(id -> data.item(id).name())
                    .collect(Collectors.joining(" + "));
            if (!bench.canChangeRecipe()) {
                return recipeText + "\nFinish this product and empty the crate to switch";
            }
            return "E  Switch product\n" + recipeText + "  (sells for $" + data.item(r.output()).price() + ")";
        }

        @Override
        public void interact(Hands hands) {
            if (bench.selectNextRecipe()) {
                toast.accept("Now making " + bench.product().name());
            }
        }
    }

    /** World placement helper: the bench's centre in world space. */
    public void place(Vector3f center) {
        node.setLocalTranslation(center);
    }
}
