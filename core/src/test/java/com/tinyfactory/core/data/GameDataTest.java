package com.tinyfactory.core.data;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GameDataTest {

    private final GameData data = GameData.loadDefault();

    @Test
    void loadsAllJsonFiles() {
        assertEquals(20, data.items().size());
        assertEquals(8, data.machines().size());
        assertFalse(data.recipes().isEmpty());
        assertEquals("Assembler T1", data.machine("assembler_t1").name());
        assertEquals(ItemCategory.PART, data.item("hinge").category());
    }

    @Test
    void everyProductCanBeAssembledByT1AndT2() {
        for (ItemType item : data.items()) {
            if (item.category() != ItemCategory.PRODUCT) {
                continue;
            }
            assertTrue(data.recipesFor("assembler_t1").stream().anyMatch(r -> r.output().equals(item.id())),
                    item.id() + " missing on T1");
            assertTrue(data.recipesFor("assembler_t2").stream().anyMatch(r -> r.output().equals(item.id())),
                    item.id() + " missing on T2");
        }
    }

    @Test
    void assemblyRecipesHaveAMainComponentAndAttachments() {
        Recipe fan = data.recipe("assemble_desk_fan");

        assertEquals("plastic_casing", fan.main());
        assertEquals(List.of("motor", "fan_blades"), fan.attachments());
        assertTrue(data.recipe("print_gear").attachments().isEmpty(), "printing has no main component");
    }

    @Test
    void partsAreReusedAcrossProducts() {
        long usesOfCircuitBoard = data.recipesFor("assembler_t1").stream()
                .filter(r -> r.inputs().containsKey("circuit_board"))
                .count();

        assertTrue(usesOfCircuitBoard >= 3, "circuit boards should feed several products");
    }

    @Test
    void everyProductSellsForMoreThanItsParts() {
        for (Recipe r : data.recipesFor("assembler_t1")) {
            int partCost = r.inputs().entrySet().stream()
                    .mapToInt(e -> data.item(e.getKey()).price() * e.getValue())
                    .sum();
            assertTrue(data.item(r.output()).price() > partCost, r.id() + " loses money");
        }
    }

    @Test
    void outputCountDefaultsToOne() {
        assertEquals(1, data.recipe("assemble_remote").outputCount());
    }

    @Test
    void unknownIdsFailClearly() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> data.item("unobtainium"));
        assertTrue(e.getMessage().contains("unobtainium"));
    }

    @Test
    void rejectsRecipesThatReferenceMissingItems() {
        List<ItemType> items = List.of(new ItemType("a", "A", ItemCategory.PART, 1, "#FFFFFF"));
        List<MachineSpec> machines = List.of(new MachineSpec("m", "M", MachineKind.PROCESSOR, 1, 1, 1f));
        List<Recipe> recipes = List.of(new Recipe("r", "m", null, Map.of("a", 1), "missing", 1, 1f));

        assertThrows(IllegalStateException.class, () -> GameData.of(items, machines, recipes));
    }

    @Test
    void rejectsAMainComponentThatIsNotAnInput() {
        List<ItemType> items = List.of(
                new ItemType("a", "A", ItemCategory.PART, 1, "#FFFFFF"),
                new ItemType("b", "B", ItemCategory.PRODUCT, 5, "#FFFFFF"));
        List<MachineSpec> machines = List.of(new MachineSpec("m", "M", MachineKind.PROCESSOR, 1, 1, 1f));
        List<Recipe> recipes = List.of(new Recipe("r", "m", "b", Map.of("a", 1), "b", 1, 1f));

        assertThrows(IllegalStateException.class, () -> GameData.of(items, machines, recipes));
    }
}
