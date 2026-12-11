package com.tinyfactory.game;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.tinyfactory.core.CollisionResolver;
import com.tinyfactory.core.FactoryGrid;
import com.tinyfactory.core.Vec2;

/**
 * First-person walking: WASD to move, Shift to sprint, mouse to look.
 *
 * <p>An AppState is jME's unit of game logic: it gets enabled/disabled and receives
 * {@link #update(float)} once per frame. The player's position lives in grid coordinates so
 * the core module's {@link CollisionResolver} can keep them out of walls and machines.
 */
public class PlayerControlState extends BaseAppState implements ActionListener, AnalogListener {

    public static final float EYE_HEIGHT = 1.7f;
    private static final float PLAYER_RADIUS = 0.3f;
    private static final float WALK_SPEED = 4f;
    private static final float SPRINT_SPEED = 7f;
    private static final float MAX_PITCH = FastMath.DEG_TO_RAD * 85f;
    /** Longest frame we simulate in one step, so a lag spike can't fling the player through a wall. */
    private static final float MAX_STEP = 0.1f;

    private static final String FORWARD = "Player_Forward";
    private static final String BACK = "Player_Back";
    private static final String LEFT = "Player_Left";
    private static final String RIGHT = "Player_Right";
    private static final String SPRINT = "Player_Sprint";
    private static final String LOOK_LEFT = "Player_LookLeft";
    private static final String LOOK_RIGHT = "Player_LookRight";
    private static final String LOOK_UP = "Player_LookUp";
    private static final String LOOK_DOWN = "Player_LookDown";
    private static final String[] MAPPINGS = {
            FORWARD, BACK, LEFT, RIGHT, SPRINT, LOOK_LEFT, LOOK_RIGHT, LOOK_UP, LOOK_DOWN
    };

    private final FactoryGrid grid;
    private final WorldCoords coords;

    private Vec2 position;
    /** Turn left/right in radians. 0 faces +Z; positive turns towards +X. */
    private float yaw;
    /** Look up/down in radians. Positive looks down. */
    private float pitch;
    private float mouseSensitivity = 1.2f;

    private boolean forward;
    private boolean back;
    private boolean left;
    private boolean right;
    private boolean sprint;

    private final Quaternion yawRotation = new Quaternion();
    private final Quaternion pitchRotation = new Quaternion();

    public PlayerControlState(FactoryGrid grid, WorldCoords coords, Vec2 spawn, float spawnYaw) {
        this.grid = grid;
        this.coords = coords;
        this.position = spawn;
        this.yaw = spawnYaw;
    }

    @Override
    protected void initialize(Application app) {
        applyToCamera();
    }

    @Override
    protected void cleanup(Application app) {
    }

    @Override
    protected void onEnable() {
        InputManager input = getApplication().getInputManager();
        input.addMapping(FORWARD, new KeyTrigger(KeyInput.KEY_W));
        input.addMapping(BACK, new KeyTrigger(KeyInput.KEY_S));
        input.addMapping(LEFT, new KeyTrigger(KeyInput.KEY_A));
        input.addMapping(RIGHT, new KeyTrigger(KeyInput.KEY_D));
        input.addMapping(SPRINT, new KeyTrigger(KeyInput.KEY_LSHIFT));
        input.addMapping(LOOK_LEFT, new MouseAxisTrigger(MouseInput.AXIS_X, true));
        input.addMapping(LOOK_RIGHT, new MouseAxisTrigger(MouseInput.AXIS_X, false));
        input.addMapping(LOOK_UP, new MouseAxisTrigger(MouseInput.AXIS_Y, false));
        input.addMapping(LOOK_DOWN, new MouseAxisTrigger(MouseInput.AXIS_Y, true));
        input.addListener(this, MAPPINGS);
        input.setCursorVisible(false);
    }

    @Override
    protected void onDisable() {
        InputManager input = getApplication().getInputManager();
        input.removeListener(this);
        for (String mapping : MAPPINGS) {
            input.deleteMapping(mapping);
        }
        input.setCursorVisible(true);
        forward = back = left = right = sprint = false;
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        switch (name) {
            case FORWARD -> forward = isPressed;
            case BACK -> back = isPressed;
            case LEFT -> left = isPressed;
            case RIGHT -> right = isPressed;
            case SPRINT -> sprint = isPressed;
            default -> { }
        }
    }

    @Override
    public void onAnalog(String name, float value, float tpf) {
        float amount = value * mouseSensitivity;
        switch (name) {
            case LOOK_LEFT -> yaw += amount;
            case LOOK_RIGHT -> yaw -= amount;
            case LOOK_UP -> pitch -= amount;
            case LOOK_DOWN -> pitch += amount;
            default -> { }
        }
        pitch = FastMath.clamp(pitch, -MAX_PITCH, MAX_PITCH);
    }

    @Override
    public void update(float tpf) {
        float step = Math.min(tpf, MAX_STEP);

        // Flat forward/left directions from the yaw only, so looking up doesn't slow you down.
        float forwardX = FastMath.sin(yaw);
        float forwardZ = FastMath.cos(yaw);
        float leftX = forwardZ;
        float leftZ = -forwardX;

        float moveX = 0f;
        float moveZ = 0f;
        if (forward) { moveX += forwardX; moveZ += forwardZ; }
        if (back)    { moveX -= forwardX; moveZ -= forwardZ; }
        if (left)    { moveX += leftX;    moveZ += leftZ; }
        if (right)   { moveX -= leftX;    moveZ -= leftZ; }

        float length = FastMath.sqrt(moveX * moveX + moveZ * moveZ);
        if (length > 0f) {
            float distance = (sprint ? SPRINT_SPEED : WALK_SPEED) * step;
            moveX = moveX / length * distance;
            moveZ = moveZ / length * distance;
            position = CollisionResolver.move(grid, position, moveX, moveZ, PLAYER_RADIUS);
        }

        applyToCamera();
    }

    private void applyToCamera() {
        Camera cam = getApplication().getCamera();
        cam.setLocation(coords.gridToWorld(position.x(), position.z(), EYE_HEIGHT));
        yawRotation.fromAngleAxis(yaw, Vector3f.UNIT_Y);
        pitchRotation.fromAngleAxis(pitch, Vector3f.UNIT_X);
        cam.setRotation(yawRotation.mult(pitchRotation));
    }

    /** Points the view; pitch in radians, positive looks down. */
    public void setLook(float newYaw, float newPitch) {
        this.yaw = newYaw;
        this.pitch = FastMath.clamp(newPitch, -MAX_PITCH, MAX_PITCH);
        if (isInitialized()) {
            applyToCamera();
        }
    }

    /** Where the player stands, in grid coordinates. */
    public Vec2 position() {
        return position;
    }

    /** Which way the player faces, in radians (0 = +Z). */
    public float yaw() {
        return yaw;
    }

    public void setMouseSensitivity(float sensitivity) {
        this.mouseSensitivity = sensitivity;
    }
}
