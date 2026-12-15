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
import com.tinyfactory.core.assembly.Workstation;
import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.logistics.Box;
import com.tinyfactory.core.logistics.Locker;
import com.tinyfactory.core.logistics.Supplier;
import com.tinyfactory.core.progress.Contract;
import com.tinyfactory.core.progress.Progression;
import com.tinyfactory.core.sim.Direction;
import com.tinyfactory.core.sim.Factory;
import com.tinyfactory.core.sim.GridPos;
import com.tinyfactory.core.sim.ProcessingMachine;
import com.tinyfactory.core.sim.Restockable;
import com.tinyfactory.game.interact.BenchModeState;
import com.tinyfactory.game.interact.BoxEntity;
import com.tinyfactory.game.interact.CrateInteractable;
import com.tinyfactory.game.interact.Hands;
import com.tinyfactory.game.interact.WorkstationView;
import com.tinyfactory.game.interact.Interactable;
import com.tinyfactory.game.interact.LockerInteractable;
import com.tinyfactory.game.interact.Interactables;
import com.tinyfactory.game.interact.InteractionState;
import com.tinyfactory.game.interact.MachineInteractable;
import com.tinyfactory.game.interact.WorldBoxes;
import com.tinyfactory.game.ui.DaySummaryState;
import com.tinyfactory.game.ui.LockerMenuState;
import com.tinyfactory.game.ui.MachineMenuState;
import com.tinyfactory.game.ui.OrderComputerState;

import java.io.File;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Entry point. Milestone M4: order parts, assemble products by hand at the workstation (or let
 * the Assembler T1 do it), carry the finished products to the shipping area and get paid.
 *
 * <p>Controls: WASD move, Shift sprint, mouse look, E interact, Q put down, Esc quit.
 *
 * <p>Screenshot mode: {@code -Dtf.screenshot=<folder>} saves one screenshot and exits;
 * {@code -Dtf.screenshotAt=<seconds>} picks when, {@code -Dtf.yaw} / {@code -Dtf.pitch} (degrees)
 * aim the camera. Player movement is off in this mode.
 * {@code -Dtf.demo=boxes} orders three boxes at start; {@code -Dtf.demo=computer} opens the
 * order computer; {@code -Dtf.demo=assembly} stocks the workstation and assembler and shows the bench
 * close-up mid-assembly. {@code -Dtf.x} / {@code -Dtf.z} move the camera (grid coordinates).
 */
public class TinyFactoryApp extends SimpleApplication {

    private static final float SCREENSHOT_AT = Float.parseFloat(System.getProperty("tf.screenshotAt", "7"));
    private static final String ESCAPE = "App_Escape";

    private GameSession session;
    private OrderComputerState orderComputer;
    private BitmapText hud;
    private String shownHud = "";
    private Workstation workstation;
    private WorkstationView workstationView;
    private BenchModeState benchMode;
    private DaySummaryState summary;
    private MachineMenuState machineMenu;
    private LockerMenuState lockerMenu;
    private Runnable demoSetUpLocker;
    private float escapeArmedUntil = -1;
    private float elapsedTime;
    private BitmapText crosshair;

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
        Consumer<Box> giveToPlayer = box -> hands.hold(new BoxEntity(assetManager, box));

        // Spawn just inside the loading door, facing into the factory (towards -Z).
        // Screenshot mode can move the camera with -Dtf.x / -Dtf.z (grid coordinates).
        Vec2 spawn = new Vec2(
                Float.parseFloat(System.getProperty("tf.x", String.valueOf(grid.width() / 2f))),
                Float.parseFloat(System.getProperty("tf.z", String.valueOf(grid.depth() - 0.6f))));
        PlayerControlState player = new PlayerControlState(grid, coords, spawn, FastMath.PI);
        stateManager.attach(player);

        InteractionState interaction = new InteractionState(world, interactables, hands, boxes, player, grid);
        stateManager.attach(interaction);
        orderComputer = new OrderComputerState(session, player, interaction);
        stateManager.attach(orderComputer);

        machineMenu = new MachineMenuState(session, hands, giveToPlayer, player, interaction);
        stateManager.attach(machineMenu);
        lockerMenu = new LockerMenuState(giveToPlayer, player, interaction);
        stateManager.attach(lockerMenu);
        boxes.setEquipmentHandler(entity -> setUpEquipment(entity.box().type().id(), scene, world, grid,
                interactables, interaction));
        demoSetUpLocker = () -> setUpEquipment(Locker.ITEM_ID, scene, world, grid, interactables, interaction);
        FactoryView view = new FactoryView(assetManager, session.factory(), coords, interactables,
                building -> new MachineInteractable(building, data, interaction::toast, machineMenu::open),
                source -> new CrateInteractable(source, session, giveToPlayer, interaction::toast));
        world.attachChild(view.root());
        session.factory().addListener(view);

        // The workstation stands against the back wall on tiles (1,0) and (2,0).
        workstation = session.addWorkstation();
        grid.place(1, 0);
        grid.place(2, 0);
        workstationView = new WorkstationView(assetManager, session, workstation, interactables,
                interaction::toast, giveToPlayer, () -> benchMode.enter());
        workstationView.place(coords.gridToWorld(2f, 0.5f, 0));
        world.attachChild(workstationView.node());

        addProps(scene, world, grid, interactables, interaction);
        stateManager.attach(new FactorySimState(session, view));

        addLights();
        addHud();
        benchMode = new BenchModeState(workstationView, workstation, session, giveToPlayer, crosshair,
                player, interaction);
        stateManager.attach(benchMode);
        summary = new DaySummaryState(session, this::stop,
                List.of(orderComputer, machineMenu, lockerMenu, benchMode, player, interaction),
                List.of(player, interaction));
        stateManager.attach(summary);
        setUpDayEvents(interaction);
        setUpEscapeKey(interaction);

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
                return "E  Use computer  (contracts and parts shop)";
            }

            @Override
            public void interact(Hands hands) {
                orderComputer.open();
            }
        });

        // Shipping area: a pallet on the two tiles in the front-right corner.
        int shipX = grid.width() - 2;
        int shipZ = grid.depth() - 1;
        grid.place(shipX, shipZ);
        grid.place(shipX + 1, shipZ);
        Node shippingArea = scene.shippingArea(shipX, shipZ);
        world.attachChild(shippingArea);
        interactables.register(shippingArea, new Interactable() {
            @Override
            public String prompt(Hands hands) {
                if (hands.isEmpty()) {
                    return "Shipping area: bring boxes of finished products here";
                }
                Box box = hands.held().box();
                if (box.isEmpty()) {
                    return "Shipping area  (this box is empty)";
                }
                if (!session.shipping().accepts(box.type())) {
                    return "Only finished products can be shipped";
                }
                return "E  Ship " + box.count() + " " + box.type().name()
                        + "  (+$" + session.shipping().priceFor(box.type(), box.count()) + ")";
            }

            @Override
            public void interact(Hands hands) {
                if (hands.isEmpty()) {
                    return;
                }
                session.ship(hands.held().box()).ifPresent(shipment -> {
                    hands.release(); // the box leaves with the shipment
                    interaction.toast("+$" + shipment.payment() + "  for " + shipment.count()
                            + " " + shipment.type().name());
                });
            }
        });

        // Time clock on the front wall, left of the loading door. Press E twice to clock out.
        Node timeClock = scene.timeClock(2.6f);
        world.attachChild(timeClock);
        interactables.register(timeClock, new Interactable() {
            private float armedUntil = -1;

            @Override
            public String prompt(Hands hands) {
                String now = "Time clock  -  " + session.clock().timeText();
                return elapsedTime < armedUntil
                        ? "E  again to clock out and end day " + session.clock().day() + "\n" + now
                        : "E  Clock out early\n" + now;
            }

            @Override
            public void interact(Hands hands) {
                if (elapsedTime < armedUntil) {
                    armedUntil = -1;
                    session.clockOut();
                } else {
                    armedUntil = elapsedTime + 3f; // a second press within 3 s confirms
                }
            }
        });

        int binX = grid.width() - 1;
        int binZ = 5;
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
     * The end of each day shows the summary; level-ups show a message, and reaching level 2
     * places a free Assembler T1 until buying machines arrives (M7).
     */
    private void setUpDayEvents(InteractionState interaction) {
        // These fire inside the simulation tick, so the screen changes wait for the next frame.
        session.onDayEnd(daySummary -> enqueue(() -> {
            interaction.putDownHeldBox(); // don't carry a box into the next day
            summary.show();
        }));
        session.onLevelUp(level -> enqueue(() -> {
            String unlocked = level.unlocks().stream()
                    .map(id -> session.data().items().stream().filter(i -> i.id().equals(id))
                            .map(i -> i.name()).findFirst()
                            .orElseGet(() -> session.data().machines().stream().filter(m -> m.id().equals(id))
                                    .map(m -> m.name()).findFirst().orElse(id)))
                    .collect(Collectors.joining(", "));
            interaction.toast("LEVEL " + level.level() + "!  Unlocked " + unlocked);
            if (level.unlocks().contains("assembler_t1")) {
                placeFreeAssembler();
            }
        }));
    }

    /** Free spots along the right wall where lockers get set up (until placement arrives in M7). */
    private static final GridPos[] LOCKER_SPOTS = {new GridPos(9, 1), new GridPos(9, 2), new GridPos(9, 3)};

    /**
     * Sets up a delivered piece of equipment. For now the only one is the storage locker, which
     * goes on the first free spot along the right wall, doors facing into the room.
     *
     * @return false (and a message) if it couldn't be set up
     */
    private boolean setUpEquipment(String itemId, FactoryScene scene, Node world, FactoryGrid grid,
                                   Interactables interactables, InteractionState interaction) {
        if (!Locker.ITEM_ID.equals(itemId)) {
            interaction.toast("This can't be set up yet");
            return false;
        }
        for (GridPos spot : LOCKER_SPOTS) {
            if (grid.isFree(spot.x(), spot.z()) && session.factory().buildingAt(spot).isEmpty()) {
                grid.place(spot.x(), spot.z());
                Locker locker = session.addLocker();
                Node model = scene.locker(spot.x(), spot.z(), -FastMath.HALF_PI);
                world.attachChild(model);
                interactables.register(model, new LockerInteractable(locker, lockerMenu::open, interaction::toast));
                interaction.toast("Storage Locker set up by the right wall");
                return true;
            }
        }
        interaction.toast("No room for another locker by the right wall");
        return false;
    }

    /** Level 2 reward: an Assembler T1 next to the workstation, output crate facing east. */
    private void placeFreeAssembler() {
        GridPos spot = new GridPos(4, 2);
        if (session.factory().buildingAt(spot).isEmpty()) {
            session.factory().place("assembler_t1", spot, Direction.EAST);
        }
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
        crosshair = new BitmapText(guiFont);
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
        Progression progress = session.progression();
        int next = progress.xpForNextLevel();
        StringBuilder text = new StringBuilder()
                .append("Day ").append(session.clock().day()).append("   ").append(session.clock().timeText())
                .append("\nMoney: $").append(session.wallet().balance())
                .append("\nLevel ").append(progress.level()).append("   XP ").append(progress.xp())
                .append(next >= 0 ? " / " + next : "");
        if (session.special() != null) {
            text.append("\nSpecial: ").append(session.special().name()).append(" +50%");
        }
        int pending = supplier.pendingCount();
        if (pending > 0) {
            long ticks = supplier.ticksUntilNextDelivery(session.factory().currentTick());
            text.append("\nDeliveries on the way: ").append(pending)
                    .append(" (next in ").append((ticks + Factory.TICKS_PER_SECOND - 1) / Factory.TICKS_PER_SECOND)
                    .append(" s)");
        }
        List<Contract> accepted = session.contracts().accepted();
        if (!accepted.isEmpty()) {
            text.append("\n\nContracts (by 18:00):");
            for (Contract c : accepted) {
                text.append("\n  ").append(c.product().name()).append("  ").append(c.delivered())
                        .append("/").append(c.quantity()).append("   $").append(c.reward());
            }
        }
        String value = text.toString();
        if (!value.equals(shownHud)) {
            hud.setText(value);
            shownHud = value;
        }
    }

    /**
     * Esc closes the computer or machine menu, or steps back from the bench. Otherwise it asks
     * to be pressed again within 3 seconds before quitting, since nothing is saved yet
     * (a pause menu comes with saving in M8).
     */
    private void setUpEscapeKey(InteractionState interaction) {
        inputManager.deleteMapping(INPUT_MAPPING_EXIT);
        inputManager.addMapping(ESCAPE, new KeyTrigger(KeyInput.KEY_ESCAPE));
        inputManager.addListener((ActionListener) (name, isPressed, tpf) -> {
            if (!isPressed) {
                return;
            }
            if (orderComputer.isEnabled()) {
                orderComputer.close();
            } else if (machineMenu.isEnabled()) {
                machineMenu.close();
            } else if (lockerMenu.isEnabled()) {
                lockerMenu.close();
            } else if (benchMode.isEnabled()) {
                benchMode.leave();
            } else if (elapsedTime < escapeArmedUntil) {
                stop();
            } else {
                escapeArmedUntil = elapsedTime + 3f;
                interaction.toast("Press Esc again to quit (progress isn't saved yet)");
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
            case "computer" -> {
                for (String part : new String[] {"stand_base", "hinge", "hinge", "rubber_pad"}) {
                    orderComputer.cart().add(session.data().item(part));
                }
                orderComputer.open(OrderComputerState.Tab.SHOP);
            }
            case "contracts" -> {
                // Accept the first contract and ship part of it, then show the Contracts tab.
                Contract first = session.contracts().contracts().get(0);
                session.acceptContract(first);
                session.ship(new Box(0, first.product(), first.quantity() / 2));
                orderComputer.open(OrderComputerState.Tab.CONTRACTS);
            }
            case "machine" -> {
                // An assembler with some hinges loaded, its menu open.
                placeFreeAssembler();
                ProcessingMachine m = (ProcessingMachine) session.factory().buildingAt(new GridPos(4, 2)).orElseThrow();
                m.restock(session.data().item("hinge"), 7);
                machineMenu.open(m);
            }
            case "locker", "lockermenu" -> {
                // A locker set up by the right wall with two boxes inside.
                demoSetUpLocker.run();
                Locker locker = session.lockers().get(0);
                locker.store(session.boxOf(session.data().item("hinge"), 8).orElseThrow());
                locker.store(session.boxOf(session.data().item("battery"), 10).orElseThrow());
                if (demo.equals("lockermenu")) {
                    lockerMenu.open(locker);
                }
            }
            case "work" -> {
                // Accepted contracts with some progress, computer closed: shows the HUD.
                for (Contract c : session.contracts().contracts().subList(0, 2)) {
                    session.acceptContract(c);
                }
                Contract first = session.contracts().contracts().get(0);
                session.ship(new Box(0, first.product(), first.quantity() / 2));
            }
            case "summary" -> {
                // Finish one contract, accept another, then clock out to show the day summary.
                List<Contract> today = session.contracts().contracts();
                session.acceptContract(today.get(0));
                session.ship(new Box(0, today.get(0).product(), today.get(0).quantity()));
                session.acceptContract(today.get(1));
                session.clockOut();
            }
            case "assembly" -> {
                // Stock the bench and the assembler, build two phone stands, put a third
                // half-way together and step up to the bench.
                placeFreeAssembler();
                for (String part : new String[] {"stand_base", "hinge", "rubber_pad"}) {
                    workstation.restock(session.data().item(part), 10);
                    ((Restockable) session.factory().buildingAt(new GridPos(4, 2)).orElseThrow())
                            .restock(session.data().item(part), 10);
                }
                for (int i = 0; i < 2; i++) {
                    workstation.place("stand_base");
                    workstation.place("hinge");
                    workstation.place("rubber_pad");
                    workstation.pack();
                }
                workstation.place("stand_base");
                workstation.place("hinge");
                benchMode.enter();
            }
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
        elapsedTime += tpf;
        updateHud();
        workstationView.update();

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
