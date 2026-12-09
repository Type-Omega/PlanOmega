/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/provider/GTProvider.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.provider;

import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.EnergyStack;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.IntCircuitIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredient;
import com.gregtechceu.gtceu.common.item.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.recipe.condition.CleanroomCondition;
import com.gregtechceu.gtceu.common.recipe.condition.ResearchCondition;
import com.typeomega.planomega.api.RecipePropertyAPI;
import com.typeomega.planomega.data.MachineProfile;
import com.typeomega.planomega.data.MachineProfileRegistry;
import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.effect.Effects;
import com.typeomega.planomega.data.effect.steps.GTOverclockStep;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.Port;
import com.typeomega.planomega.data.properties.PropertyProvider;
import com.typeomega.planomega.data.properties.RecipeProperty;
import com.typeomega.planomega.recipe.RecipeIndex;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * GTCEu Modern 7.5.3 + GTNA unified {@link PropertyProvider}.
 */
public final class GTProvider implements PropertyProvider {

    public static final GTProvider INSTANCE = new GTProvider();
    public static final String PROFILE_ID = "gregtech:unified";

    private static final MachineProfile PROFILE = MachineProfile.builder(PROFILE_ID, "GT Unified")
            .setting(Settings.VOLTAGE.def())
            .setting(Settings.AMP.def())
            .setting(Settings.MACHINES.def())
            .setting(Settings.PARALLELS.def())
            .setting(Settings.GT_MULTIBLOCK.def())
            .setting(Settings.PERFECT_OC.def())
            .setting(Settings.NO_OVERCLOCK.def())
            .setting(Settings.MACHINE_HEAT.def())
            .setting(Settings.EUT_DISCOUNT.def())
            .setting(Settings.SPEED.def())
            .effect(Effects.durationFromHandler().andThen(GTOverclockStep.create()))
            .build();

    private GTProvider() {}

    @Override
    public void register() {
        MachineProfileRegistry.register(PROFILE);
    }

    @Override
    public @Nullable String getProfileId(final RecipeRef ref) {
        return ref.recipe() instanceof GTRecipe ? PROFILE_ID : null;
    }

    @Override
    public Map<RecipeProperty<?>, Object> extract(final Node node, final RecipeRef ref) {
        if (!(ref.recipe() instanceof final GTRecipe recipe)) {
            return DefaultProvider.INSTANCE.extract(node, ref);
        }
        final Map<RecipeProperty<?>, Object> props = new HashMap<>();
        props.put(RecipePropertyAPI.DURATION_TICKS, Math.max(1, recipe.duration));
        props.put(GTKeys.RECIPE_MAP, ref.recipeTypeId());

        final long eut = extractEUt(recipe.getTickInputContents(EURecipeCapability.CAP));
        final long genEut = extractEUt(recipe.getTickOutputContents(EURecipeCapability.CAP));
        final long fallbackIn = eut > 0 ? eut : extractEUt(recipe.getInputContents(EURecipeCapability.CAP));
        final long fallbackOut = genEut > 0 ? genEut : extractEUt(recipe.getOutputContents(EURecipeCapability.CAP));
        props.put(GTKeys.EU_PER_TICK, fallbackIn);
        if (fallbackOut > 0) {
            props.put(GTKeys.GEN_EU_PER_TICK, fallbackOut);
        }

        if (recipe.data != null && recipe.data.contains("ebf_temp")) {
            props.put(GTKeys.COIL_HEAT, recipe.data.getInt("ebf_temp"));
        }
        // Source: com.gregtechceu.gtceu.common.recipe.condition.CleanroomCondition, ResearchCondition
        if (recipe.conditions != null) {
            for (final var cond : recipe.conditions) {
                if (cond instanceof CleanroomCondition) {
                    props.put(GTKeys.CLEANROOM, true);
                } else if (cond instanceof ResearchCondition) {
                    props.put(GTKeys.RESEARCH, true);
                }
            }
        }

        extractItems(node, recipe.getInputContents(ItemRecipeCapability.CAP), true, props);
        extractFluids(node, recipe.getInputContents(FluidRecipeCapability.CAP), true);
        extractItems(node, recipe.getOutputContents(ItemRecipeCapability.CAP), false, props);
        extractFluids(node, recipe.getOutputContents(FluidRecipeCapability.CAP), false);

        return props;
    }

    private static void extractItems(
            final Node node,
            final List<Content> contents,
            final boolean input,
            final Map<RecipeProperty<?>, Object> props) {
        for (final Content content : contents) {
            if (!(content.content instanceof final Ingredient ing)) continue;
            if (input && ing instanceof final IntCircuitIngredient circuitIng) {
                final ItemStack[] stacks = circuitIng.getItems();
                if (stacks.length > 0) {
                    props.put(GTKeys.CIRCUIT, IntCircuitBehaviour.getCircuitConfiguration(stacks[0]));
                }
                continue;
            }
            final ItemStack[] stacks = ing.getItems();
            if (stacks.length == 0) continue;
            ItemStack best = ItemStack.EMPTY;
            int bestRank = Integer.MAX_VALUE;
            final List<ItemStack> alts = new ArrayList<>(stacks.length);
            for (final ItemStack st : stacks) {
                if (st.isEmpty()) continue;
                final ItemStack c = st.copy();
                if (ing instanceof final SizedIngredient sized) c.setCount(Math.max(1, sized.getAmount()));
                alts.add(c);
                final ResourceLocation id = ForgeRegistries.ITEMS.getKey(st.getItem());
                final int rank = RecipeIndex.preferredModRank(id != null ? id.getNamespace() : null);
                if (best.isEmpty() || rank < bestRank) {
                    best = c;
                    bestRank = rank;
                }
            }
            if (best.isEmpty()) continue;
            final float chance = content.maxChance > 0 ? (float) content.chance / content.maxChance : 1.0f;
            final Port<ItemStack> port = new Port<>(RecipePropertyAPI.ITEM, best, chance);
            if (alts.size() > 1) port.setAlternatives(alts);
            (input ? node.inputs : node.outputs).add(port);
        }
    }

    private static void extractFluids(final Node node, final List<Content> contents, final boolean input) {
        for (final Content content : contents) {
            if (!(content.content instanceof final FluidIngredient fluidIng)) continue;
            final FluidStack[] stacks = fluidIng.getStacks();
            if (stacks.length == 0) continue;
            FluidStack best = FluidStack.EMPTY;
            int bestRank = Integer.MAX_VALUE;
            final List<FluidStack> alts = new ArrayList<>(stacks.length);
            for (final FluidStack st : stacks) {
                if (st.isEmpty()) continue;
                final FluidStack c = st.copy();
                c.setAmount(Math.max(1, fluidIng.getAmount()));
                alts.add(c);
                final ResourceLocation id = ForgeRegistries.FLUIDS.getKey(st.getFluid());
                final int rank = RecipeIndex.preferredModRank(id != null ? id.getNamespace() : null);
                if (best.isEmpty() || rank < bestRank) {
                    best = c;
                    bestRank = rank;
                }
            }
            if (best.isEmpty()) continue;
            final float chance = content.maxChance > 0 ? (float) content.chance / content.maxChance : 1.0f;
            final Port<FluidStack> port = new Port<>(RecipePropertyAPI.FLUID, best, chance);
            if (alts.size() > 1) port.setAlternatives(alts);
            (input ? node.inputs : node.outputs).add(port);
        }
    }

    private static long extractEUt(final List<Content> contents) {
        long total = 0L;
        for (final Content c : contents) {
            if (c.content instanceof final EnergyStack es) {
                total += Math.abs(es.voltage() * es.amperage());
            } else if (c.content instanceof final Number n) {
                total += Math.abs(n.longValue());
            }
        }
        return total;
    }
}
