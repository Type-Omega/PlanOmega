package com.typeomega.planomega.integration.gtna;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * Runtime-only reader for GTNA's {@code LargeSteamSpecs} and GTNA hatch math.
 * Reads {@code LargeSteamSpecs} via reflection at runtime rather than copying numbers.
 */
public final class GTNAIntegration {

    public record SteamSpec(String name, int defaultParallel, int maxParallel, double durationMultiplier) {}

    private GTNAIntegration() {}

    public static boolean isLoaded() {
        try {
            return ModList.get().isLoaded("gtna");
        } catch (final Throwable t) {
            return false;
        }
    }

    /**
     * Reads GTNA's {@code com.raishxn.gtna.common.machine.multiblock.steam.LargeSteamSpecs}
     * fields at runtime. Returns empty map if GTNA is not loaded.
     */
    public static Map<String, SteamSpec> readLargeSteamSpecs() {
        if (!isLoaded()) return Collections.emptyMap();
        final Map<String, SteamSpec> out = new LinkedHashMap<>();
        try {
            final Class<?> cls = Class.forName("com.raishxn.gtna.common.machine.multiblock.steam.LargeSteamSpecs");
            for (final Field f : cls.getFields()) {
                final Object val = f.get(null);
                if (val == null) continue;
                final Class<?> rec = val.getClass();
                final Method mDef = rec.getMethod("defaultParallel");
                final Method mMax = rec.getMethod("maxParallel");
                final Method mDur = rec.getMethod("durationMultiplier");
                final int defP = ((Number) mDef.invoke(val)).intValue();
                final int maxP = ((Number) mMax.invoke(val)).intValue();
                final double durM = ((Number) mDur.invoke(val)).doubleValue();
                out.put(f.getName(), new SteamSpec(f.getName(), defP, maxP, durM));
            }
        } catch (final Throwable ignored) {
            // GTNA not present or incompatible spec shape
        }
        return Collections.unmodifiableMap(out);
    }

    @Nullable
    public static SteamSpec findSteamSpec(final String recipeTypePath) {
        final Map<String, SteamSpec> specs = readLargeSteamSpecs();
        if (specs.isEmpty()) return null;
        final String upper = recipeTypePath.toUpperCase();
        if (specs.containsKey(upper)) return specs.get(upper);
        if (upper.contains("MACERAT")) return specs.get("CRUSHER");
        if (upper.contains("SMELT") || upper.contains("FURNACE")) return specs.get("FURNACE");
        if (upper.contains("ALLOY")) return specs.get("ALLOY_SMELTER");
        if (upper.contains("FORGE_HAMMER") || upper.contains("HAMMER")) return specs.get("HAMMER");
        if (upper.contains("COMPRESS")) return specs.get("COMPRESSOR");
        if (upper.contains("EXTRACT")) return specs.get("EXTRACTOR");
        if (upper.contains("WASH")) return specs.get("ORE_WASHER");
        if (upper.contains("MIX")) return specs.get("MIXER");
        if (upper.contains("THERMAL")) return specs.get("THERMAL_CENTRIFUGE");
        if (upper.contains("CENTRIFUGE")) return specs.get("CENTRIFUGE");
        if (upper.contains("BATH")) return specs.get("BATH");
        if (upper.contains("LATHE")) return specs.get("LATHE");
        if (upper.contains("CUT")) return specs.get("CUTTING");
        if (upper.contains("BEND")) return specs.get("BENDING");
        if (upper.contains("EXTRUD")) return specs.get("EXTRUDER");
        if (upper.contains("WIREMILL")) return specs.get("WIREMILL");
        if (upper.contains("SIFT")) return specs.get("SIFTER");
        if (upper.contains("FORMING")) return specs.get("FORMING_PRESS");
        return null;
    }

    /**
     * GTCEu {@code ParallelHatchPartMachine} max parallel: {@code 4^(tier - EV)} (IV=4, LuV=16, ZPM=64, UV=256).
     * Source: {@code com.gregtechceu.gtceu.common.machine.multiblock.part.ParallelHatchPartMachine}.
     */
    public static int gtceuParallelHatchMax(final int tier) {
        if (tier < 5) return 1; // Below IV
        return (int) Math.pow(4, tier - 4);
    }
}
