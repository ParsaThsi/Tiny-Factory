package com.tinyfactory.game.interact;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.tinyfactory.game.Materials;

/**
 * A cardboard box in the 3D world: the core {@link com.tinyfactory.core.logistics.Box} data plus
 * its model. The coloured label on top matches the item inside and turns grey when empty.
 */
public final class BoxEntity {

    public static final float HALF_W = 0.25f;
    public static final float HALF_H = 0.17f;
    public static final float HALF_D = 0.2f;
    public static final float HEIGHT = HALF_H * 2;

    private static final ColorRGBA CARDBOARD = new ColorRGBA(0.72f, 0.53f, 0.33f, 1f);
    private static final ColorRGBA TAPE = new ColorRGBA(0.86f, 0.72f, 0.52f, 1f);
    private static final ColorRGBA EMPTY_LABEL = new ColorRGBA(0.55f, 0.55f, 0.55f, 1f);

    private final com.tinyfactory.core.logistics.Box box;
    private final Node node;
    private final Material labelMaterial;
    private boolean labelShowsEmpty;

    /** Where the box sits on the floor, in grid coordinates (only meaningful when not held). */
    private float gridX;
    private float gridZ;

    public BoxEntity(AssetManager assets, com.tinyfactory.core.logistics.Box box) {
        this.box = box;
        this.node = new Node("Box-" + box.id());

        Geometry body = new Geometry("Cardboard", new Box(HALF_W, HALF_H, HALF_D));
        body.setMaterial(Materials.lit(assets, CARDBOARD));
        node.attachChild(body);

        Geometry tape = new Geometry("Tape", new Box(0.04f, 0.003f, HALF_D));
        tape.setMaterial(Materials.lit(assets, TAPE));
        tape.setLocalTranslation(0, HALF_H + 0.003f, 0);
        node.attachChild(tape);

        labelMaterial = Materials.lit(assets, Materials.hex(box.type().color()));
        Geometry label = new Geometry("Label", new Box(0.09f, 0.004f, 0.08f));
        label.setMaterial(labelMaterial);
        label.setLocalTranslation(0.13f, HALF_H + 0.004f, 0);
        node.attachChild(label);
        // Same label on the side facing the player when carried, so you can see what you hold.
        Geometry sideLabel = new Geometry("SideLabel", new Box(0.09f, 0.07f, 0.004f));
        sideLabel.setMaterial(labelMaterial);
        sideLabel.setLocalTranslation(0, 0, -HALF_D - 0.004f);
        node.attachChild(sideLabel);

        refresh();
    }

    /** Updates the label after items were taken out. */
    public void refresh() {
        if (box.isEmpty() && !labelShowsEmpty) {
            labelMaterial.setColor("Diffuse", EMPTY_LABEL);
            labelMaterial.setColor("Ambient", EMPTY_LABEL);
            labelShowsEmpty = true;
        }
    }

    public com.tinyfactory.core.logistics.Box box() {
        return box;
    }

    public Node node() {
        return node;
    }

    public float gridX() {
        return gridX;
    }

    public float gridZ() {
        return gridZ;
    }

    void setGridPosition(float x, float z) {
        this.gridX = x;
        this.gridZ = z;
    }
}
