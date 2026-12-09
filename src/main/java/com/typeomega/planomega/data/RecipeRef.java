package com.typeomega.planomega.data;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.jetbrains.annotations.Nullable;

/**
 * 1.20.1 replacement for NEI's {@code RecipeHandlerRef}: identifies a recipe by its id, recipe type,
 * display machine name, and optional live {@link Recipe} instance.
 */
public record RecipeRef(
        String recipeId,
        String recipeTypeId,
        String machineName,
        @Nullable Recipe<?> recipe,
        List<List<ItemStack>> itemSlotAlternatives) {

    public RecipeRef(
            final String recipeId,
            final String recipeTypeId,
            final String machineName) {
        this(recipeId, recipeTypeId, machineName, null, List.of());
    }

    public RecipeRef(
            final String recipeId,
            final String recipeTypeId,
            final String machineName,
            @Nullable final Recipe<?> recipe) {
        this(recipeId, recipeTypeId, machineName, recipe, List.of());
    }
}
