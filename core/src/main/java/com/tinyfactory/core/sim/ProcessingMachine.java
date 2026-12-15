package com.tinyfactory.core.sim;

import com.tinyfactory.core.data.ItemType;
import com.tinyfactory.core.data.MachineSpec;
import com.tinyfactory.core.data.Recipe;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * A machine that runs a recipe: the 3D printer, metal press and assemblers all use this class
 * with different data. Items come in through any side except the front (or straight from a
 * box), collect in an input buffer and get processed. Finished items go into an output crate
 * that the player empties by hand; if a belt or dock sits in front, they leave that way instead.
 */
public class ProcessingMachine extends Building implements Restockable, OutputSource {

    /** Per input item; one box (10) fills a slot. */
    public static final int INPUT_CAPACITY = 10;
    /** The output crate holds one box worth. A full crate stops the machine. */
    public static final int OUTPUT_CAPACITY = 10;

    private Recipe recipe;
    private final Map<String, Integer> inputs = new HashMap<>();
    private final Deque<Item> outputs = new ArrayDeque<>();

    private boolean working;
    private int progressTicks;
    private int requiredTicks;
    private MachineState state = MachineState.IDLE;

    ProcessingMachine(Factory factory, MachineSpec spec, GridPos pos, Direction facing, Recipe recipe) {
        super(factory, spec, pos, facing);
        this.recipe = recipe;
    }

    /**
     * The recipe can change only while nothing is loaded or in progress, so no parts get lost.
     * The player unloads parts first ({@link #takeInput}).
     */
    public boolean canChangeRecipe() {
        return !working && inputs.values().stream().allMatch(n -> n == 0);
    }

    /**
     * Switches what the machine makes.
     *
     * @return false if parts are still loaded or a run is in progress
     * @throws IllegalArgumentException if the recipe belongs to another machine
     */
    public boolean setRecipe(Recipe newRecipe) {
        if (!newRecipe.machine().equals(spec().id())) {
            throw new IllegalArgumentException(newRecipe.id() + " can't run on " + spec().id());
        }
        if (newRecipe.equals(recipe)) {
            return true;
        }
        if (!canChangeRecipe()) {
            return false;
        }
        recipe = newRecipe;
        inputs.clear();
        progressTicks = 0;
        return true;
    }

    /**
     * Takes loaded parts back out, e.g. into a box.
     *
     * @return how many were taken
     */
    public int takeInput(String itemId, int max) {
        int taken = Math.min(Math.max(0, max), inputCount(itemId));
        if (taken > 0) {
            inputs.merge(itemId, -taken, Integer::sum);
        }
        return taken;
    }

    @Override
    public boolean accept(Item item, Direction fromSide) {
        if (fromSide == facing()) {
            return false;
        }
        return restock(item.type(), 1) == 1;
    }

    @Override
    public int spaceFor(ItemType type) {
        if (recipe == null) {
            return 0;
        }
        Integer needed = recipe.inputs().get(type.id());
        if (needed == null) {
            return 0; // not an ingredient of the current recipe
        }
        return Math.max(0, Math.max(INPUT_CAPACITY, needed) - inputs.getOrDefault(type.id(), 0));
    }

    @Override
    public int restock(ItemType type, int count) {
        int taken = Math.min(count, spaceFor(type));
        if (taken > 0) {
            inputs.merge(type.id(), taken, Integer::sum);
        }
        return taken;
    }

    @Override
    protected void tick(long tick) {
        boolean finishedButBlocked = false;
        if (working) {
            if (progressTicks < requiredTicks) {
                progressTicks++;
            }
            if (progressTicks >= requiredTicks) {
                boolean sameProduct = outputs.isEmpty()
                        || outputs.peekFirst().type().id().equals(recipe.output());
                if (sameProduct && outputs.size() + recipe.outputCount() <= OUTPUT_CAPACITY) {
                    for (int i = 0; i < recipe.outputCount(); i++) {
                        outputs.addLast(factory.createItem(factory.data().item(recipe.output())));
                    }
                    working = false;
                } else {
                    finishedButBlocked = true;
                }
            }
        }

        if (!working && recipe != null && hasAllInputs()) {
            recipe.inputs().forEach((id, amount) -> inputs.merge(id, -amount, Integer::sum));
            working = true;
            progressTicks = 0;
            requiredTicks = Math.max(1, Math.round(recipe.seconds() * Factory.TICKS_PER_SECOND / spec().speed()));
        }

        if (!outputs.isEmpty() && pushForward(outputs.peekFirst())) {
            outputs.pollFirst();
        }

        if (finishedButBlocked || (!working && outputs.size() >= OUTPUT_CAPACITY)) {
            state = MachineState.BLOCKED;
        } else {
            state = working ? MachineState.WORKING : MachineState.IDLE;
        }
    }

    private boolean hasAllInputs() {
        for (Map.Entry<String, Integer> need : recipe.inputs().entrySet()) {
            if (inputs.getOrDefault(need.getKey(), 0) < need.getValue()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public MachineState state() {
        return state;
    }

    public Recipe recipe() {
        return recipe;
    }

    public int inputCount(String itemId) {
        return inputs.getOrDefault(itemId, 0);
    }

    @Override
    public int outputCount() {
        return outputs.size();
    }

    @Override
    public ItemType outputType() {
        return outputs.isEmpty() ? null : outputs.peekFirst().type();
    }

    @Override
    public int takeOutput(int max) {
        ItemType type = outputType();
        int taken = 0;
        while (taken < max && !outputs.isEmpty() && outputs.peekFirst().type().equals(type)) {
            outputs.pollFirst();
            taken++;
        }
        return taken;
    }

    /** 0..1 progress of the current run, for progress bars. */
    public float progress() {
        return working && requiredTicks > 0 ? (float) progressTicks / requiredTicks : 0f;
    }
}
