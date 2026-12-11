package com.tinyfactory.game;

import com.jme3.app.SimpleApplication;
import com.jme3.app.StatsAppState;
import com.jme3.app.state.ScreenshotAppState;
import com.jme3.audio.AudioListenerState;
import com.jme3.font.BitmapText;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Node;
import com.jme3.shadow.DirectionalLightShadowRenderer;
import com.jme3.shadow.EdgeFilteringMode;
import com.jme3.system.AppSettings;
import com.tinyfactory.core.FactoryGrid;
import com.tinyfactory.core.GameSession;
import com.tinyfactory.core.Vec2;
import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.logistics.Supplier;
import com.tinyfactory.core.sim.Direction;
import com.tinyfactory.core.sim.Factory;
import com.tinyfactory.core.sim.FactoryListener;
import com.tinyfactory.core.sim.GridPos;
import com.tinyfactory.core.sim.Item;
import com.tinyfactory.core.sim.ShippingDock;
import com.tinyfactory.game.interact.Hands;
import com.tinyfactory.game.interact.Interactable;
import com.tinyfactory.game.interact.Interactables;
import com.tinyfactory.game.interact.InteractionState;
import com.tinyfactory.game.interact.MachineInteractable;
import com.tinyfactory.game.interact.WorldBoxes;
import com.tinyfactory.game.ui.OrderComputerState;

import java.io.File;

/**
 * Entry point. Milestone M3: order parts at the computer, carry the delivered boxes and
 * restock a machine with them.
 *
 * <p>Controls: WASD move, Shift sprint, mouse look, E interact, Q put down, Esc quit.
 *
 * <p>Screenshot mode: {@code -Dtf.screenshot=<folder>} saves one screenshot and exits;
 * {@code -Dtf.screenshotAt=<seconds>} picks when, {@code -Dtf.yaw} / {@code -Dtf.pitch} (degrees)
 * aim the camera. Player movement is off in this mode.
 * {@code -Dtf.demo=boxes} orders three boxes at start; {@code -Dtf.demo=computer} opens the
 * order computer.
 */
public class TinyFactoryApp extends SimpleApplication {

    private static final float SCREENSHOT_AT = Float.parseFloat(System.getProperty("tf.screenshotAt", "7"));
    private static final String ESCAPE = "App_Escape";

    private GameSession session;
    private OrderComputerState orderComputer;
    private BitmapText hud;
    private String shownHud = "";
    private int shippedTotal;

    private ScreenshotAppState screenshots;
    private float elapsed;
    private boolean screenshotTaken;

    public TinyFactoryApp() {
        // Default states minus jME's FlyCamAppState: we use our own first-person controller.
        super(new StatsAppState(), new AudioListenerState());
    }

    public static void main(String[] args) {
        AppSettings settings = new AppSettings(true);
        settings.setTitle("Tiny Factory");
        settings.setResolution(1280, 720);
        settings.setVSync(true);
        settings.setSamples(4); // anti-aliasing

        TinyFactoryApp app = new TinyFactoryApp();
        app.setSettings(settings);
        app.setShowSettings(false); // skip jME's startup settings dialog
        app.start();
    }

    @Override
    public void simpleInitApp() {
        setDisplayStatView(false);
        setDisplayFps(false);

        FactoryGrid grid = new FactoryGrid(10, 8); // Garage Unit size from the design doc
        WorldCoords coords = new WorldCoords(grid);
        GameData data = GameData.loadDefault();
        session = new GameSession(data, grid);

        viewPort.setBackgroundColor(new ColorRGBA(0.55f, 0.70f, 0.85f, 1f));
        cam.setFrustumPerspective(70f, (float) cam.getWidth() / cam.getHeight(), 0.05f, 200f);

        // Everything the player can aim at lives under "world". The held box and the
        // floor grid lines live outside it so raycasts skip them.
        Node world = new Node("World");
        rootNode.attachChild(world);
        FactoryScene scene = new FactoryScene(assetManager, grid, coords);
        world.attachChild(scene.buildBuilding());
        rootNode.attachChild(scene.gridLines());

        Interactables interactables = new Interactables();
        Hands hands = new Hands(rootNode);
        WorldBoxes boxes = new WorldBoxes(assetManager, grid, coords, interactables);
        world.attachChild(boxes.root());
        session.supplier().onDelivery(boxes::spawnDelivered);

        // Spawn just inside the loading door, facing into the factory (towards -Z).
        Vec2 spawn = new Vec2(grid.width() / 2f, grid.depth() - 0.6f);
        PlayerControlState player = new PlayerControlState(grid, coords, spawn, FastMath.PI);
        stateManager.attach(player);

        InteractionState interaction = new InteractionState(world, interactables, hands, boxes, player, grid);
        stateManager.attach(interaction);
        orderComputer = new OrderComputerState(session, player, interaction);
        stateManager.attach(orderComputer);

        FactoryView view = new FactoryView(assetManager, session.factory(), coords, interactables,
                building -> new MachineInteractable(building, data, interaction::toast));
        world.attachChild(view.root());
        session.factory().addListener(view);
        session.factory().addListener(new FactoryListener() {
            @Override
            public void itemShipped(Item item, ShippingDock dock) {
                shippedTotal++;
            }
        });

        addProps(scene, world, grid, interactables, interaction);
        addStarterMachines();
        stateManager.attach(new FactorySimState(session, view));

        addLights();
        addHud();
        setUpEscapeKey();

        if (setUpScreenshotMode()) {
            player.setEnabled(false); // keep the spawn view; ignore the real mouse
            float yawDeg = Float.parseFloat(System.getProperty("tf.yaw", "180"));
            float pitchDeg = Float.parseFloat(System.getProperty("tf.pitch", "0"));
            player.setLook(yawDeg * FastMath.DEG_TO_RAD, pitchDeg * FastMath.DEG_TO_RAD);
            runDemo(System.getProperty("tf.demo", ""));
        }
    }

    /** The order computer against the left wall and a trash bin on the right. */
    private void addProps(FactoryScene scene, Node world, FactoryGrid grid,
                          Interactables interactables, InteractionState interaction) {
        int computerX = 0;
        int computerZ = 5;
        grid.place(computerX, computerZ);
        Node computer = scene.orderComputer(computerX, computerZ);
        world.attachChild(computer);
        interactables.register(computer, new Interactable() {
            @Override
            public String prompt(Hands hands) {
                return "E  Use order computer";
            }

            @Override
            public void interact(Hands hands) {
                orderComputer.open();
            }
        });

        int binX = grid.width() - 1;
        int binZ = 6;
        grid.place(binX, binZ);
        Node bin = scene.trashBin(binX, binZ);
        world.attachChild(bin);
        interactables.register(bin, new Interactable() {
            @Override
            public String prompt(Hands hands) {
                if (hands.isEmpty()) {
                    return "Trash bin";
                }
                String what = hands.held().box().describe();
                return hands.held().box().isEmpty()
                        ? "E  Throw away " + what
                        : "E  Throw away " + what + "  (the parts are lost!)";
            }

            @Override
            public void interact(Hands hands) {
                if (!hands.isEmpty()) {
                    hands.release();
                    interaction.toast("Box thrown away");
                }
            }
        });
    }

    /**
     * Until buying machines arrives (M6), the factory starts with one Assembler T1 making
     * phone stands, feeding straight into a shipping dock.
     */
    private void addStarterMachines() {
        Factory factory = session.factory();
        factory.place("assembler_t1", new GridPos(4, 2), Direction.EAST).orElseThrow();
        factory.place("dock", new GridPos(5, 2), Direction.EAST).orElseThrow();
    }

    private void addLights() {
        DirectionalLight sun = new DirectionalLight();
        sun.setDirection(new Vector3f(-0.4f, -1f, -0.3f).normalizeLocal());
        sun.setColor(ColorRGBA.White.mult(0.9f));
        rootNode.addLight(sun);

        AmbientLight ambient = new AmbientLight();
        ambient.setColor(ColorRGBA.White.mult(0.4f));
        rootNode.addLight(ambient);

        DirectionalLightShadowRenderer shadows = new DirectionalLightShadowRenderer(assetManager, 2048, 3);
        shadows.setLight(sun);
        shadows.setShadowIntensity(0.45f);
        shadows.setEdgeFilteringMode(EdgeFilteringMode.PCF4);
        viewPort.addProcessor(shadows);
        rootNode.setShadowMode(ShadowMode.CastAndReceive);
    }

    private void addHud() {
        BitmapText crosshair = new BitmapText(guiFont);
        crosshair.setSize(guiFont.getCharSet().getRenderedSize() * 1.5f);
        crosshair.setText("+");
        crosshair.setLocalTranslation(
                (cam.getWidth() - crosshair.getLineWidth()) / 2f,
                (cam.getHeight() + crosshair.getLineHeight()) / 2f,
                0);
        guiNode.attachChild(crosshair);

        hud = new BitmapText(guiFont);
        hud.setSize(guiFont.getCharSet().getRenderedSize() * 1.2f);
        hud.setLocalTranslation(12, cam.getHeight() - 12, 0);
        guiNode.attachChild(hud);

        BitmapText hint = new BitmapText(guiFont);
        hint.setText("WASD move   Shift sprint   Mouse look   E interact   Q put down   Esc quit");
        hint.setColor(new ColorRGBA(1f, 1f, 1f, 0.8f));
        hint.setLocalTranslation(12, hint.getLineHeight() + 8, 0);
        guiNode.attachChild(hint);
    }

    private void updateHud() {
        Supplier supplier = session.supplier();
        StringBuilder text = new StringBuilder()
                .append("Money: $").append(session.wallet().balance())
                .append("\nShipped: ").append(shippedTotal);
        int pending = supplier.pendingCount();
        if (pending > 0) {
            long ticks = supplier.ticksUntilNextDelivery(session.factory().currentTick());
            text.append("\nDeliveries on the way: ").append(pending)
                    .append(" (next in ").append((ticks + Factory.TICKS_PER_SECOND - 1) / Factory.TICKS_PER_SECOND)
                    .append(" s)");
        }
        String value = text.toString();
        if (!value.equals(shownHud)) {
            hud.setText(value);
            shownHud = value;
        }
    }

    /** Esc closes the order computer if it's open, otherwise quits (a pause menu comes later). */
    private void setUpEscapeKey() {
        inputManager.deleteMapping(INPUT_MAPPING_EXIT);
        inputManager.addMapping(ESCAPE, new KeyTrigger(KeyInput.KEY_ESCAPE));
        inputManager.addListener((ActionListener) (name, isPressed, tpf) -> {
            if (!isPressed) {
                return;
            }
            if (orderComputer.isEnabled()) {
                orderComputer.close();
            } else {
                stop();
            }
        }, ESCAPE);
    }

    private void runDemo(String demo) {
        switch (demo) {
            case "boxes" -> {
                session.order("stand_base");
                session.order("hinge");
                session.order("rubber_pad");
            }
            case "computer" -> orderComputer.open();
            default -> { }
        }
    }

    /** Returns true if the game was started in screenshot mode. */
    private boolean setUpScreenshotMode() {
        String folderPath = System.getProperty("tf.screenshot");
        if (folderPath == null) {
            return false;
        }
        File folder = new File(folderPath);
        folder.mkdirs();
        screenshots = new ScreenshotAppState(folder.getAbsolutePath() + File.separator, "tiny-factory");
        screenshots.setIsNumbered(false);
        stateManager.attach(screenshots);
        return true;
    }

    @Override
    public void simpleUpdate(float tpf) {
        updateHud();

        if (screenshots == null) {
            return;
        }
        elapsed += tpf;
        if (!screenshotTaken && elapsed >= SCREENSHOT_AT) {
            screenshots.takeScreenshot();
            screenshotTaken = true;
        } else if (screenshotTaken && elapsed >= SCREENSHOT_AT + 0.5f) {
            stop();
        }
    }
}
