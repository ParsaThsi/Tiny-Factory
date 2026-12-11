package com.tinyfactory.core.sim;

import com.tinyfactory.core.data.ItemType;

/** Something with an output crate of finished items that the player can empty into a box. */
public interface OutputSource {

    /** What's in the output crate, or null if it's empty. */
    ItemType outputType();

    int outputCount();

    /**
     * Takes up to {@code max} items of {@link #outputType()} out of the crate.
     *
     * @return how many were taken
     */
    int takeOutput(int max);
}
