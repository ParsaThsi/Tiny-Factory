package com.tinyfactory.core.data;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * All items, machines and recipes in the game. Content lives in JSON so new recipes
 * need no code changes. Loading checks that every reference points at something real.
 */
public final class GameData {

    private final Map<String, ItemType> items;
    private final Map<String, MachineSpec> machines;
    private final Map<String, Recipe> recipes;
    private final List<LevelSpec> levels;

    private GameData(List<ItemType> items, List<MachineSpec> machines, List<Recipe> recipes, List<LevelSpec> levels) {
        this.items = indexById(items, ItemType::id, "item");
        this.machines = indexById(machines, MachineSpec::id, "machine");
        this.recipes = indexById(recipes, Recipe::id, "recipe");
        this.levels = List.copyOf(levels);
        validate();
    }

    /** Loads data/items.json, machines.json, recipes.json and levels.json from the classpath. */
    public static GameData loadDefault() {
        ObjectMapper mapper = new ObjectMapper();
        return new GameData(
                read(mapper, "/data/items.json", new TypeReference<List<ItemType>>() { }),
                read(mapper, "/data/machines.json", new TypeReference<List<MachineSpec>>() { }),
                read(mapper, "/data/recipes.json", new TypeReference<List<Recipe>>() { }),
                read(mapper, "/data/levels.json", new TypeReference<List<LevelSpec>>() { }));
    }

    public static GameData of(List<ItemType> items, List<MachineSpec> machines, List<Recipe> recipes) {
        return new GameData(items, machines, recipes, List.of());
    }

    public static GameData of(List<ItemType> items, List<MachineSpec> machines, List<Recipe> recipes,
                              List<LevelSpec> levels) {
        return new GameData(items, machines, recipes, levels);
    }

    /** Player levels in order, level 1 first. */
    public List<LevelSpec> levels() {
        return levels;
    }

    public ItemType item(String id) {
        return require(items, id, "item");
    }

    public MachineSpec machine(String id) {
        return require(machines, id, "machine");
    }

    public Recipe recipe(String id) {
        return require(recipes, id, "recipe");
    }

    /** Recipes a machine can run, in the order they appear in the JSON. */
    public List<Recipe> recipesFor(String machineId) {
        return recipes.values().stream().filter(r -> r.machine().equals(machineId)).toList();
    }

    public Collection<ItemType> items() {
        return Collections.unmodifiableCollection(items.values());
    }

    public Collection<MachineSpec> machines() {
        return Collections.unmodifiableCollection(machines.values());
    }

    public Collection<Recipe> recipes() {
        return Collections.unmodifiableCollection(recipes.values());
    }

    private void validate() {
        for (int i = 0; i < levels.size(); i++) {
            LevelSpec level = levels.get(i);
            if (level.level() != i + 1) {
                throw new IllegalStateException("Levels must be numbered 1, 2, 3... in order; found " + level.level());
            }
            if (i == 0 ? level.xp() != 0 : level.xp() <= levels.get(i - 1).xp()) {
                throw new IllegalStateException("Level 1 needs 0 XP and each level needs more than the last: " + level);
            }
        }
        for (Recipe r : recipes.values()) {
            MachineSpec m = machines.get(r.machine());
            if (m == null || m.kind() != MachineKind.PROCESSOR) {
                throw new IllegalStateException("Recipe " + r.id() + " uses unknown or non-processing machine " + r.machine());
            }
            if (r.inputs().isEmpty()) {
                throw new IllegalStateException("Recipe " + r.id() + " has no inputs");
            }
            for (Map.Entry<String, Integer> in : r.inputs().entrySet()) {
                if (!items.containsKey(in.getKey()) || in.getValue() <= 0) {
                    throw new IllegalStateException("Recipe " + r.id() + " has a bad input: " + in);
                }
            }
            if (r.main() != null && !r.inputs().containsKey(r.main())) {
                throw new IllegalStateException("Recipe " + r.id() + " main component " + r.main() + " is not an input");
            }
            if (!items.containsKey(r.output())) {
                throw new IllegalStateException("Recipe " + r.id() + " outputs unknown item " + r.output());
            }
            if (r.seconds() <= 0) {
                throw new IllegalStateException("Recipe " + r.id() + " must take some time");
            }
        }
    }

    private static <T> List<T> read(ObjectMapper mapper, String path, TypeReference<List<T>> type) {
        try (InputStream in = GameData.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Missing data file on classpath: " + path);
            }
            return mapper.readValue(in, type);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + path, e);
        }
    }

    private static <T> Map<String, T> indexById(List<T> list, Function<T, String> id, String what) {
        return list.stream().collect(Collectors.toMap(id, Function.identity(),
                (a, b) -> { throw new IllegalStateException("Duplicate " + what + " id: " + id.apply(a)); },
                LinkedHashMap::new));
    }

    private static <T> T require(Map<String, T> map, String id, String what) {
        T value = map.get(id);
        if (value == null) {
            throw new IllegalArgumentException("Unknown " + what + ": " + id);
        }
        return value;
    }
}
