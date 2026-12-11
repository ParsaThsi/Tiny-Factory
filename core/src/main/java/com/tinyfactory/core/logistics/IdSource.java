package com.tinyfactory.core.logistics;

/** Hands out unique box ids, so delivered boxes and collected crates never clash. */
public final class IdSource {

    private long next = 1;

    public long next() {
        return next++;
    }
}
