package com.tinyfactory.game.interact;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.collision.CollisionResult;
import com.jme3.collision.CollisionResults;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.font.Rectangle;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Ray;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.tinyfactory.core.FactoryGrid;
import com.tinyfactory.core.Vec2;
import com.tinyfactory.game.PlayerControlState;

/**
 * Finds what the crosshair points at, shows its prompt, and handles E (interact) and Q (drop).
 * Also keeps a carried box floating in front of the camera.
 */
public class InteractionState extends BaseAppState implements ActionListener {

    /** How far away (in metres) you can interact with things. */
    public static final float REACH = 2.6f;
    private static final float TOAST_SECONDS = 2.5f;
    private static final float DROP_DISTANCE = 0.8f;
    private static final float EDGE_MARGIN = 0.3f;

    private static final String USE = "Interact_Use";
    private static final String DROP = "Interact_Drop";

    private final Node world;
    private final Interactables registry;
    private final Hands hands;
    private final WorldBoxes boxes;
    private final PlayerControlState player;
    private final FactoryGrid grid;

    private BitmapText prompt;
    private BitmapText toast;
    private BitmapText promptShadow;
    private BitmapText toastShadow;
    private String toastMessage = "";
    private float toastTimeLeft;
    private static final ColorRGBA SHADOW = new ColorRGBA(0f, 0f, 0f, 0.85f);
    private Interactable target;

    private final Quaternion heldRotation = new Quaternion();
    private final CollisionResults results = new CollisionResults();

    public InteractionState(Node world, Interactables registry, Hands hands, WorldBoxes boxes,
                            PlayerControlState player, FactoryGrid grid) {
        this.world = world;
        this.registry = registry;
        this.hands = hands;
        this.boxes = boxes;
        this.player = player;
        this.grid = grid;
    }

    /** Shows a short message near the crosshair, e.g. "+10 Hinge". */
    public void toast(String message) {
        toastMessage = message;
        toastTimeLeft = TOAST_SECONDS;
    }

    @Override
    protected void initialize(Application app) {
        BitmapFont font = app.getAssetManager().loadFont("Interface/Fonts/Default.fnt");
        prompt = new BitmapText(font);
        toast = new BitmapText(font);
        toast.setColor(new ColorRGBA(1f, 0.9f, 0.4f, 1f));
        // Dark copies drawn slightly offset behind the text, so it reads on light surfaces too.
        promptShadow = new BitmapText(font);
        toastShadow = new BitmapText(font);
        promptShadow.setColor(SHADOW);
        toastShadow.setColor(SHADOW);
        Node gui = ((SimpleApplication) app).getGuiNode();
        gui.attachChild(promptShadow);
        gui.attachChild(toastShadow);
        gui.attachChild(prompt);
        gui.attachChild(toast);
    }

    @Override
    protected void cleanup(Application app) {
        prompt.removeFromParent();
        toast.removeFromParent();
        promptShadow.removeFromParent();
        toastShadow.removeFromParent();
    }

    @Override
    protected void onEnable() {
        InputManager input = getApplication().getInputManager();
        input.addMapping(USE, new KeyTrigger(KeyInput.KEY_E));
        input.addMapping(DROP, new KeyTrigger(KeyInput.KEY_Q));
        input.addListener(this, USE, DROP);
    }

    @Override
    protected void onDisable() {
        InputManager input = getApplication().getInputManager();
        input.removeListener(this);
        input.deleteMapping(USE);
        input.deleteMapping(DROP);
        setCentered(prompt, promptShadow, "", 0);
        target = null;
    }

    @Override
    public void update(float tpf) {
        Camera cam = getApplication().getCamera();
        positionHeldBox(cam);
        target = findTarget(cam);

        StringBuilder text = new StringBuilder();
        String targetPrompt = target == null ? null : target.prompt(hands);
        if (targetPrompt != null) {
            text.append(targetPrompt);
        }
        if (!hands.isEmpty()) {
            if (!text.isEmpty()) {
                text.append('\n');
            }
            text.append("Q  Put down ").append(hands.held().box().describe());
        }
        setCentered(prompt, promptShadow, text.toString(), cam.getHeight() / 2f - 30f);

        if (toastTimeLeft > 0) {
            toastTimeLeft -= tpf;
        }
        setCentered(toast, toastShadow, toastTimeLeft > 0 ? toastMessage : "", cam.getHeight() / 2f + 60f);
    }

    private Interactable findTarget(Camera cam) {
        results.clear();
        world.collideWith(new Ray(cam.getLocation(), cam.getDirection()), results);
        for (int i = 0; i < results.size(); i++) {
            CollisionResult hit = results.getCollision(i); // sorted nearest first
            if (hit.getDistance() > REACH) {
                return null;
            }
            // The first solid thing in the way decides: walls block reaching through them.
            return registry.find(hit.getGeometry());
        }
        return null;
    }

    private void positionHeldBox(Camera cam) {
        if (hands.isEmpty()) {
            return;
        }
        float yaw = player.yaw();
        Vector3f ahead = new Vector3f(FastMath.sin(yaw), 0, FastMath.cos(yaw)).multLocal(0.65f);
        Spatial node = hands.held().node();
        node.setLocalTranslation(cam.getLocation().add(ahead).addLocal(0, -0.45f, 0));
        node.setLocalRotation(heldRotation.fromAngleAxis(yaw, Vector3f.UNIT_Y));
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (!isPressed) {
            return;
        }
        if (USE.equals(name) && target != null) {
            target.interact(hands);
        } else if (DROP.equals(name) && !hands.isEmpty()) {
            dropHeldBox();
        }
    }

    /** Sets a carried box down where the player stands (used when the day ends). */
    public void putDownHeldBox() {
        if (hands.isEmpty()) {
            return;
        }
        Vec2 pos = player.position();
        float x = FastMath.clamp(pos.x(), EDGE_MARGIN, grid.width() - EDGE_MARGIN);
        float z = FastMath.clamp(pos.z(), EDGE_MARGIN, grid.depth() - EDGE_MARGIN);
        boxes.place(hands.release(), x, z);
    }

    private void dropHeldBox() {
        Vec2 pos = player.position();
        float yaw = player.yaw();
        float x = FastMath.clamp(pos.x() + FastMath.sin(yaw) * DROP_DISTANCE, EDGE_MARGIN, grid.width() - EDGE_MARGIN);
        float z = FastMath.clamp(pos.z() + FastMath.cos(yaw) * DROP_DISTANCE, EDGE_MARGIN, grid.depth() - EDGE_MARGIN);
        if (!grid.isWalkable((int) Math.floor(x), (int) Math.floor(z))) {
            toast("No room to put it down there");
            return;
        }
        boxes.place(hands.release(), x, z);
    }

    /** Centres (possibly multi-line) text horizontally, with its top edge at y. */
    private void setCentered(BitmapText text, BitmapText shadow, String value, float y) {
        float screenWidth = getApplication().getCamera().getWidth();
        for (BitmapText t : new BitmapText[] {text, shadow}) {
            if (!value.equals(t.getText())) {
                t.setText(value);
            }
            t.setBox(new Rectangle(0, 0, screenWidth, 200));
            t.setAlignment(BitmapFont.Align.Center);
        }
        text.setLocalTranslation(0, y, 1);
        shadow.setLocalTranslation(1.5f, y - 1.5f, 0);
    }
}
