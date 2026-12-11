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

import java.io.File;

/**
 * Entry point. Milestone M1: a walkable factory room with walls, a loading door,
 * shadows and a crosshair.
 *
 * <p>Controls: WASD move, Shift sprint, mouse look, Esc quit.
 *
 * <p>Run with {@code -Dtf.screenshot=<folder>} to save one screenshot after start-up and exit
 * (used to check the scene without a person at the keyboard).
 */
public class TinyFactoryApp extends SimpleApplication {

    private static final int SCREENSHOT_FRAME = 90;

    private FactoryGrid grid;
    private String screenshotFolder;
    private ScreenshotAppState screenshots;
    private int frame;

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

        grid = new FactoryGrid(10, 8); // Garage Unit size from the design doc
        WorldCoords coords = new WorldCoords(grid);
        FactoryScene scene = new FactoryScene(assetManager, grid, coords);

        viewPort.setBackgroundColor(new ColorRGBA(0.55f, 0.70f, 0.85f, 1f));
        cam.setFrustumPerspective(70f, (float) cam.getWidth() / cam.getHeight(), 0.05f, 200f);

        rootNode.attachChild(scene.buildBuilding());
        if (grid.place(4, 3)) {
            rootNode.attachChild(scene.placeholderMachine(4, 3));
        }
        addLights();
        addHud();

        // Spawn just inside the loading door, facing into the factory (towards -Z).
        Vec2 spawn = new Vec2(grid.width() / 2f, grid.depth() - 1f);
        stateManager.attach(new PlayerControlState(grid, coords, spawn, FastMath.PI));

        setUpScreenshotMode();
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

        BitmapText hint = new BitmapText(guiFont);
        hint.setText("WASD move   Shift sprint   Mouse look   Esc quit");
        hint.setColor(new ColorRGBA(1f, 1f, 1f, 0.8f));
        hint.setLocalTranslation(12, hint.getLineHeight() + 8, 0);
        guiNode.attachChild(hint);
    }

    private void setUpScreenshotMode() {
        screenshotFolder = System.getProperty("tf.screenshot");
        if (screenshotFolder == null) {
            return;
        }
        File folder = new File(screenshotFolder);
        folder.mkdirs();
        screenshots = new ScreenshotAppState(folder.getAbsolutePath() + File.separator, "tiny-factory");
        screenshots.setIsNumbered(false);
        stateManager.attach(screenshots);
    }

    @Override
    public void simpleUpdate(float tpf) {
        if (screenshots == null) {
            return;
        }
        frame++;
        if (frame == SCREENSHOT_FRAME) {
            screenshots.takeScreenshot();
        } else if (frame > SCREENSHOT_FRAME + 5) {
            stop();
        }
    }
}
