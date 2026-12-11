package com.tinyfactory.game;

import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.font.Rectangle;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Node;

/** HUD text with a dark copy drawn just behind it, so it reads on light and dark backgrounds. */
public final class ShadowedText {

    private static final ColorRGBA SHADOW = new ColorRGBA(0f, 0f, 0f, 0.85f);

    private final Node node = new Node("ShadowedText");
    private final BitmapText text;
    private final BitmapText shadow;

    public ShadowedText(BitmapFont font, float scale, ColorRGBA color) {
        shadow = new BitmapText(font);
        text = new BitmapText(font);
        for (BitmapText t : new BitmapText[] {shadow, text}) {
            t.setSize(font.getCharSet().getRenderedSize() * scale);
        }
        shadow.setColor(SHADOW);
        shadow.setLocalTranslation(1.5f, -1.5f, 0);
        text.setLocalTranslation(0, 0, 0.5f);
        text.setColor(color);
        node.attachChild(shadow);
        node.attachChild(text);
    }

    public Node node() {
        return node;
    }

    public void setText(String value) {
        if (!value.equals(text.getText())) {
            text.setText(value);
            shadow.setText(value);
        }
    }

    public void setColor(ColorRGBA color) {
        text.setColor(color);
    }

    /** Centres the text across the screen with its top edge at y. */
    public void center(float screenWidth, float y) {
        for (BitmapText t : new BitmapText[] {shadow, text}) {
            t.setBox(new Rectangle(0, 0, screenWidth, 160));
            t.setAlignment(BitmapFont.Align.Center);
        }
        node.setLocalTranslation(0, y, 1);
    }

    /** Puts the text's top-left corner at (x, y). */
    public void moveTo(float x, float y) {
        node.setLocalTranslation(x, y, 1);
    }
}
