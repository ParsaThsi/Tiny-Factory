package com.tinyfactory.game.interact;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.AppState;
import com.jme3.app.state.BaseAppState;
import com.jme3.font.BitmapFont;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Ray;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.Spatial.CullHint;
import com.jme3.scene.shape.Box;
import com.tinyfactory.core.assembly.Workstation;
import com.tinyfactory.core.assembly.Workstation.PlaceResult;
import com.tinyfactory.core.GameSession;
import com.tinyfactory.core.data.GameData;
import com.tinyfactory.game.Materials;
import com.tinyfactory.game.ShadowedText;
import com.tinyfactory.game.interact.WorkstationView.Target;

import java.util.List;
import java.util.function.Consumer;

/**
 * Standing at the workbench. The camera glides to a close-up of the bench and the mouse
 * cursor appears. Drag parts from the trays onto the mat with the left mouse button: the main
 * component first, then each attachment onto its see-through outline. Then drag the finished
 * product into the output crate. E, Tab or Esc steps back.
 */
public class BenchModeState extends BaseAppState implements ActionListener {

    private static final String GRAB = "Bench_Grab";
    private static final String LEAVE = "Bench_Leave";
    private static final String TAKE_BACK = "Bench_TakeBack";
    private static final float MOVE_SECONDS = 0.35f;
    private static final float FEEDBACK_SECONDS = 2.5f;
    /** Dragged parts float this far above the bench top. */
    private static final float DRAG_HEIGHT = 0.12f;
    private static final float MAT_RADIUS = 0.16f;
    private static final float SLOT_RADIUS = 0.11f;
    private static final float CRATE_RADIUS = 0.24f;
    private static final ColorRGBA ERROR = new ColorRGBA(1f, 0.45f, 0.4f, 1f);
    private static final ColorRGBA GOOD = new ColorRGBA(0.5f, 1f, 0.55f, 1f);
    private static final String PRODUCT = "#product";

    private final WorkstationView view;
    private final Workstation bench;
    private final GameData data;
    private final GameSession session;
    private final Consumer<com.tinyfactory.core.logistics.Box> giveToPlayer;
    private final AppState[] pausedWhileOpen;
    private final Spatial crosshair;

    private Node gui;
    private Node dragLayer;
    private Geometry dragged;
    private ShadowedText instructions;
    private ShadowedText hint;
    private ShadowedText hoverLabel;
    private ShadowedText feedback;
    private float feedbackTimeLeft;

    /** Camera pose to return to, and the close-up pose. */
    private final Vector3f savedLocation = new Vector3f();
    private final Quaternion savedRotation = new Quaternion();
    private final Vector3f closeLocation = new Vector3f();
    private final Quaternion closeRotation = new Quaternion();
    private float moveTime;
    private boolean leaving;

    /** What's being dragged: a part id, PRODUCT for the finished product, or null. */
    private String dragging;

    /**
     * @param giveToPlayer    puts a box (products from the crate, parts from a tray) in the player's hands
     * @param pausedWhileOpen states (walking, the E/Q system) switched off at the bench
     * @param crosshair       hidden at the bench, where the mouse cursor is used instead
     */
    public BenchModeState(WorkstationView view, Workstation bench, GameSession session,
                          Consumer<com.tinyfactory.core.logistics.Box> giveToPlayer, Spatial crosshair, AppState... pausedWhileOpen) {
        this.view = view;
        this.bench = bench;
        this.session = session;
        this.data = session.data();
        this.giveToPlayer = giveToPlayer;
        this.crosshair = crosshair;
        this.pausedWhileOpen = pausedWhileOpen;
        setEnabled(false);
    }

    /** Steps up to the bench. Safe to call while jME is handling a key press. */
    public void enter() {
        if (getApplication() == null) {
            setEnabled(true);
        } else {
            getApplication().enqueue(() -> setEnabled(true));
        }
    }

    /** Glides the camera back, then gives control back to walking. */
    public void leave() {
        if (isEnabled() && !leaving) {
            leaving = true;
            moveTime = 0;
            cancelDrag();
        }
    }

    @Override
    protected void initialize(Application app) {
        SimpleApplication simple = (SimpleApplication) app;
        gui = simple.getGuiNode();
        dragLayer = simple.getRootNode();
        BitmapFont font = app.getAssetManager().loadFont("Interface/Fonts/Default.fnt");
        instructions = new ShadowedText(font, 1.3f, ColorRGBA.White);
        hint = new ShadowedText(font, 1f, new ColorRGBA(0.85f, 0.88f, 0.9f, 1f));
        hoverLabel = new ShadowedText(font, 1f, new ColorRGBA(1f, 0.9f, 0.5f, 1f));
        feedback = new ShadowedText(font, 1.1f, GOOD);
        hint.setText("Left mouse: drag parts, click the crate to take products      "
                + "Right-click: take parts back      E / Esc: step back");
    }

    @Override
    protected void cleanup(Application app) {
    }

    @Override
    protected void onEnable() {
        for (AppState state : pausedWhileOpen) {
            state.setEnabled(false);
        }
        if (crosshair != null) {
            crosshair.setCullHint(CullHint.Always);
        }
        Camera cam = getApplication().getCamera();
        savedLocation.set(cam.getLocation());
        savedRotation.set(cam.getRotation());
        closeLocation.set(view.closeUpEye());
        closeRotation.lookAt(view.closeUpFocus().subtract(closeLocation), Vector3f.UNIT_Y);
        moveTime = 0;
        leaving = false;

        InputManager input = getApplication().getInputManager();
        input.addMapping(GRAB, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        input.addMapping(LEAVE, new KeyTrigger(KeyInput.KEY_E), new KeyTrigger(KeyInput.KEY_TAB));
        input.addMapping(TAKE_BACK, new MouseButtonTrigger(MouseInput.BUTTON_RIGHT));
        input.addListener(this, GRAB, LEAVE, TAKE_BACK);
        input.setCursorVisible(true);

        float width = cam.getWidth();
        float height = cam.getHeight();
        instructions.center(width, height - 24);
        hint.center(width, 70);
        feedback.center(width, 115);
        for (ShadowedText t : new ShadowedText[] {instructions, hint, hoverLabel, feedback}) {
            gui.attachChild(t.node());
        }
        feedback.setText("");
        hoverLabel.setText("");
    }

    @Override
    protected void onDisable() {
        InputManager input = getApplication().getInputManager();
        input.removeListener(this);
        input.deleteMapping(GRAB);
        input.deleteMapping(LEAVE);
        input.deleteMapping(TAKE_BACK);
        cancelDrag();
        for (ShadowedText t : new ShadowedText[] {instructions, hint, hoverLabel, feedback}) {
            t.node().removeFromParent();
        }
        if (crosshair != null) {
            crosshair.setCullHint(CullHint.Inherit);
        }
        for (AppState state : pausedWhileOpen) {
            state.setEnabled(true);
        }
    }

    // ---- every frame -------------------------------------------------------------------

    @Override
    public void update(float tpf) {
        moveCamera(tpf);
        if (leaving) {
            return;
        }
        instructions.setText(instructionText());

        Ray ray = cursorRay();
        Vector2f cursor = getApplication().getInputManager().getCursorPosition();
        hoverLabel.setText(dragging == null ? hoverText(view.pick(ray)) : "");
        hoverLabel.moveTo(cursor.x + 18, cursor.y - 6);

        if (dragged != null) {
            Vector3f onPlane = onDragPlane(ray);
            if (onPlane != null) {
                dragged.setLocalTranslation(onPlane);
            }
        }

        if (feedbackTimeLeft > 0) {
            feedbackTimeLeft -= tpf;
            if (feedbackTimeLeft <= 0) {
                feedback.setText("");
            }
        }
    }

    private void moveCamera(float tpf) {
        moveTime = Math.min(MOVE_SECONDS, moveTime + tpf);
        float t = moveTime / MOVE_SECONDS;
        t = t * t * (3 - 2 * t); // ease in and out
        Camera cam = getApplication().getCamera();
        Vector3f from = leaving ? closeLocation : savedLocation;
        Vector3f to = leaving ? savedLocation : closeLocation;
        Quaternion fromRot = leaving ? closeRotation : savedRotation;
        Quaternion toRot = leaving ? savedRotation : closeRotation;
        cam.setLocation(new Vector3f().interpolateLocal(from, to, t));
        Quaternion rot = new Quaternion();
        rot.slerp(fromRot, toRot, t);
        cam.setRotation(rot);
        if (leaving && moveTime >= MOVE_SECONDS) {
            setEnabled(false);
        }
    }

    private Ray cursorRay() {
        Camera cam = getApplication().getCamera();
        Vector2f cursor = getApplication().getInputManager().getCursorPosition();
        Vector3f near = cam.getWorldCoordinates(cursor, 0f);
        Vector3f far = cam.getWorldCoordinates(cursor, 1f);
        return new Ray(near, far.subtractLocal(near).normalizeLocal());
    }

    /** Where the cursor ray meets the flat plane just above the bench top. */
    private Vector3f onDragPlane(Ray ray) {
        float planeY = view.topY() + DRAG_HEIGHT;
        Vector3f dir = ray.getDirection();
        if (dir.y > -0.01f) {
            return null;
        }
        float t = (planeY - ray.getOrigin().y) / dir.y;
        return ray.getOrigin().add(dir.mult(t));
    }

    private String instructionText() {
        String product = bench.product().name();
        String main = bench.mainPart().name();
        String step;
        if (bench.isComplete()) {
            step = "Drag the finished " + product + " into the crate";
        } else if (!bench.isMainPlaced()) {
            step = "Drag the " + main + " onto the mat";
        } else {
            List<String> remaining = bench.attachments().stream()
                    .filter(id -> !bench.isAttached(id))
                    .map(id -> data.item(id).name())
                    .toList();
            step = "Attach the " + String.join(" and ", remaining) + " to the " + main;
        }
        String crate = bench.outputCount() == 0 ? "empty"
                : bench.outputCount() + " " + bench.outputType().name();
        return step + "\nMaking " + product + "  ($" + bench.product().price() + " each)  -  click the screen to switch"
                + "      Crate: " + crate;
    }

    private String hoverText(Target target) {
        return switch (target.kind()) {
            case TRAY -> data.item(target.partId()).name() + "  (" + bench.trayCount(target.partId()) + ")"
                    + (bench.trayCount(target.partId()) > 0 ? "\nRight-click: take them out" : "");
            case SCREEN -> "Click: switch product";
            case PRODUCT -> bench.product().name() + " - drag it into the crate\nRight-click: take it apart";
            case PLACED -> "Right-click: take the parts off";
            case CRATE -> bench.outputCount() == 0 ? "Output crate (empty)"
                    : "Click: take " + bench.outputCount() + " " + bench.outputType().name();
            case MAT, NONE -> "";
        };
    }

    // ---- mouse and keys ----------------------------------------------------------------

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (leaving) {
            return;
        }
        if (LEAVE.equals(name) && isPressed) {
            leave();
        } else if (TAKE_BACK.equals(name) && isPressed && dragging == null) {
            takeBack(view.pick(cursorRay()));
        } else if (GRAB.equals(name)) {
            if (isPressed) {
                grab(view.pick(cursorRay()));
            } else {
                drop();
            }
        }
    }

    private void grab(Target target) {
        switch (target.kind()) {
            case TRAY -> {
                String part = target.partId();
                PlaceResult check = bench.check(part);
                if (check == PlaceResult.PLACED) {
                    startDrag(part, view.colorOf(part), part.equals(bench.recipe().main()) ? 0.07f : 0.045f);
                } else {
                    showFeedback(explain(check, part), ERROR);
                }
            }
            case PRODUCT -> startDrag(PRODUCT, view.colorOf(bench.recipe().output()), 0.08f);
            case CRATE -> session.collect(bench).ifPresent(box -> {
                giveToPlayer.accept(box);
                leave(); // you step back holding the box
            });
            case SCREEN -> {
                if (bench.selectNextRecipe()) {
                    showFeedback("Now making " + bench.product().name(), GOOD);
                } else if (!bench.canChangeRecipe()) {
                    showFeedback("Finish the product on the mat, or right-click it to take it apart", ERROR);
                } else {
                    showFeedback("No other products unlocked yet", ERROR);
                }
            }
            default -> { }
        }
    }

    /** Right-click: parts from a tray go into a box in your hands; parts on the mat go back to their trays. */
    private void takeBack(Target target) {
        switch (target.kind()) {
            case TRAY -> {
                String part = target.partId();
                int taken = bench.takeFromTray(part, com.tinyfactory.core.logistics.Box.STANDARD_SIZE);
                session.boxOf(data.item(part), taken).ifPresentOrElse(box -> {
                    giveToPlayer.accept(box);
                    leave();
                }, () -> showFeedback("The " + data.item(part).name() + " tray is already empty", ERROR));
            }
            case PLACED, PRODUCT -> {
                int returned = bench.clearMat();
                showFeedback(returned + (returned == 1 ? " part" : " parts") + " back in the trays", GOOD);
            }
            default -> { }
        }
    }

    private void startDrag(String what, ColorRGBA color, float half) {
        dragging = what;
        dragged = new Geometry("Dragged", new Box(half, half, half));
        dragged.setMaterial(Materials.lit(getApplication().getAssetManager(), color));
        Vector3f onPlane = onDragPlane(cursorRay());
        if (onPlane != null) {
            dragged.setLocalTranslation(onPlane);
        }
        dragLayer.attachChild(dragged);
    }

    private void drop() {
        if (dragging == null) {
            return;
        }
        Vector3f at = dragged.getLocalTranslation().clone();
        String what = dragging;
        cancelDrag();

        if (what.equals(PRODUCT)) {
            if (flatDistance(at, view.crateCenter()) < CRATE_RADIUS && bench.pack()) {
                showFeedback("+1 " + bench.product().name() + " in the crate ("
                        + bench.outputCount() + "/" + Workstation.OUTPUT_CAPACITY + ")", GOOD);
            } else {
                showFeedback("Drop it into the crate on the right", ERROR);
            }
            return;
        }

        boolean isMain = what.equals(bench.recipe().main());
        Vector3f mainSpot = view.dropTarget(bench.recipe().main());
        boolean onTarget = isMain
                ? flatDistance(at, mainSpot) < MAT_RADIUS
                // Attachments snap to their outline, or anywhere on the main part itself.
                : flatDistance(at, view.dropTarget(what)) < SLOT_RADIUS || flatDistance(at, mainSpot) < SLOT_RADIUS;
        String name = data.item(what).name();
        if (!onTarget) {
            showFeedback(isMain ? "Drop the " + name + " on the mat"
                    : "Drop the " + name + " on its outline", ERROR);
            return;
        }
        PlaceResult result = bench.place(what);
        if (result == PlaceResult.PLACED) {
            showFeedback(bench.isComplete() ? bench.product().name() + " assembled!"
                    : name + (isMain ? " placed" : " attached"), GOOD);
        } else {
            showFeedback(explain(result, what), ERROR);
        }
    }

    private void cancelDrag() {
        dragging = null;
        if (dragged != null) {
            dragged.removeFromParent();
            dragged = null;
        }
    }

    private static float flatDistance(Vector3f a, Vector3f b) {
        return FastMath.sqrt((a.x - b.x) * (a.x - b.x) + (a.z - b.z) * (a.z - b.z));
    }

    private String explain(PlaceResult result, String partId) {
        String name = data.item(partId).name();
        return switch (result) {
            case PLACED -> "";
            case NEED_MAIN_FIRST -> "Put the " + bench.mainPart().name() + " on the mat first";
            case NOT_IN_RECIPE -> bench.product().name() + " doesn't use " + name;
            case ALREADY_ATTACHED -> "The " + name + " is already on";
            case TRAY_EMPTY -> "The " + name + " tray is empty: step back and restock it from a box";
            case OUTPUT_FULL -> "The output crate is full: step back and take the products out";
            case PRODUCT_WAITING -> "Drag the finished " + bench.product().name() + " into the crate first";
            case CRATE_HAS_OTHER -> "The crate still has " + bench.outputType().name()
                    + "s: click it to take them out first";
        };
    }

    private void showFeedback(String message, ColorRGBA color) {
        feedback.setColor(color);
        feedback.setText(message);
        feedbackTimeLeft = FEEDBACK_SECONDS;
    }
}
