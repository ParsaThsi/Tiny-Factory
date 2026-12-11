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
import com.tinyfactory.core.data.ItemCategory;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.logistics.Cart;
import com.tinyfactory.core.logistics.Supplier;
import com.tinyfactory.core.sim.Factory;
import com.tinyfactory.game.Materials;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The order computer's screen, laid out like a shopping website: a catalogue of parts on the
 * left with - and + buttons, and a cart on the right listing the order and its total, with a
 * Checkout button in the bottom-right corner. Everything is done with the mouse.
 * E, Tab, Esc or the X button closes it; the cart is kept for next time.
 *
 * <p>Buttons are plain coloured rectangles: each frame the mouse position is checked against
 * them to show hover, and a left click runs the one under the cursor.
 *
 * <p>Opening and closing go through {@code enqueue} because they add and remove key mappings,
 * which mustn't happen while jME is in the middle of handling the key press that caused it.
 */
public class OrderComputerState extends BaseAppState implements ActionListener {

    private static final String CLICK = "Computer_Click";
    private static final String CLOSE = "Computer_Close";

    private static final float WIDTH = 1040;
    private static final float HEIGHT = 620;
    private static final float ROW_HEIGHT = 36;
    private static final float CART_X = 660;

    private static final ColorRGBA PANEL = new ColorRGBA(0.06f, 0.08f, 0.11f, 0.96f);
    private static final ColorRGBA CART_BG = new ColorRGBA(0.11f, 0.14f, 0.19f, 1f);
    private static final ColorRGBA STRIPE = new ColorRGBA(1f, 1f, 1f, 0.035f);
    private static final ColorRGBA TEXT = new ColorRGBA(0.88f, 0.92f, 0.96f, 1f);
    private static final ColorRGBA DIM = new ColorRGBA(0.55f, 0.6f, 0.66f, 1f);
    private static final ColorRGBA ACCENT = new ColorRGBA(1f, 0.82f, 0.25f, 1f);
    private static final ColorRGBA GOOD = new ColorRGBA(0.45f, 0.95f, 0.55f, 1f);
    private static final ColorRGBA BAD = new ColorRGBA(1f, 0.45f, 0.4f, 1f);
    private static final ColorRGBA BUTTON = new ColorRGBA(0.22f, 0.27f, 0.34f, 1f);
    private static final ColorRGBA BUTTON_HOVER = new ColorRGBA(0.32f, 0.39f, 0.48f, 1f);
    private static final ColorRGBA CHECKOUT = new ColorRGBA(0.16f, 0.55f, 0.30f, 1f);
    private static final ColorRGBA CHECKOUT_HOVER = new ColorRGBA(0.22f, 0.68f, 0.38f, 1f);
    private static final ColorRGBA DISABLED = new ColorRGBA(0.18f, 0.2f, 0.23f, 1f);

    private final GameSession session;
    private final AppState[] pausedWhileOpen;
    private final Cart cart = new Cart();
    private final List<ItemType> catalog = new ArrayList<>();
    private final List<Button> buttons = new ArrayList<>();
    private final List<BitmapText> quantityTexts = new ArrayList<>();

    private BitmapFont font;
    private Node panel;
    private BitmapText balance;
    private BitmapText deliveries;
    private BitmapText cartNames;
    private BitmapText cartPrices;
    private BitmapText totalText;
    private BitmapText afterText;
    private BitmapText message;
    private Button checkoutButton;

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

    /** The cart, e.g. for demos. */
    public Cart cart() {
        return cart;
    }

    // ---- building the screen -----------------------------------------------------------

    @Override
    protected void initialize(Application app) {
        AssetManager assets = app.getAssetManager();
        font = assets.loadFont("Interface/Fonts/Default.fnt");
        for (ItemType item : session.data().items()) {
            if (item.category() == ItemCategory.PART) {
                catalog.add(item);
            }
        }

        panel = new Node("OrderComputer");
        panel.attachChild(rect(assets, 0, 0, WIDTH, HEIGHT, PANEL, 0));
        float top = HEIGHT - 20;

        // Header
        panel.attachChild(text("PARTS WHOLESALE", 24, top, ACCENT, 1.35f));
        panel.attachChild(text("Boxes arrive at the loading door "
                + Supplier.DELIVERY_TICKS / Factory.TICKS_PER_SECOND + " s after checkout", 24, top - 30, DIM, 0.9f));
        balance = text("", 0, top, TEXT, 1.15f);
        rightAlign(balance, WIDTH - 70);
        panel.attachChild(balance);
        deliveries = text("", 0, top - 30, DIM, 0.9f);
        rightAlign(deliveries, WIDTH - 70);
        panel.attachChild(deliveries);
        addButton(assets, WIDTH - 52, HEIGHT - 50, 34, 30, "X", BUTTON, BUTTON_HOVER, this::close);

        // Catalogue
        float headerY = top - 70;
        panel.attachChild(text("Part", 52, headerY, DIM, 0.95f));
        panel.attachChild(text("Box of 10", 330, headerY, DIM, 0.95f));
        panel.attachChild(text("Boxes", 488, headerY, DIM, 0.95f));
        for (int i = 0; i < catalog.size(); i++) {
            ItemType item = catalog.get(i);
            float rowBottom = headerY - 28 - (i + 1) * ROW_HEIGHT;
            if (i % 2 == 0) {
                panel.attachChild(rect(assets, 16, rowBottom, CART_X - 32, ROW_HEIGHT, STRIPE, 0.5f));
            }
            float textY = rowBottom + ROW_HEIGHT - 8;
            panel.attachChild(rect(assets, 24, rowBottom + 9, 18, 18, Materials.hex(item.color()), 1));
            panel.attachChild(text(item.name(), 52, textY, TEXT, 1f));
            panel.attachChild(text("$" + session.supplier().boxPrice(item), 330, textY, TEXT, 1f));

            addButton(assets, 470, rowBottom + 5, 34, 26, "-", BUTTON, BUTTON_HOVER, () -> cart.remove(item));
            BitmapText qty = text("0", 504, textY, TEXT, 1f);
            qty.setBox(new Rectangle(0, 0, 48, 20));
            qty.setAlignment(BitmapFont.Align.Center);
            quantityTexts.add(qty);
            panel.attachChild(qty);
            addButton(assets, 552, rowBottom + 5, 34, 26, "+", BUTTON, BUTTON_HOVER, () -> {
                if (!cart.add(item)) {
                    showMessage("Up to " + Cart.MAX_BOXES_PER_ITEM + " boxes of one part per order", BAD);
                }
            });
        }

        // Cart
        float cartTop = headerY + 14;
        panel.attachChild(rect(assets, CART_X, 20, WIDTH - CART_X - 20, cartTop - 20, CART_BG, 0.5f));
        panel.attachChild(text("Your cart", CART_X + 18, cartTop - 14, ACCENT, 1.15f));
        cartNames = text("", CART_X + 18, cartTop - 50, TEXT, 1f);
        panel.attachChild(cartNames);
        cartPrices = text("", 0, cartTop - 50, TEXT, 1f);
        rightAlign(cartPrices, WIDTH - 38);
        panel.attachChild(cartPrices);

        totalText = text("", CART_X + 18, 168, TEXT, 1.25f);
        panel.attachChild(totalText);
        afterText = text("", CART_X + 18, 136, DIM, 0.95f);
        panel.attachChild(afterText);
        message = text("", CART_X + 18, 108, TEXT, 0.9f);
        panel.attachChild(message);

        addButton(assets, CART_X + 18, 34, 110, 44, "Clear", BUTTON, BUTTON_HOVER, () -> {
            cart.clear();
            showMessage("", TEXT);
        });
        checkoutButton = addButton(assets, WIDTH - 218, 34, 180, 44, "Checkout", CHECKOUT, CHECKOUT_HOVER,
                this::checkout);

        panel.setLocalTranslation((app.getCamera().getWidth() - WIDTH) / 2f,
                (app.getCamera().getHeight() - HEIGHT) / 2f, 0);
    }

    private Geometry rect(AssetManager assets, float x, float y, float w, float h, ColorRGBA color, float z) {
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

    /** Makes the text's right edge sit at {@code rightEdge}. */
    private static void rightAlign(BitmapText t, float rightEdge) {
        float width = 400;
        t.setBox(new Rectangle(0, 0, width, 400));
        t.setAlignment(BitmapFont.Align.Right);
        t.setLocalTranslation(rightEdge - width, t.getLocalTranslation().y, 2);
    }

    private Button addButton(AssetManager assets, float x, float y, float w, float h, String label,
                             ColorRGBA normal, ColorRGBA hover, Runnable action) {
        Geometry bg = rect(assets, x, y, w, h, normal, 1);
        BitmapText text = text(label, x, y + h, TEXT, h >= 40 ? 1.2f : 1.1f);
        text.setBox(new Rectangle(0, 0, w, h));
        text.setAlignment(BitmapFont.Align.Center);
        text.setVerticalAlignment(BitmapFont.VAlign.Center);
        panel.attachChild(bg);
        panel.attachChild(text);
        Button button = new Button(x, y, w, h, bg.getMaterial(), normal, hover, action);
        buttons.add(button);
        return button;
    }

    // ---- opening and closing -----------------------------------------------------------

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
        input.addMapping(CLICK, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        input.addMapping(CLOSE, new KeyTrigger(KeyInput.KEY_E), new KeyTrigger(KeyInput.KEY_TAB));
        input.addListener(this, CLICK, CLOSE);
        input.setCursorVisible(true);
        showMessage("", TEXT);
        refresh();
    }

    @Override
    protected void onDisable() {
        InputManager input = getApplication().getInputManager();
        input.removeListener(this);
        input.deleteMapping(CLICK);
        input.deleteMapping(CLOSE);
        panel.removeFromParent();
        for (AppState state : pausedWhileOpen) {
            state.setEnabled(true);
        }
    }

    // ---- input -------------------------------------------------------------------------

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
                hit.action.run(); // a greyed-out Checkout still runs, to explain why it can't
            }
        }
        refresh();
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

    private void checkout() {
        int total = session.supplier().total(cart);
        int boxes = cart.totalBoxes();
        switch (session.checkout(cart)) {
            case ORDERED -> showMessage("Order placed: " + boxes + (boxes == 1 ? " box" : " boxes")
                    + " for $" + total + ". On the way!", GOOD);
            case EMPTY_CART -> showMessage("Your cart is empty. Use + to add parts.", BAD);
            case NOT_ENOUGH_MONEY -> showMessage("Not enough money: remove something from the cart.", BAD);
            case NOT_FOR_SALE -> showMessage("Something in the cart can't be ordered.", BAD);
        }
    }

    private void showMessage(String text, ColorRGBA color) {
        message.setColor(color);
        message.setText(text);
    }

    // ---- every frame -------------------------------------------------------------------

    @Override
    public void update(float tpf) {
        Button hovered = buttonUnderCursor();
        for (Button b : buttons) {
            ColorRGBA color = !b.enabled ? DISABLED : (b == hovered ? b.hover : b.normal);
            b.material.setColor("Color", color);
        }
        refresh();
    }

    private void refresh() {
        int money = session.wallet().balance();
        balance.setText("Balance: $" + money);
        int pending = session.supplier().pendingCount();
        long ticks = session.supplier().ticksUntilNextDelivery(session.factory().currentTick());
        deliveries.setText(pending == 0 ? "No deliveries on the way"
                : pending + (pending == 1 ? " box" : " boxes") + " on the way, next in "
                + (ticks + Factory.TICKS_PER_SECOND - 1) / Factory.TICKS_PER_SECOND + " s");

        for (int i = 0; i < catalog.size(); i++) {
            int qty = cart.quantity(catalog.get(i));
            quantityTexts.get(i).setText(String.valueOf(qty));
            quantityTexts.get(i).setColor(qty > 0 ? ACCENT : DIM);
        }

        StringBuilder names = new StringBuilder();
        StringBuilder prices = new StringBuilder();
        for (Map.Entry<ItemType, Integer> line : cart.lines().entrySet()) {
            names.append(line.getValue()).append(" x  ").append(line.getKey().name()).append('\n');
            prices.append('$').append(session.supplier().boxPrice(line.getKey()) * line.getValue()).append('\n');
        }
        cartNames.setText(cart.isEmpty() ? "Nothing yet" : names.toString());
        cartNames.setColor(cart.isEmpty() ? DIM : TEXT);
        cartPrices.setText(prices.toString());

        int total = session.supplier().total(cart);
        totalText.setText("Total:  $" + total);
        boolean affordable = total <= money;
        afterText.setText(cart.isEmpty() ? "" : affordable
                ? "Balance after: $" + (money - total)
                : "You're $" + (total - money) + " short");
        afterText.setColor(affordable ? DIM : BAD);
        checkoutButton.enabled = !cart.isEmpty() && affordable;
    }

    /** A clickable rectangle, in panel coordinates. */
    private static final class Button {
        final float x;
        final float y;
        final float w;
        final float h;
        final Material material;
        final ColorRGBA normal;
        final ColorRGBA hover;
        final Runnable action;
        boolean enabled = true;

        Button(float x, float y, float w, float h, Material material, ColorRGBA normal, ColorRGBA hover,
               Runnable action) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.material = material;
            this.normal = normal;
            this.hover = hover;
            this.action = action;
        }
    }
}
