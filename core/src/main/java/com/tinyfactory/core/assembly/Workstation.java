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
import java.util.function.Predicate;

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
        PRODUCT_WAITING,
        /** The output crate holds a different product; empty it before making this one. */
        CRATE_HAS_OTHER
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
    private Predicate<String> productAvailable = id -> true;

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

    /**
     * The product can change whenever the mat is clear. If the crate still holds the old
     * product, new products can't be packed until it's emptied (see {@link PlaceResult#CRATE_HAS_OTHER}).
     */
    public boolean canChangeRecipe() {
        return !mainPlaced;
    }

    /** Limits which products can be chosen, e.g. to those the player's level has unlocked. */
    public void setProductFilter(Predicate<String> productAvailable) {
        this.productAvailable = productAvailable;
    }

    public boolean isAvailable(Recipe r) {
        return productAvailable.test(r.output());
    }

    /** @return false if the switch isn't allowed right now, or the product is still locked */
    public boolean selectRecipe(Recipe newRecipe) {
        if (!recipes.contains(newRecipe)) {
            throw new IllegalArgumentException(newRecipe.id() + " can't be made at the workstation");
        }
        if (!canChangeRecipe() || !isAvailable(newRecipe)) {
            return false;
        }
        recipe = newRecipe;
        return true;
    }

    /** Switches to the next available product in the list. Returns false if there's no other. */
    public boolean selectNextRecipe() {
        int start = recipes.indexOf(recipe);
        for (int step = 1; step < recipes.size(); step++) {
            Recipe next = recipes.get((start + step) % recipes.size());
            if (isAvailable(next)) {
                return selectRecipe(next);
            }
        }
        return false;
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
        if (isMain && outputCount > 0 && !outputType.equals(product())) {
            return PlaceResult.CRATE_HAS_OTHER;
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

    /**
     * Takes the parts off the mat and puts them back in their trays (trays may go over
     * {@link #TRAY_CAPACITY} for a moment). Useful to switch product half-way.
     *
     * @return how many parts went back
     */
    public int clearMat() {
        int returned = 0;
        if (mainPlaced) {
            trays.merge(recipe.main(), recipe.inputs().get(recipe.main()), Integer::sum);
            returned++;
        }
        for (String part : attached) {
            trays.merge(part, recipe.inputs().get(part), Integer::sum);
            returned++;
        }
        mainPlaced = false;
        attached.clear();
        return returned;
    }

    /**
     * Takes parts out of a tray, e.g. to put them back in a box.
     *
     * @return how many were taken
     */
    public int takeFromTray(String partId, int max) {
        int taken = Math.min(Math.max(0, max), trayCount(partId));
        if (taken > 0) {
            trays.merge(partId, -taken, Integer::sum);
        }
        return taken;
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
