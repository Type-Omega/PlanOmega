package com.typeomega.planomega.recipe;

import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.EnergyStack;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.typeomega.planomega.api.RecipePropertyAPI;
import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.data.provider.DefaultProvider;
import com.typeomega.planomega.data.provider.GTProvider;
import com.typeomega.planomega.machines.web.Tiers;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Client-side index of live {@link RecipeRef}s extracted from Minecraft's {@link RecipeManager},
 * covering GTCEu Modern, GTNA, KubeJS, and Vanilla recipes.
 */
public final class RecipeCatalog {

    private static volatile RecipeCatalog instance = new RecipeCatalog(new RecipeIndex(List.of()));

    private final RecipeIndex index;

    private RecipeCatalog(final RecipeIndex index) {
        this.index = index;
    }

    public static RecipeCatalog of(final List<RecipeRef> refs) {
        return new RecipeCatalog(new RecipeIndex(refs));
    }

    public static void setForTest(final RecipeCatalog catalog) {
        instance = catalog != null ? catalog : new RecipeCatalog(new RecipeIndex(List.of()));
    }

    public static RecipeCatalog get() {
        return instance;
    }

    public static void rebuild(@Nullable final RecipeManager manager) {
        DefaultProvider.INSTANCE.register();
        GTProvider.INSTANCE.register();
        if (manager == null) {
            instance = new RecipeCatalog(new RecipeIndex(List.of()));
            return;
        }
        final List<RecipeIndex.RecipeMeta> metas = new ArrayList<>();
        final Map<String, RecipeIndex.ResourceEntry> resourceMap = new LinkedHashMap<>();
        final Map<String, Set<String>> equivalentKeys = new LinkedHashMap<>();
        for (final Recipe<?> recipe : manager.getRecipes()) {
            final RecipeRef ref = fromRecipe(recipe);
            if (ref == null) continue;
            metas.add(extractMeta(ref, recipe, resourceMap, equivalentKeys));
        }
        final List<RecipeIndex.ResourceEntry> resList = new ArrayList<>(resourceMap.values());
        resList.sort((a, b) -> a.displayName().compareToIgnoreCase(b.displayName()));
        instance = new RecipeCatalog(RecipeIndex.withMeta(metas, resList, equivalentKeys));
        com.typeomega.planomega.power.PowerData.rebuildFromCatalog();
        com.typeomega.planomega.power.PowerRegistry.rebuild();
    }

    private static RecipeIndex.RecipeMeta extractMeta(
            final RecipeRef ref,
            final Recipe<?> recipe,
            final Map<String, RecipeIndex.ResourceEntry> resourceMap,
            final Map<String, Set<String>> equivalentKeys) {
        final List<String> inKeys = new ArrayList<>();
        final List<String> outKeys = new ArrayList<>();
        int duration = 20;
        long eut = 0L;
        if (recipe instanceof final GTRecipe gt) {
            duration = Math.max(1, gt.duration);
            eut = extractEut(gt);
            collectGtItems(gt.getInputContents(ItemRecipeCapability.CAP), inKeys, resourceMap, equivalentKeys);
            collectGtFluids(gt.getInputContents(FluidRecipeCapability.CAP), inKeys, resourceMap, equivalentKeys);
            collectGtItems(gt.getOutputContents(ItemRecipeCapability.CAP), outKeys, resourceMap, equivalentKeys);
            collectGtFluids(gt.getOutputContents(FluidRecipeCapability.CAP), outKeys, resourceMap, equivalentKeys);
        } else {
            for (final Ingredient ing : recipe.getIngredients()) {
                recordIngredient(ing.getItems(), inKeys, resourceMap, equivalentKeys);
            }
            try {
                final var mc = Minecraft.getInstance();
                if (mc.level != null) {
                    final ItemStack out = recipe.getResultItem(mc.level.registryAccess());
                    if (!out.isEmpty()) recordItem(out, outKeys, resourceMap);
                }
            } catch (final Throwable ignored) {}
        }
        return new RecipeIndex.RecipeMeta(ref, inKeys, outKeys, duration, eut, Tiers.forEuT(eut));
    }

    private static long extractEut(final GTRecipe gt) {
        long total = 0L;
        for (final Content c : gt.getTickInputContents(EURecipeCapability.CAP)) {
            if (c.content instanceof final EnergyStack es) total += Math.abs(es.voltage() * es.amperage());
            else if (c.content instanceof final Number n) total += Math.abs(n.longValue());
        }
        if (total > 0) return total;
        for (final Content c : gt.getTickOutputContents(EURecipeCapability.CAP)) {
            if (c.content instanceof final EnergyStack es) total += Math.abs(es.voltage() * es.amperage());
            else if (c.content instanceof final Number n) total += Math.abs(n.longValue());
        }
        return total;
    }

    private static void collectGtItems(
            final List<Content> contents,
            final List<String> keys,
            final Map<String, RecipeIndex.ResourceEntry> resourceMap,
            final Map<String, Set<String>> equivalentKeys) {
        for (final Content c : contents) {
            if (c.content instanceof final Ingredient ing) {
                recordIngredient(ing.getItems(), keys, resourceMap, equivalentKeys);
            }
        }
    }

    private static void recordIngredient(
            final ItemStack[] stacks,
            final List<String> keys,
            final Map<String, RecipeIndex.ResourceEntry> resourceMap,
            final Map<String, Set<String>> equivalentKeys) {
        if (stacks.length == 0) return;
        String bestKey = null;
        int bestRank = Integer.MAX_VALUE;
        final List<String> group = new ArrayList<>(stacks.length);
        for (final ItemStack st : stacks) {
            if (st.isEmpty()) continue;
            final ResourceLocation id = ForgeRegistries.ITEMS.getKey(st.getItem());
            if (id == null) continue;
            final String key = "item:" + id;
            group.add(key);
            resourceMap.putIfAbsent(key, new RecipeIndex.ResourceEntry(
                    key, st.getHoverName().getString(), id.getNamespace(), false));
            final int rank = RecipeIndex.preferredModRank(id.getNamespace());
            if (bestKey == null || rank < bestRank) {
                bestKey = key;
                bestRank = rank;
            }
        }
        if (bestKey != null) keys.add(bestKey);
        linkEquivalents(group, equivalentKeys);
    }

    private static void collectGtFluids(
            final List<Content> contents,
            final List<String> keys,
            final Map<String, RecipeIndex.ResourceEntry> resourceMap,
            final Map<String, Set<String>> equivalentKeys) {
        for (final Content c : contents) {
            if (c.content instanceof final FluidIngredient fi) {
                final var stacks = fi.getStacks();
                String bestKey = null;
                int bestRank = Integer.MAX_VALUE;
                final List<String> group = new ArrayList<>(stacks.length);
                for (final var fs : stacks) {
                    if (fs.isEmpty()) continue;
                    final ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fs.getFluid());
                    if (id == null) continue;
                    final String key = "fluid:" + id;
                    group.add(key);
                    resourceMap.putIfAbsent(key, new RecipeIndex.ResourceEntry(
                            key, fs.getDisplayName().getString(), id.getNamespace(), true));
                    final int rank = RecipeIndex.preferredModRank(id.getNamespace());
                    if (bestKey == null || rank < bestRank) {
                        bestKey = key;
                        bestRank = rank;
                    }
                }
                if (bestKey != null) keys.add(bestKey);
                linkEquivalents(group, equivalentKeys);
            }
        }
    }

    private static void linkEquivalents(final List<String> group, final Map<String, Set<String>> eqMap) {
        if (group.size() <= 1) return;
        for (final String a : group) {
            final Set<String> set = eqMap.computeIfAbsent(a, k -> new LinkedHashSet<>());
            for (final String b : group) {
                if (!a.equals(b)) set.add(b);
            }
        }
    }

    private static void recordItem(
            final ItemStack stack,
            final List<String> keys,
            final Map<String, RecipeIndex.ResourceEntry> resourceMap) {
        final ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) return;
        final String key = "item:" + id;
        keys.add(key);
        resourceMap.putIfAbsent(key, new RecipeIndex.ResourceEntry(
                key, stack.getHoverName().getString(), id.getNamespace(), false));
    }

    @Nullable
    public static RecipeRef fromRecipe(@Nullable final Recipe<?> recipe) {
        if (recipe == null) return null;
        final ResourceLocation id = recipe.getId();
        if (id == null) return null;
        final ResourceLocation typeKey = ForgeRegistries.RECIPE_TYPES.getKey(recipe.getType());
        final String typeId = typeKey != null ? typeKey.toString() : "minecraft:crafting";
        final String machineName = resolveMachineName(recipe, typeId);
        if (recipe instanceof GTRecipe) {
            RecipePropertyAPI.registerExtractor(typeId, GTProvider.INSTANCE);
        }
        final List<List<ItemStack>> alts = new ArrayList<>();
        for (final Ingredient ing : recipe.getIngredients()) {
            final ItemStack[] items = ing.getItems();
            if (items.length > 1) {
                alts.add(List.of(items));
            }
        }
        return new RecipeRef(id.toString(), typeId, machineName, recipe, alts);
    }

    private static String resolveMachineName(final Recipe<?> recipe, final String typeId) {
        if (recipe instanceof final GTRecipe gt && gt.recipeType != null && gt.recipeType.registryName != null) {
            final String path = gt.recipeType.registryName.getPath();
            return titleCase(path.replace('_', ' '));
        }
        final int colon = typeId.indexOf(':');
        final String path = colon >= 0 ? typeId.substring(colon + 1) : typeId;
        return titleCase(path.replace('_', ' '));
    }

    private static String titleCase(final String s) {
        final String[] parts = s.split("\\s+");
        final StringBuilder sb = new StringBuilder();
        for (final String p : parts) {
            if (p.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0)));
            if (p.length() > 1) sb.append(p.substring(1));
        }
        return sb.toString();
    }

    public static String normalizeRecipeId(@Nullable final String raw) {
        return RecipeIndex.normalizeRecipeId(raw);
    }

    @Nullable
    public RecipeRef findById(@Nullable final String recipeId) {
        return index.findById(recipeId);
    }

    public RecipeIndex index() {
        return index;
    }

    public List<RecipeRef> search(@Nullable final String query, final int limit) {
        return index.search(query, limit, RecipeCatalog::collectIoNames);
    }

    private static String collectIoNames(final RecipeRef ref) {
        final Recipe<?> r = ref.recipe();
        if (r == null) return "";
        final StringBuilder sb = new StringBuilder();
        try {
            if (r instanceof final GTRecipe gt) {
                for (final var c : gt.getOutputContents(com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability.CAP)) {
                    if (c.content instanceof final Ingredient ing) {
                        for (final ItemStack st : ing.getItems()) {
                            sb.append(st.getHoverName().getString()).append(' ');
                            break;
                        }
                    }
                }
                for (final var c : gt.getOutputContents(com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability.CAP)) {
                    if (c.content instanceof final com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient fi) {
                        for (final var fs : fi.getStacks()) {
                            sb.append(fs.getDisplayName().getString()).append(' ');
                            break;
                        }
                    }
                }
            } else {
                final var mc = Minecraft.getInstance();
                if (mc.level != null) {
                    final ItemStack out = r.getResultItem(mc.level.registryAccess());
                    if (!out.isEmpty()) sb.append(out.getHoverName().getString()).append(' ');
                }
            }
        } catch (final Throwable ignored) {
            // Headless unit tests or missing registry access
        }
        return sb.toString();
    }

    public List<RecipeRef> byType(final String recipeTypeId) {
        return index.byType(recipeTypeId);
    }

    public List<RecipeRef> all() {
        return index.all();
    }

    @Nullable
    public RecipeRef findFirstProducer(@Nullable final String resourceKey) {
        if (resourceKey == null || resourceKey.isBlank()) return null;
        final boolean isFluid = resourceKey.startsWith("fluid:");
        final boolean isItem = resourceKey.startsWith("item:");
        final String targetId = isFluid ? resourceKey.substring(6) : isItem ? resourceKey.substring(5) : resourceKey;
        final ResourceLocation targetRl = ResourceLocation.tryParse(targetId);
        if (targetRl == null) return null;

        for (final RecipeRef ref : index.all()) {
            if (ref.recipe() instanceof final GTRecipe gt) {
                if (isFluid) {
                    for (final var c : gt.getOutputContents(com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability.CAP)) {
                        if (c.content instanceof final com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient fi) {
                            for (final var fs : fi.getStacks()) {
                                final ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fs.getFluid());
                                if (targetRl.equals(id)) return ref;
                            }
                        }
                    }
                } else {
                    for (final var c : gt.getOutputContents(com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability.CAP)) {
                        if (c.content instanceof final Ingredient ing) {
                            for (final ItemStack st : ing.getItems()) {
                                final ResourceLocation id = ForgeRegistries.ITEMS.getKey(st.getItem());
                                if (targetRl.equals(id)) return ref;
                            }
                        }
                    }
                }
            } else if (!isFluid) {
                try {
                    final var mc = Minecraft.getInstance();
                    final var out = mc.level != null ? ref.recipe().getResultItem(mc.level.registryAccess()) : ItemStack.EMPTY;
                    if (!out.isEmpty() && targetRl.equals(ForgeRegistries.ITEMS.getKey(out.getItem()))) {
                        return ref;
                    }
                } catch (final Throwable ignored) {}
            }
        }
        return null;
    }

    public static void ensureBuilt() {
        if (!instance.all().isEmpty()) return;
        try {
            final var mc = Minecraft.getInstance();
            if (mc.level != null) {
                rebuild(mc.level.getRecipeManager());
            }
        } catch (Throwable ignored) {}
    }
}
