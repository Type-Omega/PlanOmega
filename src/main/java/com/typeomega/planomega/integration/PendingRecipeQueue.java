package com.typeomega.planomega.integration;

import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.recipe.RecipeCatalog;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.jetbrains.annotations.Nullable;

/**
 * Thread-safe queue for recipes sent from EMI/JEI to the active {@code BoardScreen}.
 */
public final class PendingRecipeQueue {

    private static final Deque<RecipeRef> PENDING_RECIPES = new ConcurrentLinkedDeque<>();

    private PendingRecipeQueue() {}

    public static void enqueue(@Nullable final RecipeRef recipe) {
        if (recipe != null) {
            PENDING_RECIPES.addLast(recipe);
        }
    }

    public static boolean enqueueById(@Nullable final String recipeId) {
        if (recipeId == null || recipeId.isBlank()) return false;
        RecipeCatalog.ensureBuilt();
        final RecipeRef found = RecipeCatalog.get().findById(recipeId);
        if (found != null) {
            PENDING_RECIPES.addLast(found);
            return true;
        }
        return false;
    }

    public static boolean enqueueRecipe(@Nullable final net.minecraft.world.item.crafting.Recipe<?> recipe) {
        if (recipe == null) return false;
        if (recipe.getId() != null && enqueueById(recipe.getId().toString())) {
            return true;
        }
        final RecipeRef built = RecipeCatalog.fromRecipe(recipe);
        if (built != null) {
            PENDING_RECIPES.addLast(built);
            return true;
        }
        return false;
    }

    public static boolean enqueueLookup(@Nullable final IntegrationBridge.XeiLookup lookup) {
        if (lookup == null) return false;
        if (lookup.recipeId() != null && enqueueById(lookup.recipeId())) return true;
        if (lookup.fallbackRecipe() != null) {
            PENDING_RECIPES.addLast(lookup.fallbackRecipe());
            return true;
        }
        if (lookup.resourceKey() != null) {
            RecipeCatalog.ensureBuilt();
            final RecipeRef producer = RecipeCatalog.get().findFirstProducer(lookup.resourceKey());
            if (producer != null) {
                PENDING_RECIPES.addLast(producer);
                return true;
            }
        }
        return false;
    }

    public static Optional<RecipeRef> poll() {
        return Optional.ofNullable(PENDING_RECIPES.pollFirst());
    }

    public static List<RecipeRef> drainAll() {
        final List<RecipeRef> drained = new ArrayList<>();
        RecipeRef next;
        while ((next = PENDING_RECIPES.pollFirst()) != null) {
            drained.add(next);
        }
        return drained;
    }

    public static boolean hasPending() {
        return !PENDING_RECIPES.isEmpty();
    }

    public static void clear() {
        PENDING_RECIPES.clear();
    }
}
