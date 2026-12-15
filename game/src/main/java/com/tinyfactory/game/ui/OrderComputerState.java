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
import com.jme3.scene.Spatial.CullHint;
import com.jme3.scene.shape.Quad;
import com.tinyfactory.core.GameSession;
import com.tinyfactory.core.data.ItemCategory;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.data.LevelSpec;
import com.tinyfactory.core.logistics.Cart;
import com.tinyfactory.core.logistics.Supplier;
import com.tinyfactory.core.progress.Balance;
import com.tinyfactory.core.progress.Contract;
import com.tinyfactory.core.sim.Factory;
import com.tinyfactory.game.Materials;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The computer by the wall, with two tabs, all used with the mouse:
 * <ul>
 *   <li><b>Contracts</b>: today's offers with Accept buttons and progress, the daily special,
 *       and your level.</li>
 *   <li><b>Shop</b>: laid out like a shopping website, a catalogue of parts with - and +
 *       buttons and a cart with the total and a Checkout button in the bottom-right.</li>
 * </ul>
 * E, Tab, Esc or the X button closes it; the cart is kept for next time.
 *
 * <p>Buttons are plain coloured rectangles: each frame the mouse position is checked against
 * them to show hover, and a left click runs the one under the cursor. Buttons belong to a tab
 * (or to no tab, like the tab buttons themselves) and only work while their tab is showing.
 *
 * <p>Opening and closing go through {@code enqueue} because they add and remove key mappings,
 * which mustn't happen while jME is in the middle of handling the key press that caused it.
 */
public class OrderComputerState extends BaseAppState implements ActionListener {

    public enum Tab { CONTRACTS, SHOP }

    private static final String CLICK = "Computer_Click";
    private static final String CLOSE = "Computer_Close";
    private static final String SHIFT = "Computer_Shift";

    private static final float WIDTH = 1040;
    private static final float HEIGHT = 620;
    private static final float ROW_HEIGHT = 36;
    private static final float CART_X = 660;
    private static final float CONTENT_TOP = HEIGHT - 90;

    private static final ColorRGBA PANEL = new ColorRGBA(0.06f, 0.08f, 0.11f, 0.96f);
    private static final ColorRGBA CARD = new ColorRGBA(0.11f, 0.14f, 0.19f, 1f);
    private static final ColorRGBA STRIPE = new ColorRGBA(1f, 1f, 1f, 0.035f);
    private static final ColorRGBA TEXT = new ColorRGBA(0.88f, 0.92f, 0.96f, 1f);
    private static final ColorRGBA DIM = new ColorRGBA(0.55f, 0.6f, 0.66f, 1f);
    private static final ColorRGBA ACCENT = new ColorRGBA(1f, 0.82f, 0.25f, 1f);
    private static final ColorRGBA GOOD = new ColorRGBA(0.45f, 0.95f, 0.55f, 1f);
    private static final ColorRGBA BAD = new ColorRGBA(1f, 0.45f, 0.4f, 1f);
    private static final ColorRGBA BUTTON = new ColorRGBA(0.22f, 0.27f, 0.34f, 1f);
    private static final ColorRGBA BUTTON_HOVER = new ColorRGBA(0.32f, 0.39f, 0.48f, 1f);
    private static final ColorRGBA GREEN = new ColorRGBA(0.16f, 0.55f, 0.30f, 1f);
    private static final ColorRGBA GREEN_HOVER = new ColorRGBA(0.22f, 0.68f, 0.38f, 1f);
    private static final ColorRGBA TAB_ACTIVE = new ColorRGBA(0.85f, 0.65f, 0.15f, 1f);
    private static final ColorRGBA DISABLED = new ColorRGBA(0.18f, 0.2f, 0.23f, 1f);

    private final GameSession session;
    private final AppState[] pausedWhileOpen;
    private final Cart cart = new Cart();
    private final List<ItemType> catalog = new ArrayList<>();
    private final List<Button> buttons = new ArrayList<>();
    private final List<BitmapText> quantityTexts = new ArrayList<>();
    private final List<BitmapText> nameTexts = new ArrayList<>();
    private final List<Button[]> rowButtons = new ArrayList<>();
    private boolean shiftHeld;
    private Tab tab = Tab.CONTRACTS;

    private BitmapFont font;
    private Node panel;
    private Node shopContent;
    private Node contractsContent;
    private Button contractsTabButton;
    private Button shopTabButton;
    private BitmapText balance;
    private BitmapText deliveries;
    private BitmapText message;

    // Shop tab
    private BitmapText cartNames;
    private BitmapText cartPrices;
    private BitmapText totalText;
    private BitmapText afterText;
    private Button checkoutButton;

    // Contracts tab
    private BitmapText specialText;
    private BitmapText levelText;
    private final List<ContractRow> contractRows = new ArrayList<>();

    /** @param pausedWhileOpen states (player movement, interaction) switched off while the screen is up */
    public OrderComputerState(GameSession session, AppState... pausedWhileOpen) {
        this.session = session;
        this.pausedWhileOpen = pausedWhileOpen;
        setEnabled(false);
    }

    public void open() {
        setEnabledSafely(true);
    }

    public void open(Tab startTab) {
        tab = startTab;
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
            if (item.category() == ItemCategory.PART || item.category() == ItemCategory.EQUIPMENT) {
                catalog.add(item);
            }
        }

        panel = new Node("OrderComputer");
        panel.attachChild(rect(assets, 0, 0, WIDTH, HEIGHT, PANEL, 0));
        float top = HEIGHT - 20;

        // Header: title, tabs, balance, close
        panel.attachChild(text("SUPPLY TERMINAL", 24, top, ACCENT, 1.35f));
        contractsTabButton = addButton(assets, panel, null, 260, HEIGHT - 56, 140, 34, "Contracts",
                BUTTON, BUTTON_HOVER, () -> tab = Tab.CONTRACTS);
        shopTabButton = addButton(assets, panel, null, 410, HEIGHT - 56, 140, 34, "Shop",
                BUTTON, BUTTON_HOVER, () -> tab = Tab.SHOP);
        balance = text("", 0, top, TEXT, 1.15f);
        rightAlign(balance, WIDTH - 70);
        panel.attachChild(balance);
        deliveries = text("", 0, top - 30, DIM, 0.9f);
        rightAlign(deliveries, WIDTH - 70);
        panel.attachChild(deliveries);
        addButton(assets, panel, null, WIDTH - 52, HEIGHT - 50, 34, 30, "X", BUTTON, BUTTON_HOVER, this::close);

        shopContent = new Node("ShopTab");
        contractsContent = new Node("ContractsTab");
        panel.attachChild(shopContent);
        panel.attachChild(contractsContent);
        buildShop(assets);
        buildContracts(assets);

        message = text("", 24, 34, TEXT, 0.95f);
        panel.attachChild(message);

        panel.setLocalTranslation((app.getCamera().getWidth() - WIDTH) / 2f,
                (app.getCamera().getHeight() - HEIGHT) / 2f, 0);
    }

    private void buildShop(AssetManager assets) {
        Node tabNode = shopContent;
        float headerY = CONTENT_TOP;
        tabNode.attachChild(text("Item", 52, headerY, DIM, 0.95f));
        tabNode.attachChild(text("Price", 330, headerY, DIM, 0.95f));
        tabNode.attachChild(text("Amount", 486, headerY, DIM, 0.95f));
        float row = 32;
        for (int i = 0; i < catalog.size(); i++) {
            ItemType item = catalog.get(i);
            float rowBottom = headerY - 20 - (i + 1) * row;
            if (i % 2 == 0) {
                tabNode.attachChild(rect(assets, 16, rowBottom, CART_X - 32, row, STRIPE, 0.5f));
            }
            float textY = rowBottom + row - 6;
            tabNode.attachChild(rect(assets, 24, rowBottom + 7, 18, 18, Materials.hex(item.color()), 1));
            BitmapText name = text(item.name(), 52, textY, TEXT, 1f);
            nameTexts.add(name);
            tabNode.attachChild(name);
            boolean equipment = item.category() == ItemCategory.EQUIPMENT;
            tabNode.attachChild(text("$" + item.price() + (equipment ? "" : " each"), 330, textY, TEXT, 1f));

            Button minus = addButton(assets, tabNode, Tab.SHOP, 470, rowBottom + 3, 34, 26, "-", BUTTON, BUTTON_HOVER,
                    () -> changeAmount(item, -1));
            BitmapText qty = text("0", 504, textY, TEXT, 1f);
            qty.setBox(new Rectangle(0, 0, 48, 20));
            qty.setAlignment(BitmapFont.Align.Center);
            quantityTexts.add(qty);
            tabNode.attachChild(qty);
            Button plus = addButton(assets, tabNode, Tab.SHOP, 552, rowBottom + 3, 34, 26, "+", BUTTON, BUTTON_HOVER,
                    () -> changeAmount(item, 1));
            rowButtons.add(new Button[] {minus, plus});
        }

        float cartTop = headerY + 14;
        tabNode.attachChild(rect(assets, CART_X, 60, WIDTH - CART_X - 20, cartTop - 60, CARD, 0.5f));
        tabNode.attachChild(text("Your cart", CART_X + 18, cartTop - 14, ACCENT, 1.15f));
        cartNames = text("", CART_X + 18, cartTop - 50, TEXT, 1f);
        tabNode.attachChild(cartNames);
        cartPrices = text("", 0, cartTop - 50, TEXT, 1f);
        rightAlign(cartPrices, WIDTH - 38);
        tabNode.attachChild(cartPrices);

        totalText = text("", CART_X + 18, 190, TEXT, 1.25f);
        tabNode.attachChild(totalText);
        afterText = text("", CART_X + 18, 158, DIM, 0.95f);
        tabNode.attachChild(afterText);

        addButton(assets, tabNode, Tab.SHOP, CART_X + 18, 74, 110, 44, "Clear", BUTTON, BUTTON_HOVER, () -> {
            cart.clear();
            showMessage("", TEXT);
        });
        checkoutButton = addButton(assets, tabNode, Tab.SHOP, WIDTH - 218, 74, 180, 44, "Checkout",
                GREEN, GREEN_HOVER, this::checkout);
    }

    private void buildContracts(AssetManager assets) {
        Node tabNode = contractsContent;
        specialText = text("", 24, CONTENT_TOP, ACCENT, 1.1f);
        tabNode.attachChild(specialText);
        levelText = text("", 24, CONTENT_TOP - 30, DIM, 0.95f);
        tabNode.attachChild(levelText);

        float cardHeight = 92;
        for (int i = 0; i < Balance.CONTRACTS_PER_DAY; i++) {
            float bottom = CONTENT_TOP - 80 - (i + 1) * (cardHeight + 14);
            ContractRow row = new ContractRow();
            tabNode.attachChild(rect(assets, 20, bottom, WIDTH - 40, cardHeight, CARD, 0.5f));
            row.swatch = rect(assets, 36, bottom + cardHeight - 40, 24, 24, ColorRGBA.White, 1);
            tabNode.attachChild(row.swatch);
            row.title = text("", 74, bottom + cardHeight - 16, TEXT, 1.2f);
            row.details = text("", 74, bottom + cardHeight - 48, DIM, 1f);
            row.status = text("", 0, bottom + cardHeight - 20, TEXT, 1f);
            rightAlign(row.status, WIDTH - 240);
            tabNode.attachChild(row.title);
            tabNode.attachChild(row.details);
            tabNode.attachChild(row.status);
            final int index = i;
            row.button = addButton(assets, tabNode, Tab.CONTRACTS, WIDTH - 210, bottom + 24, 160, 44, "Accept",
                    GREEN, GREEN_HOVER, () -> acceptContract(index));
            contractRows.add(row);
        }
        tabNode.attachChild(text("Accept the jobs you can finish today. Unfinished contracts pay nothing at 18:00. "
                + "Shipped products always earn their price too.", 24, 96, DIM, 0.85f));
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

    private Button addButton(AssetManager assets, Node parent, Tab owner, float x, float y, float w, float h,
                             String label, ColorRGBA normal, ColorRGBA hover, Runnable action) {
        Geometry bg = rect(assets, x, y, w, h, normal, 1);
        BitmapText text = text(label, x, y + h, TEXT, h >= 40 ? 1.2f : 1.1f);
        text.setBox(new Rectangle(0, 0, w, h));
        text.setAlignment(BitmapFont.Align.Center);
        text.setVerticalAlignment(BitmapFont.VAlign.Center);
        parent.attachChild(bg);
        parent.attachChild(text);
        Button button = new Button(owner, x, y, w, h, bg.getMaterial(), text, normal, hover, action);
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
        input.addMapping(SHIFT, new KeyTrigger(KeyInput.KEY_LSHIFT), new KeyTrigger(KeyInput.KEY_RSHIFT));
        input.addListener(this, CLICK, CLOSE, SHIFT);
        input.setCursorVisible(true);
        shiftHeld = false;
        showMessage("", TEXT);
        refresh();
    }

    @Override
    protected void onDisable() {
        InputManager input = getApplication().getInputManager();
        input.removeListener(this);
        input.deleteMapping(CLICK);
        input.deleteMapping(CLOSE);
        input.deleteMapping(SHIFT);
        panel.removeFromParent();
        for (AppState state : pausedWhileOpen) {
            state.setEnabled(true);
        }
    }

    // ---- input -------------------------------------------------------------------------

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (SHIFT.equals(name)) {
            shiftHeld = isPressed;
            return;
        }
        if (!isPressed) {
            return;
        }
        if (CLOSE.equals(name)) {
            close();
        } else if (CLICK.equals(name)) {
            Button hit = buttonUnderCursor();
            if (hit != null) {
                hit.action.run(); // a greyed-out button still runs, to explain why it can't
            }
        }
        refresh();
    }

    private Button buttonUnderCursor() {
        Vector2f cursor = getApplication().getInputManager().getCursorPosition();
        float x = cursor.x - panel.getLocalTranslation().x;
        float y = cursor.y - panel.getLocalTranslation().y;
        for (Button b : buttons) {
            boolean showing = b.owner == null || b.owner == tab;
            if (showing && x >= b.x && x <= b.x + b.w && y >= b.y && y <= b.y + b.h) {
                return b;
            }
        }
        return null;
    }

    /** + and - change the amount by 1, or by 10 with Shift held. Locked items explain their level. */
    private void changeAmount(ItemType item, int direction) {
        if (!session.progression().canBuy(item)) {
            showMessage(item.name() + " unlocks at level " + session.progression().levelToBuy(item), BAD);
            return;
        }
        int step = shiftHeld ? 10 : 1;
        if (direction > 0) {
            if (cart.add(item, step) == 0) {
                showMessage("Up to " + Cart.maxFor(item) + " " + item.name() + " per order", BAD);
            }
        } else {
            cart.remove(item, step);
        }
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
            case LOCKED -> showMessage("Something in the cart needs a higher level.", BAD);
        }
    }

    private void acceptContract(int index) {
        List<Contract> today = session.contracts().contracts();
        if (index >= today.size()) {
            return;
        }
        Contract c = today.get(index);
        if (session.acceptContract(c)) {
            showMessage("Accepted: " + c.describe() + " by 18:00.", GOOD);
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
            if (b == contractsTabButton && tab == Tab.CONTRACTS || b == shopTabButton && tab == Tab.SHOP) {
                color = TAB_ACTIVE;
            }
            b.material.setColor("Color", color);
        }
        refresh();
    }

    private void refresh() {
        shopContent.setCullHint(tab == Tab.SHOP ? CullHint.Inherit : CullHint.Always);
        contractsContent.setCullHint(tab == Tab.CONTRACTS ? CullHint.Inherit : CullHint.Always);

        int money = session.wallet().balance();
        balance.setText("Balance: $" + money);
        int pending = session.supplier().pendingCount();
        long ticks = session.supplier().ticksUntilNextDelivery(session.factory().currentTick());
        deliveries.setText(pending == 0 ? "No deliveries on the way"
                : pending + (pending == 1 ? " box" : " boxes") + " on the way, next in "
                + (ticks + Factory.TICKS_PER_SECOND - 1) / Factory.TICKS_PER_SECOND + " s");

        if (tab == Tab.SHOP) {
            refreshShop(money);
        } else {
            refreshContracts();
        }
    }

    private void refreshShop(int money) {
        for (int i = 0; i < catalog.size(); i++) {
            ItemType item = catalog.get(i);
            boolean buyable = session.progression().canBuy(item);
            int qty = cart.quantity(item);
            int level = session.progression().levelToBuy(item);
            quantityTexts.get(i).setText(buyable ? String.valueOf(qty)
                    : level == Integer.MAX_VALUE ? "-" : "Lv " + level);
            quantityTexts.get(i).setColor(qty > 0 ? ACCENT : DIM);
            nameTexts.get(i).setColor(buyable ? TEXT : DIM);
            for (Button b : rowButtons.get(i)) {
                b.enabled = buyable;
            }
        }

        StringBuilder names = new StringBuilder();
        StringBuilder prices = new StringBuilder();
        for (Map.Entry<ItemType, Integer> line : cart.lines().entrySet()) {
            names.append(line.getValue()).append(" x  ").append(line.getKey().name()).append('\n');
            prices.append('$').append(session.supplier().linePrice(line.getKey(), line.getValue())).append('\n');
        }
        cartNames.setText(cart.isEmpty() ? "Nothing yet" : names.toString());
        cartNames.setColor(cart.isEmpty() ? DIM : TEXT);
        cartPrices.setText(prices.toString());

        int total = session.supplier().total(cart);
        totalText.setText("Total:  $" + total);
        boolean affordable = total <= money;
        int boxes = cart.totalBoxes();
        afterText.setText(cart.isEmpty() ? "Shift-click + or - to change by 10" : (affordable
                ? "Balance after: $" + (money - total)
                : "You're $" + (total - money) + " short")
                + "      Arrives in " + boxes + (boxes == 1 ? " box" : " boxes"));
        afterText.setColor(affordable ? DIM : BAD);
        checkoutButton.enabled = !cart.isEmpty() && affordable;
    }

    private void refreshContracts() {
        ItemType special = session.special();
        specialText.setText(special == null
                ? "Day " + session.clock().day() + ": no special today. Specials start tomorrow."
                : "Today's special: " + special.name() + " sells for +"
                + Math.round(Balance.SPECIAL_BONUS * 100) + "% ($"
                + session.shipping().priceFor(special, 1) + " each, and bigger contract rewards)");

        int next = session.progression().xpForNextLevel();
        String nextUnlocks = "";
        if (next >= 0) {
            LevelSpec nextLevel = session.data().levels().get(session.progression().level());
            nextUnlocks = "   Next level unlocks: " + nextLevel.unlocks().stream()
                    .map(this::displayName).collect(Collectors.joining(", "));
        }
        levelText.setText("Level " + session.progression().level() + "   XP " + session.progression().xp()
                + (next >= 0 ? " / " + next : " (max)") + nextUnlocks);

        List<Contract> today = session.contracts().contracts();
        for (int i = 0; i < contractRows.size(); i++) {
            ContractRow row = contractRows.get(i);
            if (i >= today.size()) {
                row.title.setText("");
                row.details.setText("");
                row.status.setText("");
                row.button.enabled = false;
                continue;
            }
            Contract c = today.get(i);
            row.swatch.getMaterial().setColor("Color", Materials.hex(c.product().color()));
            row.title.setText("Deliver " + c.describe() + " by 18:00");
            row.details.setText("Reward $" + c.reward() + "  +  " + c.xp() + " XP"
                    + (c.product().equals(special) ? "   (special!)" : ""));
            switch (c.state()) {
                case OFFERED -> {
                    row.status.setText("");
                    row.button.label.setText("Accept");
                    row.button.enabled = session.phase() == GameSession.Phase.WORKING;
                }
                case ACCEPTED -> {
                    row.status.setText("Shipped " + c.delivered() + " / " + c.quantity());
                    row.status.setColor(TEXT);
                    row.button.label.setText("Accepted");
                    row.button.enabled = false;
                }
                case COMPLETED -> {
                    row.status.setText("Done! Paid $" + c.reward());
                    row.status.setColor(GOOD);
                    row.button.label.setText("Completed");
                    row.button.enabled = false;
                }
                case FAILED -> {
                    row.status.setText("Failed");
                    row.status.setColor(BAD);
                    row.button.label.setText("Failed");
                    row.button.enabled = false;
                }
            }
        }
    }

    /** "desk_fan" -> "Desk Fan" (item or machine name, or a tidied id). */
    private String displayName(String id) {
        return session.data().items().stream().filter(i -> i.id().equals(id)).map(ItemType::name).findFirst()
                .or(() -> session.data().machines().stream().filter(m -> m.id().equals(id))
                        .map(m -> m.name()).findFirst())
                .orElseGet(() -> {
                    String spaced = id.replace('_', ' ');
                    return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
                });
    }

    /** A clickable rectangle, in panel coordinates. */
    private static final class Button {
        final Tab owner;
        final float x;
        final float y;
        final float w;
        final float h;
        final Material material;
        final BitmapText label;
        final ColorRGBA normal;
        final ColorRGBA hover;
        final Runnable action;
        boolean enabled = true;

        Button(Tab owner, float x, float y, float w, float h, Material material, BitmapText label,
               ColorRGBA normal, ColorRGBA hover, Runnable action) {
            this.owner = owner;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.material = material;
            this.label = label;
            this.normal = normal;
            this.hover = hover;
            this.action = action;
        }
    }

    private static final class ContractRow {
        Geometry swatch;
        BitmapText title;
        BitmapText details;
        BitmapText status;
        Button button;
    }
}
