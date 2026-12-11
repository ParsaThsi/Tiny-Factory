package com.tinyfactory.core.data;

import java.util.Map;

/**
 * What a processing machine makes, loaded from data/recipes.json.
 *
 * @param machine     id of the machine that runs this recipe
 * @param inputs      item id to amount needed per run
 * @param outputCount items produced per run; 1 if left out of the JSON
 * @param seconds     time per run at machine speed 1.0
 */
public record Recipe(String id, String machine, Map<String, Integer> inputs,
                     String output, int outputCount, float seconds) {

    public Recipe {
        if (outputCount <= 0) {
            outputCount = 1;
        }
        inputs = Map.copyOf(inputs);
    }
}
