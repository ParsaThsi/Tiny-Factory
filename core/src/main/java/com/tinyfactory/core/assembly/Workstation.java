package com.tinyfactory.core.assembly;

import com.tinyfactory.core.data.GameData;
import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.data.Recipe;
import com.tinyfactory.core.sim.Factory;
import com.tinyfactory.core.sim.OutputSource;
import com.tinyfactory.core.sim.Restockable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The workbench where the player assembles products by hand.
 *
 * <p>A product is built in steps: first the main component, then each attachment. The player
 * starts each step with E; a step takes {@link #STEP_TICKS} to finish. Parts come from trays
 * that are restocked from boxes, and finished products go into an output crate.
 *
 * <p>Uses the same recipes as the Assembler T1, so a product can be made by hand first and
 * by machine later.
 */
public class Workstation implements Restockable, OutputSource {

    public static final int TRAY_CAPACITY = 10;
    public static final int OUTPUT_CAPACITY = 10;
    /** 1.5 seconds per step: a 3-part product takes about 5 seconds with the key presses. */
    public static final int STEP_TICKS = 30;

    public enum Status {
        /** The next step can start. */
        READY,
        /** A step is in progress. */
        WORKING,
        /** The tray for the next part is empty. */
        MISSING_PART,
        /** The output crate is full; empty it before starting another product. */
        OUTPUT_FULL
    }

    private final GameData data;
    private final List<Recipe> recipes;
    private Recipe recipe;

    /** Part stock by item id. Kept when switching products, so nothing is lost. */
    private final Map<String, Integer> trays = new HashMap<>();
    private int stepsDone;
    private int stepTicksLeft;
    private int outputCount;
    private ItemType outputType;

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

    /** The product can only change with nothing half-built and the output crate empty. */
    public boolean canChangeRecipe() {
        return stepsDone == 0 && stepTicksLeft == 0 && outputCount == 0;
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

    /** The parts of the current product in build order: main component first. */
    public List<String> steps() {
        List<String> steps = new ArrayList<>();
        steps.add(recipe.main());
        steps.addAll(recipe.attachments());
        return Collections.unmodifiableList(steps);
    }

    /** How many parts of the current product are already on the bench. */
    public int stepsDone() {
        return stepsDone;
    }

    /** The part the next (or current) step uses. */
    public ItemType nextPart() {
        return data.item(steps().get(stepsDone));
    }

    public Status status() {
        if (stepTicksLeft > 0) {
            return Status.WORKING;
        }
        if (stepsDone == 0 && outputCount + recipe.outputCount() > OUTPUT_CAPACITY) {
            return Status.OUTPUT_FULL;
        }
        String part = steps().get(stepsDone);
        if (trayCount(part) < recipe.inputs().get(part)) {
            return Status.MISSING_PART;
        }
        return Status.READY;
    }

    /**
     * Starts the next step: takes the part from its tray and begins attaching it.
     *
     * @return false if the step can't start (see {@link #status()})
     */
    public boolean startStep() {
        if (status() != Status.READY) {
            return false;
        }
        String part = steps().get(stepsDone);
        trays.merge(part, -recipe.inputs().get(part), Integer::sum);
        stepTicksLeft = STEP_TICKS;
        return true;
    }

    /** 0..1 progress of the step being worked on. */
    public float stepProgress() {
        return stepTicksLeft == 0 ? 0f : 1f - (float) stepTicksLeft / STEP_TICKS;
    }

    /** Call once per simulation tick. */
    public void tick() {
        if (stepTicksLeft == 0) {
            return;
        }
        stepTicksLeft--;
        if (stepTicksLeft == 0) {
            stepsDone++;
            if (stepsDone == steps().size()) {
                outputType = product();
                outputCount += recipe.outputCount();
                stepsDone = 0;
            }
        }
    }

    /** Seconds one product takes by hand, not counting the time between key presses. */
    public float secondsPerProduct() {
        return (float) steps().size() * STEP_TICKS / Factory.TICKS_PER_SECOND;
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
