package com.tinyfactory.core.progress;

import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.data.ItemCategory;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.data.LevelSpec;

import java.util.ArrayList;
import java.util.List;

/** XP, the player's level, and what that level has unlocked. */
public final class Progression {

    private final GameData data;
    private final List<LevelSpec> levels;
    private int xp;
    private int level = 1;

    public Progression(GameData data) {
        this.data = data;
        this.levels = data.levels();
    }

    /**
     * Adds XP.
     *
     * @return levels reached by this XP, in order (usually none)
     */
    public List<LevelSpec> addXp(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("XP can't be negative");
        }
        xp += amount;
        List<LevelSpec> reached = new ArrayList<>();
        while (level < levels.size() && xp >= levels.get(level).xp()) {
            level++;
            reached.add(levels.get(level - 1));
        }
        return reached;
    }

    public int xp() {
        return xp;
    }

    public int level() {
        return level;
    }

    /** XP needed for the next level, or -1 at the top level. */
    public int xpForNextLevel() {
        return level < levels.size() ? levels.get(level).xp() : -1;
    }

    /** True if the current level (or an earlier one) unlocks this id. With no level data, everything is unlocked. */
    public boolean isUnlocked(String id) {
        if (levels.isEmpty()) {
            return true;
        }
        for (int i = 0; i < level; i++) {
            if (levels.get(i).unlocks().contains(id)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether the shop sells this to the player now: parts used by an unlocked product, and
     * materials or equipment their level has unlocked. Products are never sold.
     */
    public boolean canBuy(ItemType item) {
        return item.category() != ItemCategory.PRODUCT && levelToBuy(item) <= level;
    }

    /**
     * The level at which the shop starts selling this (a part: the lowest level of a product that
     * uses it). Returns {@link Integer#MAX_VALUE} if no level does; with no level data, 1.
     */
    public int levelToBuy(ItemType item) {
        if (levels.isEmpty()) {
            return 1;
        }
        if (item.category() == ItemCategory.PART) {
            int best = Integer.MAX_VALUE;
            for (com.tinyfactory.core.data.Recipe r : data.recipes()) {
                if (r.inputs().containsKey(item.id())
                        && data.item(r.output()).category() == ItemCategory.PRODUCT) {
                    best = Math.min(best, levelUnlocking(r.output()));
                }
            }
            return best;
        }
        return levelUnlocking(item.id());
    }

    private int levelUnlocking(String id) {
        for (LevelSpec l : levels) {
            if (l.unlocks().contains(id)) {
                return l.level();
            }
        }
        return Integer.MAX_VALUE;
    }

    public List<ItemType> unlockedProducts() {
        return data.items().stream()
                .filter(i -> i.category() == ItemCategory.PRODUCT && isUnlocked(i.id()))
                .toList();
    }
}
