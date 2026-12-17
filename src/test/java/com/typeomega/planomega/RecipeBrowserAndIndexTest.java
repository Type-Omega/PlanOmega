package com.typeomega.planomega;

import static org.junit.jupiter.api.Assertions.*;

import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.recipe.RecipeIndex;
import com.typeomega.planomega.recipe.RecipeIndex.MatchMode;
import com.typeomega.planomega.recipe.RecipeIndex.RecipeMeta;
import com.typeomega.planomega.recipe.RecipeIndex.ResourceEntry;
import java.util.ArrayList;
import java.util.LinkedHashSet;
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

    @Test
    void invertedIndexMatchesLinearReferenceAcrossModesAndEquivalences() {
        final List<ResourceEntry> resources = List.of(
                new ResourceEntry("item:gtceu:iron_dust", "Iron Dust", "gtceu", false),
                new ResourceEntry("item:minecraft:iron_ingot", "Iron Ingot", "minecraft", false),
                new ResourceEntry("fluid:gtceu:oxygen", "Oxygen", "gtceu", true),
                new ResourceEntry("fluid:ad_astra:oxygen", "Ad Astra Oxygen", "ad_astra", true),
                new ResourceEntry("item:gtceu:steel_ingot", "Steel Ingot", "gtceu", false),
                new ResourceEntry("item:gtceu:ash", "Ash", "gtceu", false));

        final List<RecipeMeta> metas = List.of(
                new RecipeMeta(
                        new RecipeRef("gtceu:steel_a", "gtceu:electric_blast_furnace", "EBF"),
                        List.of("item:minecraft:iron_ingot", "fluid:gtceu:oxygen", "item:minecraft:iron_ingot"),
                        List.of("item:gtceu:steel_ingot", "item:gtceu:ash"),
                        100,
                        120L,
                        "MV"),
                new RecipeMeta(
                        new RecipeRef("gtceu:steel_b", "gtceu:electric_blast_furnace", "EBF"),
                        List.of("item:gtceu:iron_dust", "fluid:ad_astra:oxygen"),
                        List.of("item:gtceu:steel_ingot"),
                        80,
                        120L,
                        "MV"),
                new RecipeMeta(
                        new RecipeRef("minecraft:iron_smelt", "minecraft:smelting", "Furnace"),
                        List.of("item:gtceu:iron_dust"),
                        List.of("item:minecraft:iron_ingot"),
                        200,
                        0L,
                        "ULV"));

        // Asymmetric equivalence: querying ad_astra:oxygen matches gtceu:oxygen, but not vice versa.
        final Map<String, Set<String>> eq = Map.of(
                "fluid:ad_astra:oxygen", Set.of("fluid:gtceu:oxygen"));
        final RecipeIndex idx = RecipeIndex.withMeta(metas, resources, eq);

        final List<List<String>> keySets = List.of(
                List.of(),
                List.of("item:minecraft:iron_ingot"),
                List.of("fluid:ad_astra:oxygen"),
                List.of("fluid:gtceu:oxygen"),
                List.of("item:minecraft:iron_ingot", "fluid:ad_astra:oxygen"),
                List.of("item:gtceu:steel_ingot"),
                List.of("item:missing:none"));

        for (final List<String> takes : keySets) {
            for (final List<String> makes : keySets) {
                for (final MatchMode tMode : MatchMode.values()) {
                    for (final MatchMode mMode : MatchMode.values()) {
                        for (final String tier : new String[] {null, "MV", "ULV"}) {
                            final List<RecipeMeta> actual = idx.filterRecipes(takes, tMode, makes, mMode, tier, null);
                            final List<RecipeMeta> expected =
                                    linearReferenceFilter(metas, eq, takes, tMode, makes, mMode, tier);
                            assertEquals(
                                    expected,
                                    actual,
                                    () -> "Mismatch for takes=" + takes + " " + tMode + ", makes=" + makes + " "
                                            + mMode + ", tier=" + tier);
                        }
                    }
                }
            }
        }
    }

    @Test
    void largeCatalogProducersAndFilterStayFast() {
        final int n = 60_000;
        final List<RecipeMeta> metas = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            final String in = "item:mod:in_" + (i % 500);
            final String out = "item:mod:out_" + (i % 200);
            metas.add(new RecipeMeta(
                    new RecipeRef("mod:rec_" + i, "gtceu:assembler", "Assembler"),
                    List.of(in, "fluid:gtceu:water"),
                    List.of(out),
                    20,
                    30L,
                    "LV"));
        }
        final RecipeIndex idx = RecipeIndex.withMeta(metas, List.of());

        final List<RecipeMeta> producers = idx.findProducers("item:mod:out_42");
        assertEquals(n / 200, producers.size());
        assertEquals("mod:rec_42", producers.get(0).ref().recipeId());

        final List<RecipeMeta> onlyOut =
                idx.filterRecipes(List.of(), MatchMode.ANY, List.of("item:mod:out_42"), MatchMode.ONLY, "LV", null);
        assertEquals(n / 200, onlyOut.size());
    }

    private static List<RecipeMeta> linearReferenceFilter(
            final List<RecipeMeta> metas,
            final Map<String, Set<String>> eq,
            final List<String> takes,
            final MatchMode tMode,
            final List<String> makes,
            final MatchMode mMode,
            final String tier) {
        final List<RecipeMeta> out = new ArrayList<>();
        for (final RecipeMeta m : metas) {
            if (tier != null && !tier.equalsIgnoreCase(m.tier())) continue;
            if (!linearMatches(m.inputKeys(), takes, tMode, eq)) continue;
            if (!linearMatches(m.outputKeys(), makes, mMode, eq)) continue;
            out.add(m);
        }
        return out;
    }

    private static boolean linearMatches(
            final List<String> actual,
            final List<String> required,
            final MatchMode mode,
            final Map<String, Set<String>> eq) {
        if (required.isEmpty()) return true;
        if (actual.isEmpty()) return false;
        final Set<String> actualSet = new LinkedHashSet<>(actual);
        return switch (mode) {
            case ANY -> required.stream().anyMatch(k -> containsOrEq(actualSet, k, eq));
            case ALL -> required.stream().allMatch(k -> containsOrEq(actualSet, k, eq));
            case ONLY -> {
                if (!required.stream().allMatch(k -> containsOrEq(actualSet, k, eq))) yield false;
                final Set<String> reqSet = new LinkedHashSet<>(required);
                yield actualSet.stream().allMatch(a -> containsOrEq(reqSet, a, eq));
            }
        };
    }

    private static boolean containsOrEq(
            final Set<String> set, final String key, final Map<String, Set<String>> eq) {
        if (set.contains(key)) return true;
        final Set<String> eqs = eq.get(key);
        return eqs != null && eqs.stream().anyMatch(set::contains);
    }
}
