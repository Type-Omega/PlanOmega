package com.typeomega.planomega;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.recipe.RecipeIndex;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RecipeAddFlowTest {

    @AfterEach
    void cleanup() {
        Node.powerBuilder = n -> {};
    }

    @Test
    void normalizeRecipeIdHandlesJemiAndLeadingSlashes() {
        assertEquals("gtceu:electric_blast_furnace/steel",
                RecipeIndex.normalizeRecipeId("jei:/gtceu/electric_blast_furnace/steel"));
        assertEquals("minecraft:iron_ingot_from_smelting_iron_ore",
                RecipeIndex.normalizeRecipeId("/minecraft:iron_ingot_from_smelting_iron_ore"));
        assertEquals("gtceu:macerator/macerate_iron_ore",
                RecipeIndex.normalizeRecipeId("  gtceu:macerator/macerate_iron_ore  "));
    }

    @Test
    void searchFiltersByMachineRecipeIdAndModPrefix() {
        final RecipeRef steel = new RecipeRef(
                "gtceu:electric_blast_furnace/steel", "gtceu:electric_blast_furnace", "Electric Blast Furnace");
        final RecipeRef iron = new RecipeRef(
                "minecraft:iron_ingot_from_smelting", "minecraft:smelting", "Smelting");
        final RecipeIndex index = new RecipeIndex(List.of(steel, iron));

        assertEquals(2, index.search("", 10).size());
        assertEquals(List.of(steel.recipeId()), index.search("@gtceu blast", 10).stream().map(RecipeRef::recipeId).toList());
        assertEquals(List.of(iron.recipeId()), index.search("@minecraft", 10).stream().map(RecipeRef::recipeId).toList());
        assertEquals(1, index.search("", 1).size());
        assertEquals(steel.recipeId(), index.findById("jei:/gtceu/electric_blast_furnace/steel").recipeId());
        assertNull(index.findById("gtceu:does_not_exist"));
    }

    @Test
    void powerNodeInvokesPowerBuilderOnCreateAndRefresh() {
        final AtomicBoolean built = new AtomicBoolean(false);
        Node.powerBuilder = n -> {
            built.set(true);
            n.machineName = "Custom Generator";
        };
        final Node power = Node.power("custom-rate", Map.of(), 10, 20);
        assertTrue(power.isPower());
        assertTrue(built.get());
        assertEquals("Custom Generator", power.machineName);
    }
}
