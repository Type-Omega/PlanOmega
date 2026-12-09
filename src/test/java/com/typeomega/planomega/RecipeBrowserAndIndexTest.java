package com.typeomega.planomega;

import static org.junit.jupiter.api.Assertions.*;

import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.recipe.RecipeIndex;
import com.typeomega.planomega.recipe.RecipeIndex.MatchMode;
import com.typeomega.planomega.recipe.RecipeIndex.RecipeMeta;
import com.typeomega.planomega.recipe.RecipeIndex.ResourceEntry;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class RecipeBrowserAndIndexTest {

    private static RecipeIndex sampleIndex() {
        final List<ResourceEntry> resources = List.of(
                new ResourceEntry("fluid:gtceu:ethylene", "Ethylene", "gtceu", true),
                new ResourceEntry("fluid:gtceu:oxygen", "Oxygen", "gtceu", true),
                new ResourceEntry("fluid:gtceu:polyethylene", "Molten Polyethylene (PE)", "gtceu", true),
                new ResourceEntry("item:gtceu:cell", "Empty Cell", "gtceu", false),
                new ResourceEntry("item:minecraft:iron_ingot", "Iron Ingot", "minecraft", false)
        );
        final RecipeRef r1 = new RecipeRef("gtceu:lcr_pe", "gtceu:large_chemical_reactor", "Large Chemical Reactor");
        final RecipeRef r2 = new RecipeRef("gtceu:can_pe", "gtceu:canner", "Canner");
        final RecipeRef r3 = new RecipeRef("minecraft:smelt_iron", "minecraft:smelting", "Furnace");
        final List<RecipeMeta> metas = List.of(
                new RecipeMeta(r1, List.of("fluid:gtceu:ethylene", "fluid:gtceu:oxygen"), List.of("fluid:gtceu:polyethylene"), 160, 30L, "LV"),
                new RecipeMeta(r2, List.of("fluid:gtceu:polyethylene", "item:gtceu:cell"), List.of("item:gtceu:cell"), 2, 1L, "ULV"),
                new RecipeMeta(r3, List.of("item:minecraft:iron_ingot"), List.of("item:minecraft:iron_ingot"), 200, 0L, "ULV")
        );
        return RecipeIndex.withMeta(metas, resources);
    }

    @Test
    void searchResourcesMatchesNameKeyAndModId() {
        final RecipeIndex idx = sampleIndex();
        assertEquals(1, idx.searchResources("Polyethylene").size());
        assertEquals(1, idx.searchResources("iron_ingot").size());
        assertEquals(4, idx.searchResources("@gtceu").size());
        assertEquals(1, idx.searchResources("@minecraft iron").size());
    }

    @Test
    void producersConsumersAndMatchModesWork() {
        final RecipeIndex idx = sampleIndex();
        assertEquals(1, idx.findProducers("fluid:gtceu:polyethylene").size());
        assertEquals(1, idx.findConsumers("fluid:gtceu:polyethylene").size());

        // ANY vs ALL vs ONLY on Takes
        assertEquals(1, idx.filterRecipes(List.of("fluid:gtceu:ethylene", "item:gtceu:cell"), MatchMode.ANY, List.of(), MatchMode.ANY, null, null).size() - 1); // r1 + r2 = 2
        assertEquals(2, idx.filterRecipes(List.of("fluid:gtceu:ethylene", "item:gtceu:cell"), MatchMode.ANY, List.of(), MatchMode.ANY, null, null).size());
        assertEquals(0, idx.filterRecipes(List.of("fluid:gtceu:ethylene", "item:gtceu:cell"), MatchMode.ALL, List.of(), MatchMode.ANY, null, null).size());
        assertEquals(1, idx.filterRecipes(List.of("fluid:gtceu:ethylene", "fluid:gtceu:oxygen"), MatchMode.ONLY, List.of(), MatchMode.ANY, null, null).size());
        assertEquals(0, idx.filterRecipes(List.of("fluid:gtceu:ethylene"), MatchMode.ONLY, List.of(), MatchMode.ANY, null, null).size());
    }

    @Test
    void tierFilterAndIoNameQueryWork() {
        final RecipeIndex idx = sampleIndex();
        assertEquals(1, idx.filterRecipes(List.of(), MatchMode.ANY, List.of(), MatchMode.ANY, "LV", null).size());
        assertEquals(2, idx.filterRecipes(List.of(), MatchMode.ANY, List.of(), MatchMode.ANY, "ULV", null).size());
        assertEquals(2, idx.filterRecipes(List.of(), MatchMode.ANY, List.of(), MatchMode.ANY, null, "Polyethylene").size());
    }

    @Test
    void groupByMachineAndPaginationWork() {
        final RecipeIndex idx = sampleIndex();
        final Map<String, List<RecipeMeta>> grouped = RecipeIndex.groupByMachine(idx.metas());
        assertEquals(3, grouped.size());
        assertEquals(1, RecipeIndex.pageCount(0, 4));
        assertEquals(2, RecipeIndex.pageCount(5, 4));
        assertEquals(4, RecipeIndex.pageSlice(List.of(1, 2, 3, 4, 5), 0, 4).size());
        assertEquals(1, RecipeIndex.pageSlice(List.of(1, 2, 3, 4, 5), 1, 4).size());
    }

    @Test
    void makesModeAndResourceNameFallbackWork() {
        final RecipeIndex idx = sampleIndex();
        assertEquals("Molten Polyethylene (PE)", idx.resourceName("fluid:gtceu:polyethylene"));
        assertEquals("item:unknown:foo", idx.resourceName("item:unknown:foo"));
        assertEquals(1, idx.filterRecipes(List.of(), MatchMode.ANY, List.of("fluid:gtceu:polyethylene"), MatchMode.ONLY, null, null).size());
        assertEquals(0, idx.filterRecipes(List.of(), MatchMode.ANY, List.of("fluid:gtceu:polyethylene", "item:gtceu:cell"), MatchMode.ALL, null, null).size());
    }

    @Test
    void equivalentKeysAndPreferredModRankMatchAcrossMods() {
        assertEquals(0, RecipeIndex.preferredModRank("gtceu"));
        assertEquals(1, RecipeIndex.preferredModRank("minecraft"));
        assertEquals(2, RecipeIndex.preferredModRank("gtna"));
        assertEquals(3, RecipeIndex.preferredModRank("ad_astra"));

        final RecipeRef rGt = new RecipeRef("gtceu:centrifuge_air", "gtceu:centrifuge", "Centrifuge");
        final RecipeIndex idx = RecipeIndex.withMeta(
                List.of(new RecipeMeta(rGt, List.of("fluid:gtceu:air"), List.of("fluid:gtceu:oxygen"), 80, 30L, "LV")),
                List.of(new ResourceEntry("fluid:gtceu:oxygen", "Oxygen", "gtceu", true)),
                Map.of("fluid:ad_astra:oxygen", Set.of("fluid:gtceu:oxygen"),
                        "fluid:gtceu:oxygen", Set.of("fluid:ad_astra:oxygen")));

        assertEquals(1, idx.findProducers("fluid:ad_astra:oxygen").size());
        assertEquals(1, idx.findProducers("fluid:gtceu:oxygen").size());
    }
}
