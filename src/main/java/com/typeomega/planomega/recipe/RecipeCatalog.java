package com.typeomega.planomega.recipe;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.typeomega.planomega.api.RecipePropertyAPI;
import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.data.provider.DefaultProvider;
import com.typeomega.planomega.data.provider.GTProvider;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

    private static volatile RecipeCatalog instance = new RecipeCatalog(List.of());

    private final List<RecipeRef> all;
    private final Map<String, RecipeRef> byId;
    private final Map<String, List<RecipeRef>> byType;

    private RecipeCatalog(final List<RecipeRef> refs) {
        this.all = List.copyOf(refs);
        final Map<String, RecipeRef> idMap = new LinkedHashMap<>();
        final Map<String, List<RecipeRef>> typeMap = new LinkedHashMap<>();
        for (final RecipeRef ref : this.all) {
            idMap.putIfAbsent(ref.recipeId(), ref);
            typeMap.computeIfAbsent(ref.recipeTypeId(), k -> new ArrayList<>()).add(ref);
        }
        this.byId = Collections.unmodifiableMap(idMap);
        this.byType = Collections.unmodifiableMap(typeMap);
    }

    public static RecipeCatalog get() {
        return instance;
    }

    public static void rebuild(@Nullable final RecipeManager manager) {
        DefaultProvider.INSTANCE.register();
        GTProvider.INSTANCE.register();
        if (manager == null) {
            instance = new RecipeCatalog(List.of());
            return;
        }
        final List<RecipeRef> refs = new ArrayList<>();
        for (final Recipe<?> recipe : manager.getRecipes()) {
            final ResourceLocation id = recipe.getId();
            if (id == null) continue;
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
            refs.add(new RecipeRef(id.toString(), typeId, machineName, recipe, alts));
        }
        instance = new RecipeCatalog(refs);
        com.typeomega.planomega.power.PowerData.rebuildFromCatalog();
        com.typeomega.planomega.power.PowerRegistry.rebuild();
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

    @Nullable
    public RecipeRef findById(final String recipeId) {
        return byId.get(recipeId);
    }

    public List<RecipeRef> byType(final String recipeTypeId) {
        return byType.getOrDefault(recipeTypeId, List.of());
    }

    public List<RecipeRef> all() {
        return all;
    }

    @Nullable
    public RecipeRef findFirstProducer(@Nullable final String resourceKey) {
        if (resourceKey == null || resourceKey.isBlank()) return null;
        final boolean isFluid = resourceKey.startsWith("fluid:");
        final boolean isItem = resourceKey.startsWith("item:");
        final String targetId = isFluid ? resourceKey.substring(6) : isItem ? resourceKey.substring(5) : resourceKey;
        final ResourceLocation targetRl = ResourceLocation.tryParse(targetId);
        if (targetRl == null) return null;

        for (final RecipeRef ref : all) {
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
        if (!instance.all.isEmpty()) return;
        try {
            final var mc = Minecraft.getInstance();
            if (mc.level != null) {
                rebuild(mc.level.getRecipeManager());
            }
        } catch (Throwable ignored) {}
    }
}
