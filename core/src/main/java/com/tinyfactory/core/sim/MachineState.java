package com.tinyfactory.core.sim;

/** Shown to the player as a status light. */
public enum MachineState {
    /** Nothing to do. */
    IDLE,
    /** Moving or processing items. */
    WORKING,
    /** Has output but nowhere to put it. */
    BLOCKED
}
