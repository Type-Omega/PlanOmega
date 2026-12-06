/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/power/PowerData.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.power;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.EnergyStack;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredient;
import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.recipe.RecipeCatalog;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Runtime GTCEu Modern 7.5.3 fuel and power constants, read from the live {@link RecipeCatalog}
 * instead of static GTNH spreadsheets.
 */
public final class PowerData {

    /**
     * Steam to EU conversion rate in GTCEu Modern: 2 mB Steam = 1 EU.
     * Source: {@code com.gregtechceu.gtceu.common.machine.multiblock.steam.SteamParallelMultiblockMachine#CONVERSION_RATE}.
     */
    public static final double STEAM_CONVERSION_RATE = 2.0;

    /**
     * Large Boiler water-to-steam ratio: 1 mB Water = 160 mB Steam.
     * Source: {@code com.gregtechceu.gtceu.config.ConfigHolder.MachineConfigs.LargeBoilers#steamPerWater}.
     */
    public static final int LARGE_BOILER_STEAM_PER_WATER = 160;

    /**
     * Large Boiler max steam output (mB/t at 100% throttle and maxTemperature).
     * Source: {@code com.gregtechceu.gtceu.common.machine.multiblock.steam.LargeBoilerMachine} and
     * {@code com.gregtechceu.gtceu.config.ConfigHolder.MachineConfigs.LargeBoilers}.
     */
    public static final int LARGE_BOILER_BRONZE_STEAM_PT = 800;
    public static final int LARGE_BOILER_STEEL_STEAM_PT = 1800;
    public static final int LARGE_BOILER_TITANIUM_STEAM_PT = 3200;
    public static final int LARGE_BOILER_TUNGSTENSTEEL_STEAM_PT = 6400;

    /**
     * Large Turbine base EU/t (HV=512, EV=2048, IV=8192).
     * Source: {@code com.gregtechceu.gtceu.common.data.machines.GTMultiMachines#LARGE_STEAM_TURBINE},
     * {@code LARGE_GAS_TURBINE}, {@code LARGE_PLASMA_TURBINE}, and {@code LargeTurbineMachine#getOverclockVoltage()}.
     */
    public static final long LARGE_STEAM_TURBINE_BASE_EUT = GTValues.V[GTValues.HV];
    public static final long LARGE_GAS_TURBINE_BASE_EUT = GTValues.V[GTValues.EV];
    public static final long LARGE_PLASMA_TURBINE_BASE_EUT = GTValues.V[GTValues.IV];

    /**
     * Large & Extreme Combustion Engine base EU/t and Oxygen boost multipliers.
     * Source: {@code com.gregtechceu.gtceu.common.machine.multiblock.generator.LargeCombustionEngineMachine#getOverclockVoltage()},
     * {@code #getProductionBoost()}.
     */
    public static final long LARGE_COMBUSTION_ENGINE_BASE_EUT = GTValues.V[GTValues.EV];
    public static final double LARGE_COMBUSTION_ENGINE_OXYGEN_BOOST = 1.5;
    public static final long EXTREME_COMBUSTION_ENGINE_BASE_EUT = GTValues.V[GTValues.IV];
    public static final double EXTREME_COMBUSTION_ENGINE_LIQUID_OXYGEN_BOOST = 2.0;

    public record FuelEntry(
            String key,
            String name,
            boolean fluid,
            double euPerUnit,
            int durationTicks,
            long eut,
            int inputAmount,
            @Nullable String byproductKey,
            double byproductPerUnit) {}

    private static volatile PowerData instance = new PowerData(List.of(), List.of(), List.of(), List.of(), List.of());

    public final List<FuelEntry> combustionFuels;
    public final List<FuelEntry> gasFuels;
    public final List<FuelEntry> steamFuels;
    public final List<FuelEntry> plasmaFuels;
    public final List<FuelEntry> largeBoilerFuels;

    private PowerData(
            final List<FuelEntry> combustionFuels,
            final List<FuelEntry> gasFuels,
            final List<FuelEntry> steamFuels,
            final List<FuelEntry> plasmaFuels,
            final List<FuelEntry> largeBoilerFuels) {
        this.combustionFuels = List.copyOf(combustionFuels);
        this.gasFuels = List.copyOf(gasFuels);
        this.steamFuels = List.copyOf(steamFuels);
        this.plasmaFuels = List.copyOf(plasmaFuels);
        this.largeBoilerFuels = List.copyOf(largeBoilerFuels);
    }

    public static PowerData get() {
        return instance;
    }

    public static void rebuildFromCatalog() {
        final RecipeCatalog catalog = RecipeCatalog.get();
        if (catalog.all().isEmpty()) {
            instance = new PowerData(List.of(), List.of(), List.of(), List.of(), List.of());
            return;
        }
        instance = new PowerData(
                extractFuels(catalog.byType("gtceu:combustion_generator"), true),
                extractFuels(catalog.byType("gtceu:gas_turbine"), true),
                extractFuels(catalog.byType("gtceu:steam_turbine"), true),
                extractFuels(catalog.byType("gtceu:plasma_generator"), true),
                extractBoilerFuels(catalog.byType("gtceu:large_boiler")));
    }

    private static List<FuelEntry> extractFuels(final List<RecipeRef> refs, final boolean preferFluid) {
        final Map<String, FuelEntry> unique = new LinkedHashMap<>();
        for (final RecipeRef ref : refs) {
            if (!(ref.recipe() instanceof final GTRecipe gt)) continue;
            long eut = extractEUt(gt.getTickOutputContents(EURecipeCapability.CAP));
            if (eut <= 0) eut = extractEUt(gt.getOutputContents(EURecipeCapability.CAP));
            if (eut <= 0) continue;
            final int dur = Math.max(1, gt.duration);

            String inKey = null;
            String inName = null;
            boolean isFluid = false;
            int inAmt = 1;

            for (final Content c : gt.getInputContents(FluidRecipeCapability.CAP)) {
                if (c.content instanceof final FluidIngredient fi) {
                    final FluidStack[] stacks = fi.getStacks();
                    if (stacks.length > 0 && !stacks[0].isEmpty()) {
                        final ResourceLocation id = ForgeRegistries.FLUIDS.getKey(stacks[0].getFluid());
                        if (id != null) {
                            inKey = "fluid:" + id;
                            inName = stacks[0].getDisplayName().getString();
                            isFluid = true;
                            inAmt = Math.max(1, fi.getAmount());
                            break;
                        }
                    }
                }
            }

            if (inKey == null && !preferFluid) {
                for (final Content c : gt.getInputContents(ItemRecipeCapability.CAP)) {
                    if (c.content instanceof final Ingredient ing) {
                        final ItemStack[] stacks = ing.getItems();
                        if (stacks.length > 0 && !stacks[0].isEmpty()) {
                            final ResourceLocation id = ForgeRegistries.ITEMS.getKey(stacks[0].getItem());
                            if (id != null) {
                                inKey = "item:" + id;
                                inName = stacks[0].getHoverName().getString();
                                isFluid = false;
                                inAmt = c.content instanceof final SizedIngredient si ? Math.max(1, si.getAmount()) : 1;
                                break;
                            }
                        }
                    }
                }
            }

            if (inKey == null) continue;
            final double euPerUnit = (eut * (double) dur) / inAmt;

            String outKey = null;
            double outPerUnit = 0;
            for (final Content c : gt.getOutputContents(FluidRecipeCapability.CAP)) {
                if (c.content instanceof final FluidIngredient fi) {
                    final FluidStack[] stacks = fi.getStacks();
                    if (stacks.length > 0 && !stacks[0].isEmpty()) {
                        final ResourceLocation id = ForgeRegistries.FLUIDS.getKey(stacks[0].getFluid());
                        if (id != null) {
                            outKey = "fluid:" + id;
                            outPerUnit = Math.max(1, fi.getAmount()) / (double) inAmt;
                            break;
                        }
                    }
                }
            }

            unique.putIfAbsent(inName, new FuelEntry(inKey, inName, isFluid, euPerUnit, dur, eut, inAmt, outKey, outPerUnit));
        }
        return new ArrayList<>(unique.values());
    }

    private static List<FuelEntry> extractBoilerFuels(final List<RecipeRef> refs) {
        final Map<String, FuelEntry> unique = new LinkedHashMap<>();
        for (final RecipeRef ref : refs) {
            if (!(ref.recipe() instanceof final GTRecipe gt)) continue;
            final int dur = Math.max(1, gt.duration);

            for (final Content c : gt.getInputContents(FluidRecipeCapability.CAP)) {
                if (c.content instanceof final FluidIngredient fi) {
                    final FluidStack[] stacks = fi.getStacks();
                    if (stacks.length > 0 && !stacks[0].isEmpty()) {
                        final ResourceLocation id = ForgeRegistries.FLUIDS.getKey(stacks[0].getFluid());
                        if (id != null) {
                            final String key = "fluid:" + id;
                            final String name = stacks[0].getDisplayName().getString();
                            final int amt = Math.max(1, fi.getAmount());
                            unique.putIfAbsent(name, new FuelEntry(key, name, true, 0, dur, 0, amt, null, 0));
                        }
                    }
                }
            }

            for (final Content c : gt.getInputContents(ItemRecipeCapability.CAP)) {
                if (c.content instanceof final Ingredient ing) {
                    final ItemStack[] stacks = ing.getItems();
                    if (stacks.length > 0 && !stacks[0].isEmpty()) {
                        final ResourceLocation id = ForgeRegistries.ITEMS.getKey(stacks[0].getItem());
                        if (id != null) {
                            final String key = "item:" + id;
                            final String name = stacks[0].getHoverName().getString();
                            final int amt = c.content instanceof final SizedIngredient si ? Math.max(1, si.getAmount()) : 1;
                            unique.putIfAbsent(name, new FuelEntry(key, name, false, 0, dur, 0, amt, null, 0));
                        }
                    }
                }
            }
        }
        return new ArrayList<>(unique.values());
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

    public static List<PowerSetting.Option> fuelOptions(final List<FuelEntry> fuels) {
        if (fuels.isEmpty()) return List.of(new PowerSetting.Option("None", "None"));
        final List<PowerSetting.Option> out = new ArrayList<>(fuels.size());
        for (final FuelEntry f : fuels) {
            out.add(new PowerSetting.Option(f.name(), f.name()));
        }
        return Collections.unmodifiableList(out);
    }

    @Nullable
    public static FuelEntry findFuel(final List<FuelEntry> fuels, final String name) {
        if (fuels.isEmpty()) return null;
        for (final FuelEntry f : fuels) {
            if (f.name().equals(name)) return f;
        }
        return fuels.get(0);
    }
}
