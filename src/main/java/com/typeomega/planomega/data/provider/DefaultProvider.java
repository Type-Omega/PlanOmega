/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/provider/DefaultProvider.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.provider;

import com.typeomega.planomega.api.RecipePropertyAPI;
import com.typeomega.planomega.data.MachineProfile;
import com.typeomega.planomega.data.MachineProfileRegistry;
import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.effect.Effects;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.Port;
import com.typeomega.planomega.data.properties.PropertyProvider;
import com.typeomega.planomega.data.properties.RecipeProperty;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;

/**
 * Fallback {@link PropertyProvider} for generic Vanilla / modded recipes.
 */
public final class DefaultProvider implements PropertyProvider {

    public static final DefaultProvider INSTANCE = new DefaultProvider();

    private DefaultProvider() {}

    @Override
    public void register() {
        MachineProfileRegistry.register(
                MachineProfile.builder(MachineProfileRegistry.defaultId(), "Default")
                        .addSetting(Settings.DURATION_TICKS.def())
                        .addSetting(Settings.SPEED.def())
                        .addSetting(Settings.PARALLELS.def())
                        .effect(Effects.durationFromHandler().applyParallelism())
                        .build());
    }

    @Override
    public Map<RecipeProperty<?>, Object> extract(final Node node, final RecipeRef ref) {
        final Recipe<?> recipe = ref.recipe();
        if (recipe == null) {
            return Map.of();
        }
        for (final Ingredient ing : recipe.getIngredients()) {
            final ItemStack[] items = ing.getItems();
            if (items.length > 0 && !items[0].isEmpty()) {
                node.inputs.add(new Port<>(RecipePropertyAPI.ITEM, items[0].copy(), 1.0f));
            }
        }
        try {
            final var level = Minecraft.getInstance().level;
            if (level != null) {
                final ItemStack result = recipe.getResultItem(level.registryAccess());
                if (!result.isEmpty()) {
                    node.outputs.add(new Port<>(RecipePropertyAPI.ITEM, result.copy(), 1.0f));
                }
            }
        } catch (Throwable ignored) {
            // Headless or no level
        }
        return Map.of(RecipePropertyAPI.DURATION_TICKS, 20);
    }
}
