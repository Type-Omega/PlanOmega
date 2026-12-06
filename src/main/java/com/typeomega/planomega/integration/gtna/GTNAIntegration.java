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

    /** Casing tiers of GTNA's steam multiblocks ({@code LargeSteamSpecs.BRONZE}, {@code STEEL}). */
    public static final int BRONZE = 1;
    public static final int STEEL = 2;

    /** One GTNA steam machine at one casing tier: parallel cap, time and EU/t multipliers, recipe tier cap. */
    public record Level(int parallel, double durationMultiplier, double euMultiplier, int maxRecipeTier) {}

    public record SteamSpec(String name, Level bronze, Level steel, boolean overclock) {

        public Level level(final int casingTier) {
            return casingTier >= STEEL ? steel : bronze;
        }
    }

    // EN: GTCEu recipe type path -> LargeSteamSpecs field. Exact names, so "alloy_smelter" never falls to FURNACE.
    // PT: Caminho do tipo de receita do GTCEu -> campo do LargeSteamSpecs. Nome exato, para "alloy_smelter" não cair
    // PT: no FURNACE.
    // ZH: GTCEu 配方类型路径 -> LargeSteamSpecs 字段。精确匹配，避免 "alloy_smelter" 误配到 FURNACE。
    static final Map<String, String> SPEC_OF_TYPE = Map.ofEntries(
            Map.entry("macerator", "CRUSHER"),
            Map.entry("furnace", "FURNACE"),
            Map.entry("smelting", "FURNACE"),
            Map.entry("alloy_smelter", "ALLOY_SMELTER"),
            Map.entry("forge_hammer", "HAMMER"),
            Map.entry("compressor", "COMPRESSOR"),
            Map.entry("extractor", "EXTRACTOR"),
            Map.entry("ore_washer", "ORE_WASHER"),
            Map.entry("mixer", "MIXER"),
            Map.entry("centrifuge", "CENTRIFUGE"),
            Map.entry("thermal_centrifuge", "THERMAL_CENTRIFUGE"),
            Map.entry("chemical_bath", "BATH"),
            Map.entry("lathe", "LATHE"),
            Map.entry("cutter", "CUTTING"),
            Map.entry("bender", "BENDING"),
            Map.entry("extruder", "EXTRUDER"),
            Map.entry("wiremill", "WIREMILL"),
            Map.entry("sifter", "SIFTER"),
            Map.entry("forming_press", "FORMING_PRESS"),
            Map.entry("circuit_assembler", "CIRCUIT_ASSEMBLER"));

    private static volatile Map<String, SteamSpec> cache;

    private GTNAIntegration() {}

    public static boolean isLoaded() {
        try {
            return ModList.get().isLoaded("gtna");
        } catch (final Throwable t) {
            return false;
        }
    }

    /**
     * Reads every spec of GTNA's {@code com.raishxn.gtna.common.machine.multiblock.steam.LargeSteamSpecs}.
     * Returns an empty map if GTNA is not loaded.
     */
    public static Map<String, SteamSpec> readLargeSteamSpecs() {
        if (!isLoaded()) return Collections.emptyMap();
        Map<String, SteamSpec> c = cache;
        if (c == null) {
            try {
                c = readSpecs(Class.forName("com.raishxn.gtna.common.machine.multiblock.steam.LargeSteamSpecs"));
            } catch (final Throwable t) {
                c = Collections.emptyMap();
            }
            cache = c;
        }
        return c;
    }

    /** Reads the spec records of a {@code LargeSteamSpecs}-shaped class; skips fields that are not specs. */
    static Map<String, SteamSpec> readSpecs(final Class<?> cls) {
        final Map<String, SteamSpec> out = new LinkedHashMap<>();
        for (final Field f : cls.getFields()) {
            if (!f.getType().isRecord()) continue;
            try {
                final SteamSpec spec = readSpec(f.getName(), f.get(null));
                if (spec != null) out.put(f.getName(), spec);
            } catch (final Throwable ignored) {
                // EN: one odd field must not hide the others. PT: um campo estranho não esconde os outros.
                // ZH: 单个异常字段不应影响其他字段。
            }
        }
        return Collections.unmodifiableMap(out);
    }

    @Nullable
    private static SteamSpec readSpec(final String name, @Nullable final Object spec) throws Exception {
        if (spec == null) return null;
        final Class<?> rec = spec.getClass();
        try {
            // GTNA 0.6.5+: everything per casing tier (GTNL parity, D-483).
            final Method cap = rec.getMethod("parallelCap", int.class);
            final Method dur = rec.getMethod("durationMultiplier", int.class);
            final Method eu = rec.getMethod("euMultiplier", int.class);
            final Method tier = rec.getMethod("recipeTier", int.class);
            final boolean oc = (Boolean) rec.getMethod("overclock").invoke(spec);
            return new SteamSpec(name, level(spec, cap, dur, eu, tier, BRONZE), level(spec, cap, dur, eu, tier, STEEL),
                    oc);
        } catch (final NoSuchMethodException old) {
            // GTNA 0.6.4 and older: one time multiplier, LV recipes, 2x speed in steel.
            final int def = ((Number) rec.getMethod("defaultParallel").invoke(spec)).intValue();
            final int max = ((Number) rec.getMethod("maxParallel").invoke(spec)).intValue();
            final double d = ((Number) rec.getMethod("durationMultiplier").invoke(spec)).doubleValue();
            return new SteamSpec(name, new Level(def, d, 1.0, 1), new Level(max, d / 2, 1.0, 1), false);
        }
    }

    private static Level level(final Object spec, final Method cap, final Method dur, final Method eu,
                               final Method tier, final int casing) throws Exception {
        return new Level(((Number) cap.invoke(spec, casing)).intValue(),
                ((Number) dur.invoke(spec, casing)).doubleValue(),
                ((Number) eu.invoke(spec, casing)).doubleValue(),
                ((Number) tier.invoke(spec, casing)).intValue());
    }

    @Nullable
    public static SteamSpec findSteamSpec(final String recipeTypeId) {
        return findSteamSpec(recipeTypeId, readLargeSteamSpecs());
    }

    @Nullable
    static SteamSpec findSteamSpec(final String recipeTypeId, final Map<String, SteamSpec> specs) {
        if (recipeTypeId == null || specs.isEmpty()) return null;
        final String path = recipeTypeId.substring(recipeTypeId.indexOf(':') + 1).toLowerCase(java.util.Locale.ROOT);
        final String field = SPEC_OF_TYPE.get(path);
        return field == null ? null : specs.get(field);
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
