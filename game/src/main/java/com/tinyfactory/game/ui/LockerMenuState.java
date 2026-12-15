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
import com.tinyfactory.core.logistics.Box;
import com.tinyfactory.core.logistics.Locker;
import com.tinyfactory.game.Materials;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * An open storage locker: one row per stored box, each with a Take button that puts the box in
 * your hands and closes the locker. E, Tab, Esc or X closes it.
 */
public class LockerMenuState extends BaseAppState implements ActionListener {

    private static final String CLICK = "Locker_Click";
    private static final String CLOSE = "Locker_Close";
    private static final float WIDTH = 460;
    private static final float ROW = 40;

    private static final ColorRGBA PANEL = new ColorRGBA(0.06f, 0.08f, 0.11f, 0.96f);
    private static final ColorRGBA TEXT = new ColorRGBA(0.88f, 0.92f, 0.96f, 1f);
    private static final ColorRGBA DIM = new ColorRGBA(0.55f, 0.6f, 0.66f, 1f);
    private static final ColorRGBA ACCENT = new ColorRGBA(1f, 0.82f, 0.25f, 1f);
    private static final ColorRGBA BUTTON = new ColorRGBA(0.22f, 0.27f, 0.34f, 1f);
    private static final ColorRGBA BUTTON_HOVER = new ColorRGBA(0.32f, 0.39f, 0.48f, 1f);

    private final Consumer<Box> giveToPlayer;
    private final AppState[] pausedWhileOpen;
    private AssetManager assets;
    private BitmapFont font;
    private Node panel;
    private Locker locker;
    private final List<float[]> buttonRects = new ArrayList<>();
    private final List<Material> buttonMaterials = new ArrayList<>();
    private final List<Runnable> buttonActions = new ArrayList<>();

    public LockerMenuState(Consumer<Box> giveToPlayer, AppState... pausedWhileOpen) {
        this.giveToPlayer = giveToPlayer;
        this.pausedWhileOpen = pausedWhileOpen;
        setEnabled(false);
    }

    /** Opens a locker. Safe to call while jME is handling a key press. */
    public void open(Locker target) {
        if (getApplication() == null) {
            locker = target;
            setEnabled(true);
            return;
        }
        getApplication().enqueue(() -> {
            locker = target;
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

    private void build() {
        buttonRects.clear();
        buttonMaterials.clear();
        buttonActions.clear();
        int rows = Math.max(1, locker.size());
        float height = 120 + rows * ROW;
        panel = new Node("LockerMenu");
        panel.attachChild(rect(0, 0, WIDTH, height, PANEL, 0));
        panel.attachChild(text("Storage Locker  (" + locker.size() + "/" + Locker.CAPACITY + ")", 24, height - 22, ACCENT, 1.3f));
        button(WIDTH - 52, height - 52, 34, 30, "X", this::close);

        float y = height - 70;
        if (locker.size() == 0) {
            panel.attachChild(text("Empty. Hold a box and press E on the locker to store it.", 24, y - 8, DIM, 0.95f));
        }
        List<Box> boxes = locker.boxes();
        for (int i = 0; i < boxes.size(); i++) {
            y -= ROW;
            Box box = boxes.get(i);
            panel.attachChild(rect(24, y + 9, 18, 18, Materials.hex(box.type().color()), 1));
            panel.attachChild(text(box.describe(), 52, y + ROW - 14, TEXT, 1f));
            final int index = i;
            button(WIDTH - 144, y + 2, 120, ROW - 8, "Take", () -> {
                giveToPlayer.accept(locker.take(index));
                close();
            });
        }
        panel.setLocalTranslation((getApplication().getCamera().getWidth() - WIDTH) / 2f,
                (getApplication().getCamera().getHeight() - height) / 2f, 0);
    }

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
        } else {
            int hit = buttonUnderCursor();
            if (hit >= 0) {
                buttonActions.get(hit).run();
            }
        }
    }

    @Override
    public void update(float tpf) {
        int hovered = buttonUnderCursor();
        for (int i = 0; i < buttonMaterials.size(); i++) {
            buttonMaterials.get(i).setColor("Color", i == hovered ? BUTTON_HOVER : BUTTON);
        }
    }

    private int buttonUnderCursor() {
        Vector2f cursor = getApplication().getInputManager().getCursorPosition();
        float x = cursor.x - panel.getLocalTranslation().x;
        float y = cursor.y - panel.getLocalTranslation().y;
        for (int i = 0; i < buttonRects.size(); i++) {
            float[] r = buttonRects.get(i);
            if (x >= r[0] && x <= r[0] + r[2] && y >= r[1] && y <= r[1] + r[3]) {
                return i;
            }
        }
        return -1;
    }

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

    private void button(float x, float y, float w, float h, String label, Runnable action) {
        Geometry bg = rect(x, y, w, h, BUTTON, 1);
        panel.attachChild(bg);
        BitmapText t = text(label, x, y + h, TEXT, 1f);
        t.setBox(new Rectangle(0, 0, w, h));
        t.setAlignment(BitmapFont.Align.Center);
        t.setVerticalAlignment(BitmapFont.VAlign.Center);
        panel.attachChild(t);
        buttonRects.add(new float[] {x, y, w, h});
        buttonMaterials.add(bg.getMaterial());
        buttonActions.add(action);
    }
}
