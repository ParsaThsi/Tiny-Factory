package com.tinyfactory.game;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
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

        building.attachChild(gridLines());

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

    /** A 1x1 m box standing in for a machine until real models are added. */
    public Geometry placeholderMachine(int tileX, int tileZ) {
        Geometry machine = box("Machine", 0.45f, 0.5f, 0.45f, SAFETY_YELLOW);
        machine.setLocalTranslation(coords.tileCenter(tileX, tileZ, 0.5f));
        machine.setShadowMode(ShadowMode.CastAndReceive);
        return machine;
    }

    private Geometry wall(String name, float x, float z, float halfX, float halfZ) {
        Geometry wall = box(name, halfX, WALL_HEIGHT / 2, halfZ, WALL);
        wall.setLocalTranslation(x, WALL_HEIGHT / 2, z);
        wall.setShadowMode(ShadowMode.CastAndReceive);
        return wall;
    }

    /** Thin lines on the floor marking each 1 m tile, so placement is readable. */
    private Geometry gridLines() {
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
        Material mat = new Material(assets, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", GRID_LINE);
        lines.setMaterial(mat);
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
        geom.setMaterial(litMaterial(color));
        return geom;
    }

    private Material litMaterial(ColorRGBA color) {
        Material mat = new Material(assets, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        mat.setColor("Diffuse", color);
        mat.setColor("Ambient", color);
        return mat;
    }
}
