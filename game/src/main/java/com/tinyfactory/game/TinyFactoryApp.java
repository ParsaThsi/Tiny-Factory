package com.tinyfactory.game;

import com.jme3.app.SimpleApplication;
import com.jme3.app.StatsAppState;
import com.jme3.app.state.ScreenshotAppState;
import com.jme3.audio.AudioListenerState;
import com.jme3.font.BitmapText;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.shadow.DirectionalLightShadowRenderer;
import com.jme3.shadow.EdgeFilteringMode;
import com.jme3.system.AppSettings;
import com.tinyfactory.core.FactoryGrid;
import com.tinyfactory.core.Vec2;
import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.sim.Building;
import com.tinyfactory.core.sim.Direction;
import com.tinyfactory.core.sim.Factory;
import com.tinyfactory.core.sim.FactoryListener;
import com.tinyfactory.core.sim.GridPos;
import com.tinyfactory.core.sim.InputHopper;
import com.tinyfactory.core.sim.Item;
import com.tinyfactory.core.sim.ProcessingMachine;
import com.tinyfactory.core.sim.ShippingDock;

import java.io.File;

/**
 * Entry point. Milestone M2: the factory room now runs the simulation, with two
 * hard-coded demo production lines until build mode arrives in M3.
 *
 * <p>Controls: WASD move, Shift sprint, mouse look, Esc quit.
 *
 * <p>Run with {@code -Dtf.screenshot=<folder>} to save one screenshot after start-up and exit
 * (used to check the scene without a person at the keyboard). {@code -Dtf.screenshotAt=<seconds>}
 * picks when. Player input is off in this mode so the view is always the spawn view.
 */
public class TinyFactoryApp extends SimpleApplication {

    /** Seconds of game time before the screenshot is taken. */
    private static final float SCREENSHOT_AT = Float.parseFloat(System.getProperty("tf.screenshotAt", "7"));

    private GameData data;
    private Factory factory;
    private BitmapText shippedText;
    private int shippedTotal;
    private int shownShipped = -1;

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
        data = GameData.loadDefault();
        factory = new Factory(data, grid);

        viewPort.setBackgroundColor(new ColorRGBA(0.55f, 0.70f, 0.85f, 1f));
        cam.setFrustumPerspective(70f, (float) cam.getWidth() / cam.getHeight(), 0.05f, 200f);

        rootNode.attachChild(new FactoryScene(assetManager, grid, coords).buildBuilding());

        FactoryView view = new FactoryView(assetManager, factory, coords);
        rootNode.attachChild(view.root());
        factory.addListener(view);
        factory.addListener(new FactoryListener() {
            @Override
            public void itemShipped(Item item, ShippingDock dock) {
                shippedTotal++;
            }
        });
        buildDemoLines();
        stateManager.attach(new FactorySimState(factory, view));

        addLights();
        addHud();

        // Spawn just inside the loading door, facing into the factory (towards -Z).
        Vec2 spawn = new Vec2(grid.width() / 2f, grid.depth() - 1f);
        PlayerControlState player = new PlayerControlState(grid, coords, spawn, FastMath.PI);
        stateManager.attach(player);

        if (setUpScreenshotMode()) {
            player.setEnabled(false); // keep the spawn view; ignore the real mouse
        }
    }

    /**
     * Two fixed lines to show the simulation working. Build mode (M3) replaces this.
     * Row 3: filament -> 3D printer -> phone stands.
     * Row 1: gears + copper wire -> assembler -> motors.
     */
    private void buildDemoLines() {
        InputHopper filament = (InputHopper) place("hopper", 1, 3, Direction.EAST);
        filament.addStock(data.item("plastic_filament"), 500);
        place("belt", 2, 3, Direction.EAST);
        place("belt", 3, 3, Direction.EAST);
        ProcessingMachine printer = (ProcessingMachine) place("printer", 4, 3, Direction.EAST);
        printer.setRecipe(data.recipe("print_phone_stand"));
        place("belt", 5, 3, Direction.EAST);
        place("belt", 6, 3, Direction.EAST);
        place("belt", 7, 3, Direction.EAST);
        place("dock", 8, 3, Direction.EAST);

        InputHopper gears = (InputHopper) place("hopper", 1, 1, Direction.EAST);
        gears.addStock(data.item("gear"), 500);
        place("belt", 2, 1, Direction.EAST);
        place("belt", 3, 1, Direction.EAST);
        ProcessingMachine assembler = (ProcessingMachine) place("assembler", 4, 1, Direction.EAST);
        assembler.setRecipe(data.recipe("assemble_motor"));
        InputHopper copper = (InputHopper) place("hopper", 4, 0, Direction.SOUTH);
        copper.addStock(data.item("copper_wire"), 500);
        place("belt", 5, 1, Direction.EAST);
        place("belt", 6, 1, Direction.EAST);
        place("belt", 7, 1, Direction.EAST);
        place("dock", 8, 1, Direction.EAST);
    }

    private Building place(String machineId, int x, int z, Direction facing) {
        return factory.place(machineId, new GridPos(x, z), facing)
                .orElseThrow(() -> new IllegalStateException("Demo line overlaps at " + x + "," + z));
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

        shippedText = new BitmapText(guiFont);
        shippedText.setSize(guiFont.getCharSet().getRenderedSize() * 1.3f);
        shippedText.setLocalTranslation(12, cam.getHeight() - 12, 0);
        guiNode.attachChild(shippedText);

        BitmapText hint = new BitmapText(guiFont);
        hint.setText("WASD move   Shift sprint   Mouse look   Esc quit");
        hint.setColor(new ColorRGBA(1f, 1f, 1f, 0.8f));
        hint.setLocalTranslation(12, hint.getLineHeight() + 8, 0);
        guiNode.attachChild(hint);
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
        if (shippedTotal != shownShipped) {
            shippedText.setText("Shipped: " + shippedTotal);
            shownShipped = shippedTotal;
        }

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
