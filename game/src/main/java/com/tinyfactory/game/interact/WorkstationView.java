package com.tinyfactory.game.interact;

import com.jme3.asset.AssetManager;
import com.jme3.collision.CollisionResults;
import com.jme3.material.Material;
import com.jme3.material.RenderState.BlendMode;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Ray;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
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
 * part trays along the back, a work mat in the middle and an output crate on the right.
 *
 * <p>From the factory floor, E on the bench restocks a tray (holding a box) or steps up to the
 * bench ({@link BenchModeState}), where parts are dragged with the mouse. This class draws the
 * bench and tells the bench mode what the mouse is pointing at.
 *
 * <p>Model space: the player stands on the +Z side; X runs along the bench.
 */
public final class WorkstationView {

    public static final float TOP_Y = 0.9f;
    private static final int MAX_PARTS = 4;
    private static final float TRAY_FILL_MAX = 0.1f;
    private static final float MAIN_HALF = 0.07f;
    private static final float ATTACH_HALF = 0.045f;
    /** Where the main component sits (the middle of the mat), in model space. */
    private static final Vector3f MAT_CENTER = new Vector3f(-0.05f, TOP_Y, 0.1f);
    /** Where each attachment goes, relative to the main component. */
    private static final Vector3f[] SLOT_OFFSETS = {
            new Vector3f(-0.13f, 0, 0), new Vector3f(0.13f, 0, 0), new Vector3f(0, 0, -0.12f)
    };
    private static final Vector3f CRATE_POS = new Vector3f(0.68f, TOP_Y, 0.1f);

    private static final ColorRGBA STEEL = new ColorRGBA(0.55f, 0.58f, 0.62f, 1f);
    private static final ColorRGBA TOP = new ColorRGBA(0.80f, 0.66f, 0.45f, 1f);
    private static final ColorRGBA DARK = new ColorRGBA(0.15f, 0.16f, 0.18f, 1f);
    private static final ColorRGBA MAT = new ColorRGBA(0.22f, 0.32f, 0.30f, 1f);
    private static final ColorRGBA SCREEN = new ColorRGBA(0.35f, 0.65f, 0.95f, 1f);

    /** User-data key marking the parts of the bench the mouse can act on. */
    private static final String TAG = "benchTarget";

    /** What the mouse is over in bench mode. */
    /** PRODUCT is a finished product on the mat; PLACED is a half-built one. */
    public enum TargetKind { TRAY, SCREEN, PRODUCT, PLACED, CRATE, MAT, NONE }

    /** @param partId the tray's part, for {@link TargetKind#TRAY} */
    public record Target(TargetKind kind, String partId) {
        static final Target NONE = new Target(TargetKind.NONE, null);
    }

    private final AssetManager assets;
    private final Workstation bench;
    private final GameData data;
    private final Node node = new Node("Workstation");
    private final CrateModel crate;
    private final List<Node> trays = new ArrayList<>();
    private final List<Geometry> trayFills = new ArrayList<>();
    /** [0] is the main component, [1..] the attachments in recipe order. */
    private final List<Geometry> placed = new ArrayList<>();
    private final List<Geometry> ghosts = new ArrayList<>();
    private final Node productNode = new Node("Product");

    private Recipe shownRecipe;
    private final int[] shownTrayCounts = new int[MAX_PARTS];

    /** @param useBench called when the player presses E on the bench with empty hands */
    public WorkstationView(AssetManager assets, GameSession session, Workstation bench,
                           Interactables registry, Consumer<String> toast,
                           Consumer<com.tinyfactory.core.logistics.Box> giveToPlayer,
                           Runnable useBench) {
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

        Geometry mat = part(0.25f, 0.004f, 0.18f, MAT_CENTER.x, TOP_Y + 0.004f, MAT_CENTER.z, MAT);
        mat.setUserData(TAG, "mat");
        node.attachChild(mat);

        // Product screen on the left
        Node screen = new Node("ProductScreen");
        screen.attachChild(part(0.04f, 0.06f, 0.04f, 0, TOP_Y + 0.06f, 0, DARK));
        screen.attachChild(part(0.17f, 0.12f, 0.02f, 0, TOP_Y + 0.24f, 0, DARK));
        Geometry glass = new Geometry("Glass", new Box(0.15f, 0.1f, 0.004f));
        glass.setMaterial(Materials.unshaded(assets, SCREEN));
        glass.setLocalTranslation(0, TOP_Y + 0.24f, 0.022f);
        screen.attachChild(glass);
        screen.setLocalTranslation(-0.72f, 0, -0.22f);
        screen.setUserData(TAG, "screen");
        node.attachChild(screen);

        // Part trays along the back, main component's tray first
        for (int i = 0; i < MAX_PARTS; i++) {
            Node tray = new Node("Tray" + i);
            tray.attachChild(part(0.09f, 0.012f, 0.09f, 0, TOP_Y + 0.012f, 0, DARK));
            Geometry fill = new Geometry("TrayFill", new Box(0.075f, 0.5f, 0.075f));
            fill.setMaterial(Materials.lit(assets, ColorRGBA.White));
            tray.attachChild(fill);
            tray.setLocalTranslation(-0.4f + i * 0.24f, 0, -0.26f);
            tray.setUserData(TAG, "tray:" + i);
            node.attachChild(tray);
            trays.add(tray);
            trayFills.add(fill);
        }

        // Parts on the mat, plus see-through "ghosts" showing where attachments go
        node.attachChild(productNode);
        productNode.setUserData(TAG, "product");
        for (int i = 0; i < MAX_PARTS; i++) {
            float half = i == 0 ? MAIN_HALF : ATTACH_HALF;
            Vector3f pos = i == 0 ? MAT_CENTER.clone() : MAT_CENTER.add(SLOT_OFFSETS[i - 1]);
            pos.y = TOP_Y + 0.008f + half;

            Geometry p = new Geometry("Placed" + i, new Box(half, half, half));
            p.setMaterial(Materials.lit(assets, ColorRGBA.White));
            p.setLocalTranslation(pos);
            p.setCullHint(CullHint.Always);
            productNode.attachChild(p);
            placed.add(p);

            Material ghostMat = Materials.unshaded(assets, ColorRGBA.White);
            ghostMat.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
            Geometry ghost = new Geometry("Ghost" + i, new Box(half * 1.05f, half * 1.05f, half * 1.05f));
            ghost.setMaterial(ghostMat);
            ghost.setQueueBucket(Bucket.Transparent);
            ghost.setLocalTranslation(pos);
            ghost.setCullHint(CullHint.Always);
            node.attachChild(ghost);
            ghosts.add(ghost);
        }

        // Output crate on the right
        crate = new CrateModel(assets);
        crate.node().setLocalTranslation(CRATE_POS);
        crate.node().setUserData(TAG, "crate");
        node.attachChild(crate.node());

        registry.register(node, new BenchInteractable(toast, useBench));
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

    public void place(Vector3f center) {
        node.setLocalTranslation(center);
    }

    // ---- positions for the bench mode (all in world space) ------------------------------

    public Vector3f toWorld(Vector3f local) {
        return node.localToWorld(local, null);
    }

    /** Where a part should be dropped: the mat for the main component, else its slot. */
    public Vector3f dropTarget(String partId) {
        if (partId.equals(bench.recipe().main())) {
            return toWorld(MAT_CENTER);
        }
        int slot = bench.attachments().indexOf(partId);
        return toWorld(MAT_CENTER.add(SLOT_OFFSETS[Math.max(0, slot)]));
    }

    public Vector3f crateCenter() {
        return toWorld(CRATE_POS);
    }

    public float topY() {
        return toWorld(new Vector3f(0, TOP_Y, 0)).y;
    }

    /** Close-up camera spot, looking down at the bench from where the player stands. */
    public Vector3f closeUpEye() {
        return toWorld(new Vector3f(0, TOP_Y + 0.85f, 0.78f));
    }

    public Vector3f closeUpFocus() {
        return toWorld(new Vector3f(0, TOP_Y, -0.02f));
    }

    public ColorRGBA colorOf(String itemId) {
        return Materials.hex(data.item(itemId).color());
    }

    /** What the ray (from the mouse cursor) hits first among the bench's clickable parts. */
    public Target pick(Ray ray) {
        CollisionResults results = new CollisionResults();
        node.collideWith(ray, results);
        for (int i = 0; i < results.size(); i++) {
            Spatial s = results.getCollision(i).getGeometry();
            if (isHidden(s)) {
                continue; // hidden parts and ghosts still collide; skip them
            }
            for (; s != null && s != node; s = s.getParent()) {
                String tag = s.getUserData(TAG);
                if (tag == null) {
                    continue;
                }
                if (tag.startsWith("tray:")) {
                    int index = Integer.parseInt(tag.substring(5));
                    List<String> parts = bench.parts();
                    return index < parts.size() ? new Target(TargetKind.TRAY, parts.get(index)) : Target.NONE;
                }
                return switch (tag) {
                    case "screen" -> new Target(TargetKind.SCREEN, null);
                    case "crate" -> new Target(TargetKind.CRATE, null);
                    case "product" -> bench.isComplete() ? new Target(TargetKind.PRODUCT, null)
                            : bench.isMainPlaced() ? new Target(TargetKind.PLACED, null) : Target.NONE;
                    case "mat" -> new Target(TargetKind.MAT, null);
                    default -> Target.NONE;
                };
            }
        }
        return Target.NONE;
    }

    private boolean isHidden(Spatial s) {
        for (; s != null && s != node; s = s.getParent()) {
            if (s.getCullHint() == CullHint.Always) {
                return true;
            }
        }
        return false;
    }

    // ---- drawing -----------------------------------------------------------------------

    /** Call each frame. */
    public void update() {
        List<String> parts = bench.parts();
        if (bench.recipe() != shownRecipe) {
            shownRecipe = bench.recipe();
            for (int i = 0; i < MAX_PARTS; i++) {
                boolean used = i < parts.size();
                trays.get(i).setCullHint(used ? CullHint.Inherit : CullHint.Always);
                if (used) {
                    ColorRGBA color = colorOf(parts.get(i));
                    setLitColor(trayFills.get(i), color);
                    setLitColor(placed.get(i), color);
                    ghosts.get(i).getMaterial().setColor("Color", new ColorRGBA(color.r, color.g, color.b, 0.35f));
                }
                shownTrayCounts[i] = -1;
            }
        }

        for (int i = 0; i < parts.size(); i++) {
            int count = bench.trayCount(parts.get(i));
            if (count != shownTrayCounts[i]) {
                shownTrayCounts[i] = count;
                Geometry fill = trayFills.get(i);
                float height = TRAY_FILL_MAX * count / Workstation.TRAY_CAPACITY;
                fill.setCullHint(count == 0 ? CullHint.Always : CullHint.Inherit);
                fill.setLocalScale(1, Math.max(0.001f, height), 1);
                fill.setLocalTranslation(0, TOP_Y + 0.024f + height / 2, 0);
            }
        }

        for (int i = 0; i < MAX_PARTS; i++) {
            boolean onMat = i < parts.size()
                    && (i == 0 ? bench.isMainPlaced() : bench.isAttached(parts.get(i)));
            placed.get(i).setCullHint(onMat ? CullHint.Inherit : CullHint.Always);
            // Ghosts show where the remaining attachments go, once the main part is down.
            boolean showGhost = i > 0 && i < parts.size() && bench.isMainPlaced() && !onMat;
            ghosts.get(i).setCullHint(showGhost ? CullHint.Inherit : CullHint.Always);
        }

        crate.update(bench, Workstation.OUTPUT_CAPACITY);
    }

    private static void setLitColor(Geometry geom, ColorRGBA color) {
        geom.getMaterial().setColor("Diffuse", color);
        geom.getMaterial().setColor("Ambient", color);
    }

    String trayText() {
        return bench.parts().stream()
                .map(id -> data.item(id).name() + " " + bench.trayCount(id) + "/" + Workstation.TRAY_CAPACITY)
                .collect(Collectors.joining("    "));
    }

    /** E on the bench from the factory floor: restock a tray, or step up to the bench. */
    private final class BenchInteractable implements Interactable {

        private final Consumer<String> toast;
        private final Runnable useBench;

        BenchInteractable(Consumer<String> toast, Runnable useBench) {
            this.toast = toast;
            this.useBench = useBench;
        }

        @Override
        public String prompt(Hands hands) {
            String action;
            if (hands.isEmpty()) {
                action = "E  Use workstation  (making " + bench.product().name() + ")";
            } else {
                action = restockPrompt(hands.held().box());
            }
            return action + "\nWorkstation  -  making " + bench.product().name() + "\n" + trayText();
        }

        private String restockPrompt(com.tinyfactory.core.logistics.Box box) {
            if (box.isEmpty()) {
                return "Put the empty box down to use the workstation";
            }
            int amount = box.unloadableInto(bench);
            if (amount > 0) {
                return "E  Restock " + box.type().name() + " tray (" + amount + ")";
            }
            if (bench.recipe().inputs().containsKey(box.type().id())) {
                return box.type().name() + " tray is full";
            }
            return bench.product().name() + " doesn't use " + box.type().name();
        }

        @Override
        public void interact(Hands hands) {
            if (hands.isEmpty()) {
                useBench.run();
                return;
            }
            com.tinyfactory.core.logistics.Box box = hands.held().box();
            int moved = box.unloadInto(bench);
            if (moved > 0) {
                hands.held().refresh();
                toast.accept("+" + moved + " " + box.type().name()
                        + (box.isEmpty() ? "  (box empty)" : "  (" + box.count() + " left in box)"));
            }
        }
    }
}
