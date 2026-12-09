package com.typeomega.planomega.integration.emi;

import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.integration.IntegrationBridge.XeiLookup;
import com.typeomega.planomega.recipe.RecipeCatalog;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.EmiStackInteraction;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Isolated EMI hovered recipe/stack lookup helper.
 */
public final class EmiLookupHelper {

    private EmiLookupHelper() {}

    public static Optional<XeiLookup> getHovered(final double mouseX, final double mouseY) {
        final EmiStackInteraction hovered = EmiApi.getHoveredStack((int) Math.round(mouseX), (int) Math.round(mouseY), true);
        if (hovered == null || hovered.isEmpty()) return Optional.empty();

        final EmiRecipe recipeContext = hovered.getRecipeContext();
        final String recipeId = recipeContext != null && recipeContext.getId() != null
                ? recipeContext.getId().toString()
                : null;
        final RecipeRef fallbackRecipe = recipeContext != null
                ? RecipeCatalog.fromRecipe(recipeContext.getBackingRecipe())
                : null;

        String resourceKey = null;
        final EmiIngredient ing = hovered.getStack();
        if (ing != null && !ing.getEmiStacks().isEmpty()) {
            final EmiStack stack = ing.getEmiStacks().get(0);
            final Object key = stack.getKey();
            if (key instanceof final Fluid fluid) {
                final ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fluid);
                if (id != null) resourceKey = "fluid:" + id;
            } else {
                final ItemStack is = stack.getItemStack();
                if (!is.isEmpty()) {
                    final ResourceLocation id = ForgeRegistries.ITEMS.getKey(is.getItem());
                    if (id != null) resourceKey = "item:" + id;
                }
            }
        }
        if (recipeId == null && resourceKey == null && fallbackRecipe == null) return Optional.empty();
        return Optional.of(new XeiLookup(recipeId, resourceKey, fallbackRecipe));
    }
}
