package com.tinyfactory.core.data;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a processing machine (or the workstation) makes, loaded from data/recipes.json.
 *
 * @param machine     id of the machine that runs this recipe
 * @param main        the main component that parts attach to during manual assembly; null for
 *                    simple one-input recipes like 3D printing
 * @param inputs      item id to amount needed per run, in the order they're listed in the JSON
 * @param outputCount items produced per run; 1 if left out of the JSON
 * @param seconds     time per run at machine speed 1.0
 */
public record Recipe(String id, String machine, String main, Map<String, Integer> inputs,
                     String output, int outputCount, float seconds) {

    public Recipe {
        if (outputCount <= 0) {
            outputCount = 1;
        }
        inputs = Collections.unmodifiableMap(new LinkedHashMap<>(inputs));
    }

    /** The parts attached to the main component, in order. Empty if there's no main component. */
    public List<String> attachments() {
        if (main == null) {
            return List.of();
        }
        return inputs.keySet().stream().filter(id -> !id.equals(main)).toList();
    }
}
