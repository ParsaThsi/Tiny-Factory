package com.tinyfactory.core.data;

import java.util.List;

/**
 * One player level, loaded from data/levels.json.
 *
 * @param xp      total XP needed to reach it
 * @param unlocks ids of products, machines or features it unlocks (e.g. "desk_fan", "assembler_t1")
 */
public record LevelSpec(int level, int xp, List<String> unlocks) {

    public LevelSpec {
        unlocks = unlocks == null ? List.of() : List.copyOf(unlocks);
    }
}
