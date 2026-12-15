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
import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.progress.Balance;
import com.tinyfactory.core.progress.Contract;
import com.tinyfactory.core.progress.DaySummary;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The end-of-day screen: money in and out, rent, contracts done or failed, XP and level-ups.
 * A button (or Enter/Space) starts the next morning. If the factory was closed for debt, the
 * button quits instead.
 */
public class DaySummaryState extends BaseAppState implements ActionListener {

    private static final String CLICK = "Summary_Click";
    private static final String CONTINUE = "Summary_Continue";
    private static final float WIDTH = 620;
    private static final float HEIGHT = 560;
    private static final float BUTTON_W = 220;
    private static final float BUTTON_H = 48;

    private static final ColorRGBA TEXT = new ColorRGBA(0.88f, 0.92f, 0.96f, 1f);
    private static final ColorRGBA DIM = new ColorRGBA(0.6f, 0.65f, 0.7f, 1f);
    private static final ColorRGBA ACCENT = new ColorRGBA(1f, 0.82f, 0.25f, 1f);
    private static final ColorRGBA GOOD = new ColorRGBA(0.45f, 0.95f, 0.55f, 1f);
    private static final ColorRGBA BAD = new ColorRGBA(1f, 0.45f, 0.4f, 1f);
    private static final ColorRGBA BUTTON = new ColorRGBA(0.16f, 0.55f, 0.30f, 1f);
    private static final ColorRGBA BUTTON_HOVER = new ColorRGBA(0.22f, 0.68f, 0.38f, 1f);

    private final GameSession session;
    private final Runnable onQuit;
    private final List<AppState> closeOnShow;
    private final List<AppState> resumeAfter;
    private final Function<String, String> names;

    private Node panel;
    private BitmapText title;
    private BitmapText money;
    private BitmapText moneyValues;
    private BitmapText contractsText;
    private BitmapText progressText;
    private BitmapText warning;
    private BitmapText buttonLabel;
    private Material buttonMaterial;
    private float buttonX;
    private float buttonY;

    /**
     * @param onQuit      runs when the player clicks Quit after losing the run
     * @param closeOnShow states switched off when the summary appears (computer, bench, walking, E/Q),
     *                    in that order: closing the computer or bench turns walking back on first
     * @param resumeAfter states switched back on for the next morning (walking, E/Q)
     */
    public DaySummaryState(GameSession session, Runnable onQuit, List<AppState> closeOnShow,
                           List<AppState> resumeAfter) {
        this.session = session;
        this.onQuit = onQuit;
        this.closeOnShow = List.copyOf(closeOnShow);
        this.resumeAfter = List.copyOf(resumeAfter);
        this.names = id -> displayName(session.data(), id);
        setEnabled(false);
    }

    /** Shows the latest day's summary. Call from game logic (not from inside a key handler). */
    public void show() {
        setEnabled(true);
    }

    @Override
    protected void initialize(Application app) {
        AssetManager assets = app.getAssetManager();
        BitmapFont font = assets.loadFont("Interface/Fonts/Default.fnt");
        panel = new Node("DaySummary");

        Material bg = new Material(assets, "Common/MatDefs/Misc/Unshaded.j3md");
        bg.setColor("Color", new ColorRGBA(0.05f, 0.07f, 0.1f, 0.95f));
        bg.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
        Geometry background = new Geometry("Background", new Quad(WIDTH, HEIGHT));
        background.setMaterial(bg);
        panel.attachChild(background);

        title = text(font, 30, HEIGHT - 24, ACCENT, 1.6f);
        money = text(font, 30, HEIGHT - 84, TEXT, 1.05f);
        moneyValues = text(font, 0, HEIGHT - 84, TEXT, 1.05f);
        moneyValues.setBox(new Rectangle(0, 0, 200, 300));
        moneyValues.setAlignment(BitmapFont.Align.Right);
        moneyValues.setLocalTranslation(WIDTH - 230, HEIGHT - 84, 1);
        contractsText = text(font, 30, HEIGHT - 250, TEXT, 1f);
        progressText = text(font, 30, 210, TEXT, 1.05f);
        warning = text(font, 30, 150, BAD, 1f);
        warning.setBox(new Rectangle(0, 0, WIDTH - 60, 60));

        buttonX = WIDTH - BUTTON_W - 30;
        buttonY = 28;
        buttonMaterial = new Material(assets, "Common/MatDefs/Misc/Unshaded.j3md");
        buttonMaterial.setColor("Color", BUTTON.clone());
        Geometry button = new Geometry("Button", new Quad(BUTTON_W, BUTTON_H));
        button.setMaterial(buttonMaterial);
        button.setLocalTranslation(buttonX, buttonY, 1);
        panel.attachChild(button);
        buttonLabel = text(font, buttonX, buttonY + BUTTON_H, TEXT, 1.2f);
        buttonLabel.setBox(new Rectangle(0, 0, BUTTON_W, BUTTON_H));
        buttonLabel.setAlignment(BitmapFont.Align.Center);
        buttonLabel.setVerticalAlignment(BitmapFont.VAlign.Center);
        buttonLabel.setLocalTranslation(buttonX, buttonY + BUTTON_H, 2);

        panel.setLocalTranslation((app.getCamera().getWidth() - WIDTH) / 2f,
                (app.getCamera().getHeight() - HEIGHT) / 2f, 5);
    }

    private BitmapText text(BitmapFont font, float x, float y, ColorRGBA color, float scale) {
        BitmapText t = new BitmapText(font);
        t.setSize(font.getCharSet().getRenderedSize() * scale);
        t.setColor(color);
        t.setLocalTranslation(x, y, 1);
        panel.attachChild(t);
        return t;
    }

    @Override
    protected void cleanup(Application app) {
    }

    @Override
    protected void onEnable() {
        for (AppState state : closeOnShow) {
            state.setEnabled(false);
        }
        fill(session.lastSummary());
        ((SimpleApplication) getApplication()).getGuiNode().attachChild(panel);
        InputManager input = getApplication().getInputManager();
        input.addMapping(CLICK, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        input.addMapping(CONTINUE, new KeyTrigger(KeyInput.KEY_RETURN), new KeyTrigger(KeyInput.KEY_SPACE));
        input.addListener(this, CLICK, CONTINUE);
        input.setCursorVisible(true);
    }

    @Override
    protected void onDisable() {
        InputManager input = getApplication().getInputManager();
        input.removeListener(this);
        input.deleteMapping(CLICK);
        input.deleteMapping(CONTINUE);
        panel.removeFromParent();
    }

    private void fill(DaySummary s) {
        title.setText(s.runLost() ? "FACTORY CLOSED" : "END OF DAY " + s.day());
        money.setText("Income (sales and contracts)\nSpent on parts\nRent\nProfit today\nBalance");
        moneyValues.setText("+$" + s.income() + "\n-$" + s.spending() + "\n-$" + s.rent() + "\n"
                + (s.profit() >= 0 ? "+$" : "-$") + Math.abs(s.profit()) + "\n$" + s.balance());

        StringBuilder c = new StringBuilder();
        if (s.completed().isEmpty() && s.failed().isEmpty()) {
            c.append("No contracts today.");
        }
        for (Contract done : s.completed()) {
            c.append("Done:    ").append(done.describe()).append("   +$").append(done.reward())
                    .append("  +").append(done.xp()).append(" XP\n");
        }
        for (Contract failed : s.failed()) {
            c.append("Failed:  ").append(failed.describe()).append("   (").append(failed.delivered())
                    .append("/").append(failed.quantity()).append(" shipped)\n");
        }
        contractsText.setText(c.toString());

        String progress = "XP gained: " + s.xpGained() + "     Level " + s.levelAfter();
        if (s.levelAfter() > s.levelBefore()) {
            progress += "\nLEVEL UP!  Unlocked: " + s.unlocks().stream().map(names).collect(Collectors.joining(", "));
        }
        progressText.setText(progress);
        progressText.setColor(s.levelAfter() > s.levelBefore() ? GOOD : TEXT);

        if (s.runLost()) {
            warning.setText("You ended " + Balance.DEBT_DAYS_TO_LOSE + " days in a row in debt, "
                    + "so the landlord closed the factory. The run is over.");
        } else if (s.daysInDebt() > 0) {
            warning.setText("You're in debt! End tomorrow below $0 and the factory closes. "
                    + "Tomorrow's rent: $" + Balance.rentForDay(s.day() + 1));
        } else {
            warning.setText("Tomorrow's rent: $" + Balance.rentForDay(s.day() + 1));
            warning.setColor(DIM);
            return;
        }
        warning.setColor(BAD);
    }

    @Override
    public void update(float tpf) {
        buttonMaterial.setColor("Color", isOverButton() ? BUTTON_HOVER : BUTTON);
        DaySummary s = session.lastSummary();
        buttonLabel.setText(s.runLost() ? "Quit" : "Start day " + (s.day() + 1));
    }

    private boolean isOverButton() {
        Vector2f cursor = getApplication().getInputManager().getCursorPosition();
        float x = cursor.x - panel.getLocalTranslation().x;
        float y = cursor.y - panel.getLocalTranslation().y;
        return x >= buttonX && x <= buttonX + BUTTON_W && y >= buttonY && y <= buttonY + BUTTON_H;
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (!isPressed || (CLICK.equals(name) && !isOverButton())) {
            return;
        }
        if (session.lastSummary().runLost()) {
            onQuit.run();
            return;
        }
        // Changing states from inside a key handler is done on the next frame.
        getApplication().enqueue(() -> {
            setEnabled(false);
            session.startNextDay();
            resumeAfter.forEach(state -> state.setEnabled(true));
        });
    }

    /** "desk_fan" -> "Desk Fan" (item or machine name, or a tidied id). */
    static String displayName(GameData data, String id) {
        return data.items().stream().filter(i -> i.id().equals(id)).map(ItemType::name).findFirst()
                .or(() -> data.machines().stream().filter(m -> m.id().equals(id)).map(m -> m.name()).findFirst())
                .orElseGet(() -> {
                    String spaced = id.replace('_', ' ');
                    return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
                });
    }
}
