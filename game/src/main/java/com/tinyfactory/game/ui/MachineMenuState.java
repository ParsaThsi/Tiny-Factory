package com.tinyfactory.game.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.AppState;
import com.jme3.app.state.BaseAppState;
import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.font.Rectangle;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.material.Material;
import com.jme3.material.RenderState.BlendMode;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector2f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Quad;
import com.tinyfactory.core.GameSession;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.data.Recipe;
import com.tinyfactory.core.logistics.Box;
import com.tinyfactory.core.sim.ProcessingMachine;
import com.tinyfactory.game.Materials;
import com.tinyfactory.game.interact.Hands;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A machine's menu, used with the mouse: choose what it makes, take loaded parts back out
 * (one box per click), or take the products in its crate. Switching product needs the parts
 * unloaded first, so nothing is ever lost. E, Tab, Esc or X closes it.
 */
public class MachineMenuState extends BaseAppState implements ActionListener {

    private static final String CLICK = "MachineMenu_Click";
    private static final String CLOSE = "MachineMenu_Close";
    private static final float WIDTH = 600;
    private static final float ROW = 40;

    private static final ColorRGBA PANEL = new ColorRGBA(0.06f, 0.08f, 0.11f, 0.96f);
    private static final ColorRGBA TEXT = new ColorRGBA(0.88f, 0.92f, 0.96f, 1f);
    private static final ColorRGBA DIM = new ColorRGBA(0.55f, 0.6f, 0.66f, 1f);
    private static final ColorRGBA ACCENT = new ColorRGBA(1f, 0.82f, 0.25f, 1f);
    private static final ColorRGBA GOOD = new ColorRGBA(0.45f, 0.95f, 0.55f, 1f);
    private static final ColorRGBA BAD = new ColorRGBA(1f, 0.45f, 0.4f, 1f);
    private static final ColorRGBA BUTTON = new ColorRGBA(0.22f, 0.27f, 0.34f, 1f);
    private static final ColorRGBA BUTTON_HOVER = new ColorRGBA(0.32f, 0.39f, 0.48f, 1f);
    private static final ColorRGBA SELECTED = new ColorRGBA(0.85f, 0.65f, 0.15f, 1f);
    private static final ColorRGBA DISABLED = new ColorRGBA(0.16f, 0.18f, 0.21f, 1f);

    private final GameSession session;
    private final Hands hands;
    private final Consumer<Box> giveToPlayer;
    private final AppState[] pausedWhileOpen;

    private AssetManager assets;
    private BitmapFont font;
    private Node panel;
    private ProcessingMachine machine;
    private final List<Button> buttons = new ArrayList<>();
    private final List<Runnable> refreshers = new ArrayList<>();
    private BitmapText message;

    public MachineMenuState(GameSession session, Hands hands, Consumer<Box> giveToPlayer,
                            AppState... pausedWhileOpen) {
        this.session = session;
        this.hands = hands;
        this.giveToPlayer = giveToPlayer;
        this.pausedWhileOpen = pausedWhileOpen;
        setEnabled(false);
    }

    /** Opens the menu for a machine. Safe to call while jME is handling a key press. */
    public void open(ProcessingMachine target) {
        if (getApplication() == null) {
            machine = target; // not started yet: no key handling in progress, so it's safe now
            setEnabled(true);
            return;
        }
        getApplication().enqueue(() -> {
            machine = target;
            setEnabled(true);
        });
    }

    public void close() {
        getApplication().enqueue(() -> setEnabled(false));
    }

    @Override
    protected void initialize(Application app) {
        assets = app.getAssetManager();
        font = assets.loadFont("Interface/Fonts/Default.fnt");
    }

    @Override
    protected void cleanup(Application app) {
    }

    // ---- building the panel for the chosen machine -------------------------------------

    private void build() {
        buttons.clear();
        refreshers.clear();
        panel = new Node("MachineMenu");
        List<Recipe> recipes = session.data().recipesFor(machine.spec().id());
        List<String> inputs = new ArrayList<>(machine.recipe().inputs().keySet());
        float height = 260 + recipes.size() * ROW + 4 * ROW;
        panel.attachChild(rect(0, 0, WIDTH, height, PANEL, 0));

        float y = height - 22;
        panel.attachChild(text(machine.spec().name(), 24, y, ACCENT, 1.35f));
        addButton(WIDTH - 52, height - 52, 34, 30, "X", this::close, null);
        BitmapText status = text("", 24, y - 34, DIM, 0.95f);
        panel.attachChild(status);
        refreshers.add(() -> status.setText(statusText()));

        // What it makes
        y -= 76;
        panel.attachChild(text("Product", 24, y, TEXT, 1.1f));
        y -= 14;
        for (Recipe r : recipes) {
            y -= ROW;
            ItemType out = session.data().item(r.output());
            boolean available = session.isRecipeAvailable(r);
            String label = out.name() + (available ? "" : "   (locked)") + "   = "
                    + String.join(" + ", r.inputs().keySet().stream().map(id -> session.data().item(id).name()).toList());
            Button b = addButton(24, y, WIDTH - 48, ROW - 6, label, () -> choose(r, available), BitmapFont.Align.Left);
            refreshers.add(() -> {
                b.selected = r.equals(machine.recipe());
                b.enabled = available;
            });
        }

        // Loaded parts (for the current product) and the crate
        y -= 54;
        panel.attachChild(text("Loaded parts", 24, y, TEXT, 1.1f));
        y -= 14;
        for (String id : inputs) {
            y -= ROW;
            ItemType part = session.data().item(id);
            panel.attachChild(rect(24, y + 8, 18, 18, Materials.hex(part.color()), 1));
            BitmapText count = text("", 52, y + ROW - 14, TEXT, 1f);
            panel.attachChild(count);
            Button take = addButton(WIDTH - 184, y, 160, ROW - 6, "Take out", () -> takeParts(part), null);
            refreshers.add(() -> {
                count.setText(part.name() + "   " + machine.inputCount(id) + " / " + ProcessingMachine.INPUT_CAPACITY);
                take.enabled = machine.inputCount(id) > 0;
            });
        }
        y -= ROW;
        BitmapText crate = text("", 24, y + ROW - 14, TEXT, 1f);
        panel.attachChild(crate);
        Button takeCrate = addButton(WIDTH - 184, y, 160, ROW - 6, "Take products", this::takeProducts, null);
        refreshers.add(() -> {
            crate.setText(machine.outputCount() == 0 ? "Output crate: empty"
                    : "Output crate: " + machine.outputCount() + " " + machine.outputType().name());
            takeCrate.enabled = machine.outputCount() > 0;
        });

        message = text("", 24, 34, TEXT, 0.95f);
        panel.attachChild(message);

        panel.setLocalTranslation((getApplication().getCamera().getWidth() - WIDTH) / 2f,
                (getApplication().getCamera().getHeight() - height) / 2f, 0);
    }

    private String statusText() {
        String making = session.data().item(machine.recipe().output()).name();
        return switch (machine.state()) {
            case WORKING -> "Making " + making + "  -  working";
            case IDLE -> "Making " + making + "  -  waiting for parts";
            case BLOCKED -> "Making " + making + "  -  stopped: empty the output crate";
        };
    }

    // ---- actions -----------------------------------------------------------------------

    private void choose(Recipe r, boolean available) {
        if (!available) {
            showMessage("Locked: reach a higher level to make this", BAD);
        } else if (r.equals(machine.recipe())) {
            showMessage("Already making this", DIM);
        } else if (machine.setRecipe(r)) {
            showMessage("Now making " + session.data().item(r.output()).name(), GOOD);
            build(); // the loaded-parts list changes with the product
            ((SimpleApplication) getApplication()).getGuiNode().detachChildNamed("MachineMenu");
            ((SimpleApplication) getApplication()).getGuiNode().attachChild(panel);
            showMessage("Now making " + session.data().item(r.output()).name(), GOOD);
        } else {
            showMessage("Take the loaded parts out first (so none get lost)", BAD);
        }
    }

    private void takeParts(ItemType part) {
        if (!hands.isEmpty()) {
            showMessage("Your hands are full: put the box down first", BAD);
            return;
        }
        int taken = machine.takeInput(part.id(), Box.STANDARD_SIZE);
        session.boxOf(part, taken).ifPresent(box -> {
            giveToPlayer.accept(box);
            close();
        });
    }

    private void takeProducts() {
        if (!hands.isEmpty()) {
            showMessage("Your hands are full: put the box down first", BAD);
            return;
        }
        session.collect(machine).ifPresent(box -> {
            giveToPlayer.accept(box);
            close();
        });
    }

    private void showMessage(String text, ColorRGBA color) {
        message.setColor(color);
        message.setText(text);
    }

    // ---- state lifecycle and input -----------------------------------------------------

    @Override
    protected void onEnable() {
        for (AppState state : pausedWhileOpen) {
            state.setEnabled(false);
        }
        build();
        ((SimpleApplication) getApplication()).getGuiNode().attachChild(panel);
        InputManager input = getApplication().getInputManager();
        input.addMapping(CLICK, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        input.addMapping(CLOSE, new KeyTrigger(KeyInput.KEY_E), new KeyTrigger(KeyInput.KEY_TAB));
        input.addListener(this, CLICK, CLOSE);
        input.setCursorVisible(true);
    }

    @Override
    protected void onDisable() {
        InputManager input = getApplication().getInputManager();
        input.removeListener(this);
        input.deleteMapping(CLICK);
        input.deleteMapping(CLOSE);
        if (panel != null) {
            panel.removeFromParent();
        }
        for (AppState state : pausedWhileOpen) {
            state.setEnabled(true);
        }
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (!isPressed) {
            return;
        }
        if (CLOSE.equals(name)) {
            close();
        } else if (CLICK.equals(name)) {
            Button hit = buttonUnderCursor();
            if (hit != null) {
                hit.action.run();
            }
        }
    }

    @Override
    public void update(float tpf) {
        refreshers.forEach(Runnable::run);
        Button hovered = buttonUnderCursor();
        for (Button b : buttons) {
            ColorRGBA color = b.selected ? SELECTED : !b.enabled ? DISABLED : b == hovered ? BUTTON_HOVER : BUTTON;
            b.material.setColor("Color", color);
        }
    }

    private Button buttonUnderCursor() {
        Vector2f cursor = getApplication().getInputManager().getCursorPosition();
        float x = cursor.x - panel.getLocalTranslation().x;
        float y = cursor.y - panel.getLocalTranslation().y;
        for (Button b : buttons) {
            if (x >= b.x && x <= b.x + b.w && y >= b.y && y <= b.y + b.h) {
                return b;
            }
        }
        return null;
    }

    // ---- small drawing helpers ---------------------------------------------------------

    private Geometry rect(float x, float y, float w, float h, ColorRGBA color, float z) {
        Material mat = new Material(assets, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", color.clone());
        mat.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
        Geometry geom = new Geometry("Rect", new Quad(w, h));
        geom.setMaterial(mat);
        geom.setLocalTranslation(x, y, z);
        return geom;
    }

    private BitmapText text(String value, float x, float y, ColorRGBA color, float scale) {
        BitmapText t = new BitmapText(font);
        t.setSize(font.getCharSet().getRenderedSize() * scale);
        t.setColor(color);
        t.setText(value);
        t.setLocalTranslation(x, y, 2);
        return t;
    }

    private Button addButton(float x, float y, float w, float h, String label, Runnable action,
                             BitmapFont.Align align) {
        Geometry bg = rect(x, y, w, h, BUTTON, 1);
        BitmapText t = text(label, x + (align == BitmapFont.Align.Left ? 12 : 0), y + h, TEXT, 1f);
        t.setBox(new Rectangle(0, 0, w - (align == BitmapFont.Align.Left ? 12 : 0), h));
        t.setAlignment(align == null ? BitmapFont.Align.Center : align);
        t.setVerticalAlignment(BitmapFont.VAlign.Center);
        panel.attachChild(bg);
        panel.attachChild(t);
        Button b = new Button(x, y, w, h, bg.getMaterial(), action);
        buttons.add(b);
        return b;
    }

    private static final class Button {
        final float x;
        final float y;
        final float w;
        final float h;
        final Material material;
        final Runnable action;
        boolean enabled = true;
        boolean selected;

        Button(float x, float y, float w, float h, Material material, Runnable action) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.material = material;
            this.action = action;
        }
    }
}
