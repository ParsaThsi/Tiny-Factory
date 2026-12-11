package com.tinyfactory.game;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;

/** Small helpers for the flat-coloured placeholder materials. */
public final class Materials {

    private Materials() {
    }

    /** A material that reacts to lights and shadows. */
    public static Material lit(AssetManager assets, ColorRGBA color) {
        Material mat = new Material(assets, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        mat.setColor("Diffuse", color);
        mat.setColor("Ambient", color);
        return mat;
    }

    /** A material that ignores lighting, e.g. for glowing status lights. */
    public static Material unshaded(AssetManager assets, ColorRGBA color) {
        Material mat = new Material(assets, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", color);
        return mat;
    }

    /** Parses "#RRGGBB" as used in the JSON data files. */
    public static ColorRGBA hex(String hex) {
        int rgb = Integer.parseInt(hex.substring(1), 16);
        return new ColorRGBA(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f, 1f);
    }
}
