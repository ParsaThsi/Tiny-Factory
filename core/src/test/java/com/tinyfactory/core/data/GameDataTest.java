package com.tinyfactory.core.data;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GameDataTest {

    private final GameData data = GameData.loadDefault();

    @Test
    void loadsAllJsonFiles() {
        assertEquals(14, data.items().size());
        assertEquals(9, data.machines().size());
        assertFalse(data.recipes().isEmpty());
        assertEquals("3D Printer", data.machine("printer").name());
        assertEquals(ItemCategory.MATERIAL, data.item("plastic_filament").category());
    }

    @Test
    void printerHasAllThreePlasticRecipes() {
        List<String> outputs = data.recipesFor("printer").stream().map(Recipe::output).toList();

        assertEquals(List.of("plastic_casing", "gear", "phone_stand"), outputs);
    }

    @Test
    void partsAreReusedAcrossRecipes() {
        long usesOfCasing = data.recipes().stream()
                .filter(r -> r.inputs().containsKey("plastic_casing"))
                .count();

        assertTrue(usesOfCasing >= 3, "plastic casing should feed several products");
    }

    @Test
    void outputCountDefaultsToOne() {
        assertEquals(1, data.recipe("assemble_motor").outputCount());
    }

    @Test
    void unknownIdsFailClearly() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> data.item("unobtainium"));
        assertTrue(e.getMessage().contains("unobtainium"));
    }

    @Test
    void rejectsRecipesThatReferenceMissingItems() {
        List<ItemType> items = List.of(new ItemType("a", "A", ItemCategory.MATERIAL, 1, "#FFFFFF"));
        List<MachineSpec> machines = List.of(new MachineSpec("m", "M", MachineKind.PROCESSOR, 1, 1, 1f));
        List<Recipe> recipes = List.of(new Recipe("r", "m", Map.of("a", 1), "missing", 1, 1f));

        assertThrows(IllegalStateException.class, () -> GameData.of(items, machines, recipes));
    }
}
