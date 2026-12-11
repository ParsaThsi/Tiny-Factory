package com.tinyfactory.game;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial.CullHint;
import com.jme3.scene.shape.Box;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.sim.OutputSource;

/**
 * An open wooden crate where a machine or workstation puts finished products. A coloured
 * block inside rises as the crate fills, in the colour of the product.
 */
public final class CrateModel {

    public static final float HALF_W = 0.2f;
    public static final float HALF_D = 0.16f;
    private static final float WALL_H = 0.07f;
    private static final float FILL_MAX = 0.12f;
    private static final ColorRGBA WOOD = new ColorRGBA(0.62f, 0.45f, 0.26f, 1f);

    private final Node node = new Node("Crate");
    private final Geometry fill;
    private final Material fillMaterial;
    private int shownCount = -1;
    private ItemType shownType;

    public CrateModel(AssetManager assets) {
        Material wood = Materials.lit(assets, WOOD);
        add(new Box(HALF_W, 0.015f, HALF_D), 0, 0.015f, 0, wood);
        add(new Box(HALF_W, WALL_H, 0.015f), 0, WALL_H, HALF_D, wood);
        add(new Box(HALF_W, WALL_H, 0.015f), 0, WALL_H, -HALF_D, wood);
        add(new Box(0.015f, WALL_H, HALF_D), HALF_W, WALL_H, 0, wood);
        add(new Box(0.015f, WALL_H, HALF_D), -HALF_W, WALL_H, 0, wood);

        fillMaterial = Materials.lit(assets, ColorRGBA.White);
        // A unit-height block, scaled in Y to show how full the crate is.
        fill = add(new Box(HALF_W - 0.02f, 0.5f, HALF_D - 0.02f), 0, 0, 0, fillMaterial);
        fill.setCullHint(CullHint.Always);
    }

    private Geometry add(Box mesh, float x, float y, float z, Material material) {
        Geometry geom = new Geometry("CratePart", mesh);
        geom.setMaterial(material);
        geom.setLocalTranslation(x, y, z);
        node.attachChild(geom);
        return geom;
    }

    public Node node() {
        return node;
    }

    /** Call each frame; only touches the scene when the contents changed. */
    public void update(OutputSource source, int capacity) {
        int count = source.outputCount();
        ItemType type = source.outputType();
        if (count == shownCount && type == shownType) {
            return;
        }
        shownCount = count;
        shownType = type;
        if (count == 0 || type == null) {
            fill.setCullHint(CullHint.Always);
            return;
        }
        ColorRGBA color = Materials.hex(type.color());
        fillMaterial.setColor("Diffuse", color);
        fillMaterial.setColor("Ambient", color);
        float height = Math.max(0.02f, FILL_MAX * Math.min(1f, (float) count / capacity));
        fill.setLocalScale(1, height, 1);
        fill.setLocalTranslation(0, 0.03f + height / 2, 0);
        fill.setCullHint(CullHint.Inherit);
    }
}
