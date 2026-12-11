package com.tinyfactory.core.data;

/** Decides which simulation class a machine uses. */
public enum MachineKind {
    /** Moves items one tile forward. */
    BELT,
    /** Puts delivered materials onto a belt. */
    HOPPER,
    /** Turns inputs into an output using a recipe (printer, press, assembler). */
    PROCESSOR,
    /** Accepts finished items and ships them. */
    DOCK
}
