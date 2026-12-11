package com.tinyfactory.core.assembly;

import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.data.Recipe;
import com.tinyfactory.core.sim.OutputSource;
import com.tinyfactory.core.sim.Restockable;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The workbench where the player assembles products by hand.
 *
 * <p>The player drags parts from the trays onto the work mat: first the main component, then
 * each attachment in any order. When every part is on, the finished product is packed into
 * the output crate. The game handles the dragging; this class holds the rules and the state.
 *
 * <p>Uses the same recipes as the Assembler T1, so a product can be made by hand first and
 * by machine later.
 */
public class Workstation implements Restockable, OutputSource {

    public static final int TRAY_CAPACITY = 10;
    public static final int OUTPUT_CAPACITY = 10;

    /** What happened when the player tried to put a part on the mat. */
    public enum PlaceResult {
        PLACED,
        /** The main component has to go on first. */
        NEED_MAIN_FIRST,
        /** The current product doesn't use this part. */
        NOT_IN_RECIPE,
        /** That part is already on the product. */
        ALREADY_ATTACHED,
        /** The tray for this part is empty. */
        TRAY_EMPTY,
        /** The output crate is full, so there's nowhere for a new product to go. */
        OUTPUT_FULL,
        /** A finished product is still on the mat; pack it first. */
        PRODUCT_WAITING
    }

    private final GameData data;
    private final List<Recipe> recipes;
    private Recipe recipe;

    /** Part stock by item id. Kept when switching products, so nothing is lost. */
    private final Map<String, Integer> trays = new HashMap<>();
    private boolean mainPlaced;
    private final Set<String> attached = new LinkedHashSet<>();
    private int outputCount;
    private ItemType outputType;
    private int totalAssembled;

    /** @param recipeMachine whose recipes it can make (the Assembler T1's) */
    public Workstation(GameData data, String recipeMachine) {
        this.data = data;
        this.recipes = data.recipesFor(recipeMachine).stream().filter(r -> r.main() != null).toList();
        if (recipes.isEmpty()) {
            throw new IllegalArgumentException("No hand-assembly recipes for " + recipeMachine);
        }
        this.recipe = recipes.get(0);
    }

    // ---- choosing what to make ---------------------------------------------------------

    public List<Recipe> recipes() {
        return recipes;
    }

    public Recipe recipe() {
        return recipe;
    }

    public ItemType product() {
        return data.item(recipe.output());
    }

    /** The product can only change with the mat clear and the output crate empty. */
    public boolean canChangeRecipe() {
        return !mainPlaced && outputCount == 0;
    }

    /** @return false if the switch isn't allowed right now */
    public boolean selectRecipe(Recipe newRecipe) {
        if (!recipes.contains(newRecipe)) {
            throw new IllegalArgumentException(newRecipe.id() + " can't be made at the workstation");
        }
        if (!canChangeRecipe()) {
            return false;
        }
        recipe = newRecipe;
        return true;
    }

    /** Switches to the next product in the list. */
    public boolean selectNextRecipe() {
        return selectRecipe(recipes.get((recipes.indexOf(recipe) + 1) % recipes.size()));
    }

    // ---- assembling --------------------------------------------------------------------

    public ItemType mainPart() {
        return data.item(recipe.main());
    }

    public List<String> attachments() {
        return recipe.attachments();
    }

    /** Every part of the current product, main component first; the order the trays are in. */
    public List<String> parts() {
        List<String> parts = new java.util.ArrayList<>();
        parts.add(recipe.main());
        parts.addAll(recipe.attachments());
        return List.copyOf(parts);
    }

    public boolean isMainPlaced() {
        return mainPlaced;
    }

    public boolean isAttached(String partId) {
        return attached.contains(partId);
    }

    public Set<String> attached() {
        return Collections.unmodifiableSet(attached);
    }

    /** True when every part is on and the product is waiting to be packed. */
    public boolean isComplete() {
        return mainPlaced && attached.size() == recipe.attachments().size();
    }

    /** What would happen if the player put this part on the mat now. Changes nothing. */
    public PlaceResult check(String partId) {
        if (isComplete()) {
            return PlaceResult.PRODUCT_WAITING;
        }
        Integer amount = recipe.inputs().get(partId);
        if (amount == null) {
            return PlaceResult.NOT_IN_RECIPE;
        }
        boolean isMain = partId.equals(recipe.main());
        if (!mainPlaced && !isMain) {
            return PlaceResult.NEED_MAIN_FIRST;
        }
        if ((isMain && mainPlaced) || attached.contains(partId)) {
            return PlaceResult.ALREADY_ATTACHED;
        }
        if (isMain && outputCount + recipe.outputCount() > OUTPUT_CAPACITY) {
            return PlaceResult.OUTPUT_FULL;
        }
        if (trayCount(partId) < amount) {
            return PlaceResult.TRAY_EMPTY;
        }
        return PlaceResult.PLACED;
    }

    /** Takes the part from its tray and puts it on the product, if the rules allow it. */
    public PlaceResult place(String partId) {
        PlaceResult result = check(partId);
        if (result != PlaceResult.PLACED) {
            return result;
        }
        trays.merge(partId, -recipe.inputs().get(partId), Integer::sum);
        if (partId.equals(recipe.main())) {
            mainPlaced = true;
        } else {
            attached.add(partId);
        }
        return result;
    }

    /**
     * Moves the finished product from the mat into the output crate.
     *
     * @return false if the product isn't finished
     */
    public boolean pack() {
        if (!isComplete()) {
            return false;
        }
        outputType = product();
        outputCount += recipe.outputCount();
        totalAssembled += recipe.outputCount();
        mainPlaced = false;
        attached.clear();
        return true;
    }

    /** How many products this bench has made in total. */
    public int totalAssembled() {
        return totalAssembled;
    }

    // ---- trays -------------------------------------------------------------------------

    public int trayCount(String itemId) {
        return trays.getOrDefault(itemId, 0);
    }

    @Override
    public int spaceFor(ItemType type) {
        if (!recipe.inputs().containsKey(type.id())) {
            return 0;
        }
        return Math.max(0, TRAY_CAPACITY - trayCount(type.id()));
    }

    @Override
    public int restock(ItemType type, int count) {
        int taken = Math.min(count, spaceFor(type));
        if (taken > 0) {
            trays.merge(type.id(), taken, Integer::sum);
        }
        return taken;
    }

    // ---- output crate ------------------------------------------------------------------

    @Override
    public ItemType outputType() {
        return outputCount == 0 ? null : outputType;
    }

    @Override
    public int outputCount() {
        return outputCount;
    }

    @Override
    public int takeOutput(int max) {
        int taken = Math.min(Math.max(0, max), outputCount);
        outputCount -= taken;
        return taken;
    }
}
