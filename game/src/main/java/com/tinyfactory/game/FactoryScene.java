package com.tinyfactory.game;

import com.jme3.asset.AssetManager;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.shape.Box;
import com.jme3.util.BufferUtils;
import com.tinyfactory.core.FactoryGrid;

/**
 * Builds the static parts of the factory: floor, grid lines, walls and the loading door.
 * Everything here is placeholder geometry (coloured boxes) until real models are added.
 */
public final class FactoryScene {

    public static final float WALL_HEIGHT = 3.5f;
    private static final float WALL_THICKNESS = 0.2f;
    private static final float DOOR_WIDTH = 3f;
    private static final float DOOR_HEIGHT = 2.8f;

    private static final ColorRGBA CONCRETE = new ColorRGBA(0.55f, 0.56f, 0.58f, 1f);
    private static final ColorRGBA WALL = new ColorRGBA(0.85f, 0.86f, 0.88f, 1f);
    private static final ColorRGBA DOOR = new ColorRGBA(0.30f, 0.35f, 0.42f, 1f);
    private static final ColorRGBA GRID_LINE = new ColorRGBA(0.38f, 0.39f, 0.41f, 1f);
    public static final ColorRGBA SAFETY_YELLOW = new ColorRGBA(0.95f, 0.75f, 0.10f, 1f);

    private final AssetManager assets;
    private final FactoryGrid grid;
    private final WorldCoords coords;

    public FactoryScene(AssetManager assets, FactoryGrid grid, WorldCoords coords) {
        this.assets = assets;
        this.grid = grid;
        this.coords = coords;
    }

    public Node buildBuilding() {
        Node building = new Node("Building");
        float halfW = grid.width() / 2f;
        float halfD = grid.depth() / 2f;
        float t = WALL_THICKNESS;

        Geometry floor = box("Floor", halfW, 0.05f, halfD, CONCRETE);
        floor.setLocalTranslation(0, -0.05f, 0);
        floor.setShadowMode(ShadowMode.Receive);
        building.attachChild(floor);

        // Back and side walls
        building.attachChild(wall("BackWall", 0, -halfD - t / 2, halfW + t, t / 2));
        building.attachChild(wall("LeftWall", -halfW - t / 2, 0, t / 2, halfD));
        building.attachChild(wall("RightWall", halfW + t / 2, 0, t / 2, halfD));

        // Front wall: two segments with a loading door between them
        float frontZ = halfD + t / 2;
        float segmentHalf = (halfW + t - DOOR_WIDTH / 2) / 2;
        float segmentCenter = DOOR_WIDTH / 2 + segmentHalf;
        building.attachChild(wall("FrontWallLeft", -segmentCenter, frontZ, segmentHalf, t / 2));
        building.attachChild(wall("FrontWallRight", segmentCenter, frontZ, segmentHalf, t / 2));

        float lintelHalfH = (WALL_HEIGHT - DOOR_HEIGHT) / 2;
        Geometry lintel = box("DoorLintel", DOOR_WIDTH / 2, lintelHalfH, t / 2, WALL);
        lintel.setLocalTranslation(0, DOOR_HEIGHT + lintelHalfH, frontZ);
        building.attachChild(lintel);

        Geometry door = box("LoadingDoor", DOOR_WIDTH / 2, DOOR_HEIGHT / 2, t / 4, DOOR);
        door.setLocalTranslation(0, DOOR_HEIGHT / 2, frontZ);
        building.attachChild(door);

        // Yellow safety line on the floor in front of the door
        Geometry stripe = box("DoorStripe", DOOR_WIDTH / 2, 0.005f, 0.05f, SAFETY_YELLOW);
        stripe.setLocalTranslation(0, 0.006f, halfD - 0.6f);
        stripe.setShadowMode(ShadowMode.Receive);
        building.attachChild(stripe);

        return building;
    }

    /**
     * A desk with the order computer, filling one tile. The screen faces +X (into the room
     * when the desk stands against the left wall).
     */
    public Node orderComputer(int tileX, int tileZ) {
        Node desk = new Node("OrderComputer");
        ColorRGBA wood = new ColorRGBA(0.55f, 0.42f, 0.30f, 1f);
        ColorRGBA dark = new ColorRGBA(0.15f, 0.16f, 0.18f, 1f);
        desk.attachChild(part("DeskTop", 0.45f, 0.03f, 0.45f, 0, 0.75f, 0, wood));
        for (float lx : new float[] {-0.4f, 0.4f}) {
            for (float lz : new float[] {-0.4f, 0.4f}) {
                desk.attachChild(part("DeskLeg", 0.03f, 0.36f, 0.03f, lx, 0.36f, lz, dark));
            }
        }
        desk.attachChild(part("MonitorStand", 0.04f, 0.08f, 0.04f, -0.25f, 0.86f, 0, dark));
        desk.attachChild(part("Monitor", 0.03f, 0.2f, 0.32f, -0.25f, 1.12f, 0, dark));
        Geometry screen = new Geometry("Screen", new Box(0.004f, 0.17f, 0.29f));
        screen.setMaterial(Materials.unshaded(assets, new ColorRGBA(0.35f, 0.65f, 0.95f, 1f)));
        screen.setLocalTranslation(-0.215f, 1.12f, 0);
        desk.attachChild(screen);
        desk.attachChild(part("Keyboard", 0.08f, 0.01f, 0.22f, 0.05f, 0.79f, 0, dark));
        desk.setLocalTranslation(coords.tileCenter(tileX, tileZ, 0));
        return desk;
    }

    /**
     * The shipping area: a pallet two tiles wide (x and x+1) with safety-yellow floor markings
     * and a green sign on the wall behind it (the +Z side).
     */
    public Node shippingArea(int tileX, int tileZ) {
        Node area = new Node("ShippingArea");
        ColorRGBA wood = new ColorRGBA(0.70f, 0.55f, 0.35f, 1f);
        ColorRGBA green = new ColorRGBA(0.20f, 0.62f, 0.35f, 1f);
        // Pallet: three runners with deck boards on top
        for (float z : new float[] {-0.35f, 0f, 0.35f}) {
            area.attachChild(part("PalletRunner", 0.85f, 0.04f, 0.05f, 0, 0.04f, z, wood.mult(0.8f)));
        }
        for (int i = 0; i < 7; i++) {
            float x = -0.78f + i * 0.26f;
            area.attachChild(part("PalletBoard", 0.1f, 0.012f, 0.42f, x, 0.092f, 0, wood));
        }
        // Yellow floor outline
        float hx = 0.97f;
        float hz = 0.47f;
        area.attachChild(part("Line", hx, 0.004f, 0.025f, 0, 0.005f, -hz, SAFETY_YELLOW));
        area.attachChild(part("Line", hx, 0.004f, 0.025f, 0, 0.005f, hz, SAFETY_YELLOW));
        area.attachChild(part("Line", 0.025f, 0.004f, hz, -hx, 0.005f, 0, SAFETY_YELLOW));
        area.attachChild(part("Line", 0.025f, 0.004f, hz, hx, 0.005f, 0, SAFETY_YELLOW));
        // Sign on the wall: a green board with a white "outbound" arrow
        area.attachChild(part("Sign", 0.6f, 0.22f, 0.02f, 0, 1.9f, 0.47f, green));
        // An upward arrow (goods go out) on each side of the sign
        for (float x : new float[] {-0.35f, 0.35f}) {
            Geometry shaft = new Geometry("SignArrow", new Box(0.04f, 0.1f, 0.005f));
            shaft.setMaterial(Materials.unshaded(assets, ColorRGBA.White));
            shaft.setLocalTranslation(x, 1.85f, 0.445f);
            area.attachChild(shaft);
            Geometry head = new Geometry("SignArrowHead", new Box(0.08f, 0.08f, 0.005f));
            head.setMaterial(Materials.unshaded(assets, ColorRGBA.White));
            head.setLocalRotation(new com.jme3.math.Quaternion().fromAngleAxis(FastMath.QUARTER_PI, Vector3f.UNIT_Z));
            head.setLocalTranslation(x, 1.97f, 0.445f);
            area.attachChild(head);
        }

        area.setLocalTranslation(coords.tileCenter(tileX, tileZ, 0).addLocal(0.5f, 0, 0));
        return area;
    }

    /**
     * The time clock for clocking out, mounted on the inside of the front wall at grid x
     * {@code gridX}. Doesn't take up a floor tile.
     */
    public Node timeClock(float gridX) {
        Node clock = new Node("TimeClock");
        ColorRGBA dark = new ColorRGBA(0.2f, 0.22f, 0.25f, 1f);
        clock.attachChild(part("ClockBody", 0.16f, 0.22f, 0.05f, 0, 1.45f, 0, dark));
        clock.attachChild(part("CardRack", 0.12f, 0.12f, 0.03f, 0, 1.0f, -0.02f, new ColorRGBA(0.5f, 0.52f, 0.55f, 1f)));
        Geometry face = new Geometry("ClockFace", new Box(0.12f, 0.06f, 0.004f));
        face.setMaterial(Materials.unshaded(assets, new ColorRGBA(0.55f, 0.95f, 0.6f, 1f)));
        face.setLocalTranslation(0, 1.53f, -0.052f);
        clock.attachChild(face);
        Geometry slot = new Geometry("CardSlot", new Box(0.06f, 0.008f, 0.004f));
        slot.setMaterial(Materials.unshaded(assets, ColorRGBA.Black));
        slot.setLocalTranslation(0, 1.36f, -0.052f);
        clock.attachChild(slot);
        clock.setLocalTranslation(coords.gridToWorld(gridX, grid.depth() - 0.06f, 0));
        return clock;
    }

    /**
     * A storage locker filling one tile: a tall, closed steel cabinet (nothing inside is
     * visible). Model front is +Z; {@code yaw} turns it to face into the room.
     */
    public Node locker(int tileX, int tileZ, float yaw) {
        Node locker = new Node("Locker");
        ColorRGBA steel = new ColorRGBA(0.29f, 0.35f, 0.42f, 1f);
        ColorRGBA dark = new ColorRGBA(0.12f, 0.13f, 0.15f, 1f);
        locker.attachChild(part("LockerBody", 0.44f, 0.98f, 0.34f, 0, 0.98f, 0, steel));
        locker.attachChild(part("LockerTop", 0.46f, 0.02f, 0.36f, 0, 1.97f, 0, steel.mult(0.8f)));
        // Two closed doors with a seam, vents and handles
        for (float x : new float[] {-0.22f, 0.22f}) {
            locker.attachChild(part("Door", 0.205f, 0.9f, 0.01f, x, 1.0f, 0.345f, steel.mult(1.12f)));
            for (int v = 0; v < 3; v++) {
                locker.attachChild(part("Vent", 0.1f, 0.008f, 0.004f, x, 1.7f - v * 0.05f, 0.357f, dark));
            }
            locker.attachChild(part("Handle", 0.012f, 0.08f, 0.02f, x > 0 ? 0.04f : -0.04f, 1.05f, 0.37f, dark));
        }
        locker.attachChild(part("Padlock", 0.03f, 0.035f, 0.015f, 0, 0.95f, 0.385f, SAFETY_YELLOW));
        locker.setLocalRotation(new com.jme3.math.Quaternion().fromAngleAxis(yaw, Vector3f.UNIT_Y));
        locker.setLocalTranslation(coords.tileCenter(tileX, tileZ, 0));
        return locker;
    }

    /** A bin for empty boxes, filling one tile. */
    public Node trashBin(int tileX, int tileZ) {
        Node bin = new Node("TrashBin");
        ColorRGBA green = new ColorRGBA(0.18f, 0.38f, 0.25f, 1f);
        bin.attachChild(part("BinBody", 0.3f, 0.4f, 0.3f, 0, 0.4f, 0, green));
        bin.attachChild(part("BinRim", 0.33f, 0.03f, 0.33f, 0, 0.82f, 0, green.mult(0.7f)));
        bin.setLocalTranslation(coords.tileCenter(tileX, tileZ, 0));
        return bin;
    }

    private Geometry part(String name, float hx, float hy, float hz, float x, float y, float z, ColorRGBA color) {
        Geometry geom = box(name, hx, hy, hz, color);
        geom.setLocalTranslation(x, y, z);
        return geom;
    }

    private Geometry wall(String name, float x, float z, float halfX, float halfZ) {
        Geometry wall = box(name, halfX, WALL_HEIGHT / 2, halfZ, WALL);
        wall.setLocalTranslation(x, WALL_HEIGHT / 2, z);
        wall.setShadowMode(ShadowMode.CastAndReceive);
        return wall;
    }

    /**
     * Thin lines on the floor marking each 1 m tile, so placement is readable.
     * Kept out of {@link #buildBuilding()} because line meshes can't be hit by raycasts.
     */
    public Geometry gridLines() {
        int w = grid.width();
        int d = grid.depth();
        float[] positions = new float[((w + 1) + (d + 1)) * 2 * 3];
        int i = 0;
        for (int x = 0; x <= w; x++) {
            i = putLine(positions, i, x, 0, x, d);
        }
        for (int z = 0; z <= d; z++) {
            i = putLine(positions, i, 0, z, w, z);
        }
        Mesh mesh = new Mesh();
        mesh.setMode(Mesh.Mode.Lines);
        mesh.setBuffer(VertexBuffer.Type.Position, 3, BufferUtils.createFloatBuffer(positions));
        mesh.updateBound();

        Geometry lines = new Geometry("GridLines", mesh);
        lines.setMaterial(Materials.unshaded(assets, GRID_LINE));
        lines.setShadowMode(ShadowMode.Off);
        Vector3f origin = coords.gridToWorld(0, 0, 0.003f);
        lines.setLocalTranslation(origin);
        return lines;
    }

    private static int putLine(float[] buf, int i, float x1, float z1, float x2, float z2) {
        buf[i++] = x1; buf[i++] = 0; buf[i++] = z1;
        buf[i++] = x2; buf[i++] = 0; buf[i++] = z2;
        return i;
    }

    private Geometry box(String name, float halfX, float halfY, float halfZ, ColorRGBA color) {
        Geometry geom = new Geometry(name, new Box(halfX, halfY, halfZ));
        geom.setMaterial(Materials.lit(assets, color));
        return geom;
    }
}
