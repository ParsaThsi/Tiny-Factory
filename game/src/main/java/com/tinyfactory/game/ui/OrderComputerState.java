package com.tinyfactory.game.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.AppState;
import com.jme3.app.state.BaseAppState;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.material.Material;
import com.jme3.material.RenderState.BlendMode;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Quad;
import com.tinyfactory.core.GameSession;
import com.tinyfactory.core.data.ItemCategory;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.logistics.Supplier;
import com.tinyfactory.core.sim.Factory;

import java.util.ArrayList;
import java.util.List;

/**
 * The order computer's screen. While it's open the player can't walk or look around.
 * W/S or arrow keys pick a part, Enter or Space orders a box, E/Tab/Esc closes it.
 *
 * <p>Opening and closing go through {@code enqueue} because they add and remove key mappings,
 * which mustn't happen while jME is in the middle of handling the key press that caused it.
 */
public class OrderComputerState extends BaseAppState implements ActionListener {

    private static final String UP = "Computer_Up";
    private static final String DOWN = "Computer_Down";
    private static final String BUY = "Computer_Buy";
    private static final String CLOSE = "Computer_Close";

    private static final float WIDTH = 620;
    private static final float ROW_HEIGHT = 26;
    private static final ColorRGBA NORMAL = new ColorRGBA(0.85f, 0.9f, 0.95f, 1f);
    private static final ColorRGBA SELECTED = new ColorRGBA(1f, 0.85f, 0.25f, 1f);
    private static final ColorRGBA DIM = new ColorRGBA(0.55f, 0.6f, 0.65f, 1f);

    private final GameSession session;
    private final AppState[] pausedWhileOpen;
    private final List<ItemType> catalog = new ArrayList<>();
    private final List<BitmapText> nameRows = new ArrayList<>();
    private final List<BitmapText> priceRows = new ArrayList<>();

    private Node panel;
    private BitmapText balance;
    private BitmapText deliveries;
    private BitmapText message;
    private int selected;

    /** @param pausedWhileOpen states (player movement, interaction) switched off while the screen is up */
    public OrderComputerState(GameSession session, AppState... pausedWhileOpen) {
        this.session = session;
        this.pausedWhileOpen = pausedWhileOpen;
        setEnabled(false);
    }

    public void open() {
        setEnabledSafely(true);
    }

    public void close() {
        setEnabledSafely(false);
    }

    private void setEnabledSafely(boolean enabled) {
        if (getApplication() == null) {
            setEnabled(enabled); // not attached yet: no key handling in progress, so it's safe now
        } else {
            getApplication().enqueue(() -> setEnabled(enabled));
        }
    }

    @Override
    protected void initialize(Application app) {
        for (ItemType item : session.data().items()) {
            if (item.category() == ItemCategory.PART) {
                catalog.add(item);
            }
        }

        BitmapFont font = app.getAssetManager().loadFont("Interface/Fonts/Default.fnt");
        float height = 170 + catalog.size() * ROW_HEIGHT;
        panel = new Node("OrderComputer");

        Material bgMat = new Material(app.getAssetManager(), "Common/MatDefs/Misc/Unshaded.j3md");
        bgMat.setColor("Color", new ColorRGBA(0.04f, 0.07f, 0.11f, 0.93f));
        bgMat.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
        Geometry background = new Geometry("Background", new Quad(WIDTH, height));
        background.setMaterial(bgMat);
        panel.attachChild(background);

        float top = height - 20;
        panel.attachChild(text(font, "SUPPLY ORDER TERMINAL", 24, top, SELECTED, 1.2f));
        balance = text(font, "", 24, top - 34, NORMAL, 1f);
        panel.attachChild(balance);
        deliveries = text(font, "", 300, top - 34, DIM, 1f);
        panel.attachChild(deliveries);
        panel.attachChild(text(font, "Part", 40, top - 68, DIM, 1f));
        panel.attachChild(text(font, "Box of 10", 440, top - 68, DIM, 1f));

        for (int i = 0; i < catalog.size(); i++) {
            float y = top - 96 - i * ROW_HEIGHT;
            BitmapText name = text(font, catalog.get(i).name(), 40, y, NORMAL, 1f);
            BitmapText price = text(font, "$" + session.supplier().boxPrice(catalog.get(i)), 440, y, NORMAL, 1f);
            nameRows.add(name);
            priceRows.add(price);
            panel.attachChild(name);
            panel.attachChild(price);
        }

        message = text(font, "", 24, 58, NORMAL, 1f);
        panel.attachChild(message);
        panel.attachChild(text(font, "W/S  select      Enter  order      E / Esc  close", 24, 30, DIM, 1f));

        panel.setLocalTranslation((app.getCamera().getWidth() - WIDTH) / 2f,
                (app.getCamera().getHeight() - height) / 2f, 0);
    }

    private static BitmapText text(BitmapFont font, String value, float x, float y, ColorRGBA color, float scale) {
        BitmapText t = new BitmapText(font);
        t.setSize(font.getCharSet().getRenderedSize() * scale);
        t.setColor(color);
        t.setText(value);
        t.setLocalTranslation(x, y, 1);
        return t;
    }

    @Override
    protected void cleanup(Application app) {
    }

    @Override
    protected void onEnable() {
        for (AppState state : pausedWhileOpen) {
            state.setEnabled(false);
        }
        ((SimpleApplication) getApplication()).getGuiNode().attachChild(panel);
        InputManager input = getApplication().getInputManager();
        input.addMapping(UP, new KeyTrigger(KeyInput.KEY_W), new KeyTrigger(KeyInput.KEY_UP));
        input.addMapping(DOWN, new KeyTrigger(KeyInput.KEY_S), new KeyTrigger(KeyInput.KEY_DOWN));
        input.addMapping(BUY, new KeyTrigger(KeyInput.KEY_RETURN), new KeyTrigger(KeyInput.KEY_SPACE));
        input.addMapping(CLOSE, new KeyTrigger(KeyInput.KEY_E), new KeyTrigger(KeyInput.KEY_TAB));
        input.addListener(this, UP, DOWN, BUY, CLOSE);
        message.setText("");
        refresh();
    }

    @Override
    protected void onDisable() {
        InputManager input = getApplication().getInputManager();
        input.removeListener(this);
        for (String mapping : new String[] {UP, DOWN, BUY, CLOSE}) {
            input.deleteMapping(mapping);
        }
        panel.removeFromParent();
        for (AppState state : pausedWhileOpen) {
            state.setEnabled(true);
        }
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (!isPressed) {
            return;
        }
        switch (name) {
            case UP -> selected = (selected + catalog.size() - 1) % catalog.size();
            case DOWN -> selected = (selected + 1) % catalog.size();
            case BUY -> buySelected();
            case CLOSE -> close();
            default -> { }
        }
        refresh();
    }

    private void buySelected() {
        ItemType item = catalog.get(selected);
        Supplier.OrderResult result = session.order(item.id());
        switch (result) {
            case ORDERED -> {
                message.setColor(new ColorRGBA(0.4f, 0.95f, 0.5f, 1f));
                message.setText("Ordered a box of " + item.name() + ". It arrives at the loading door in "
                        + Supplier.DELIVERY_TICKS / Factory.TICKS_PER_SECOND + " s.");
            }
            case NOT_ENOUGH_MONEY -> {
                message.setColor(new ColorRGBA(1f, 0.4f, 0.35f, 1f));
                message.setText("Not enough money for " + item.name() + ".");
            }
            case NOT_FOR_SALE -> message.setText(item.name() + " can't be ordered.");
        }
    }

    @Override
    public void update(float tpf) {
        refresh();
    }

    private void refresh() {
        int money = session.wallet().balance();
        balance.setText("Balance: $" + money);
        int pending = session.supplier().pendingCount();
        long ticks = session.supplier().ticksUntilNextDelivery(session.factory().currentTick());
        deliveries.setText(pending == 0 ? "No deliveries on the way"
                : pending + " on the way, next in " + (ticks + Factory.TICKS_PER_SECOND - 1) / Factory.TICKS_PER_SECOND + " s");
        for (int i = 0; i < catalog.size(); i++) {
            boolean affordable = session.supplier().boxPrice(catalog.get(i)) <= money;
            ColorRGBA color = i == selected ? SELECTED : (affordable ? NORMAL : DIM);
            nameRows.get(i).setColor(color);
            priceRows.get(i).setColor(color);
            nameRows.get(i).setText((i == selected ? "> " : "  ") + catalog.get(i).name());
        }
    }
}
