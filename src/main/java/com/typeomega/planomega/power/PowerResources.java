/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/power/PowerResources.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.power;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Resolves GTCEu/Minecraft item and fluid keys ({@code "fluid:mod:name"} or {@code "item:mod:name"})
 * directly against Forge registries at runtime without any static GTNH mapping JSON.
 */
public final class PowerResources {

    public static class Ref {

        public String kind;
        public String id;
        public String displayName;
        public String dominantColor;

        public Ref(final String kind, final String id, final String displayName) {
            this.kind = kind;
            this.id = id;
            this.displayName = displayName;
        }

        public boolean fluid() {
            return "fluid".equals(kind);
        }

        public int rgb() {
            if (dominantColor == null || !dominantColor.startsWith("#") || dominantColor.length() != 7) return -1;
            try {
                return Integer.parseInt(dominantColor.substring(1), 16);
            } catch (final NumberFormatException e) {
                return -1;
            }
        }
    }

    @Nullable
    public static Ref resolve(@Nullable final String keyOrName) {
        if (keyOrName == null || keyOrName.isBlank()) return null;
        if (keyOrName.startsWith("fluid:")) {
            final String id = keyOrName.substring("fluid:".length());
            return new Ref("fluid", id, id);
        }
        if (keyOrName.startsWith("item:")) {
            final String id = keyOrName.substring("item:".length());
            return new Ref("item", id, id);
        }
        final ResourceLocation rl = ResourceLocation.tryParse(keyOrName);
        if (rl != null) {
            try {
                if (ForgeRegistries.FLUIDS != null && ForgeRegistries.FLUIDS.containsKey(rl)) {
                    return new Ref("fluid", rl.toString(), rl.getPath());
                }
                if (ForgeRegistries.ITEMS != null && ForgeRegistries.ITEMS.containsKey(rl)) {
                    return new Ref("item", rl.toString(), rl.getPath());
                }
            } catch (final Throwable ignored) {
                // Headless unit test without Forge registries initialized
            }
        }
        return null;
    }

    @Nullable
    public static Ref machineIcon(final String sourceId) {
        return switch (sourceId) {
            case "steam-turbine" -> new Ref("item", "gtceu:lv_steam_turbine", "Steam Turbine");
            case "gas-turbine" -> new Ref("item", "gtceu:lv_gas_turbine", "Gas Turbine");
            case "combustion-generator" -> new Ref("item", "gtceu:lv_combustion", "Combustion Generator");
            case "large-combustion-engine" -> new Ref("item", "gtceu:large_combustion_engine", "Large Combustion Engine");
            case "extreme-combustion-engine" -> new Ref("item", "gtceu:extreme_combustion_engine", "Extreme Combustion Engine");
            case "large-bronze-boiler" -> new Ref("item", "gtceu:bronze_large_boiler", "Large Bronze Boiler");
            case "large-steel-boiler" -> new Ref("item", "gtceu:steel_large_boiler", "Large Steel Boiler");
            case "large-titanium-boiler" -> new Ref("item", "gtceu:titanium_large_boiler", "Large Titanium Boiler");
            case "large-tungstensteel-boiler" -> new Ref("item", "gtceu:tungstensteel_large_boiler", "Large Tungstensteel Boiler");
            case "large-steam-turbine" -> new Ref("item", "gtceu:steam_large_turbine", "Large Steam Turbine");
            case "large-gas-turbine" -> new Ref("item", "gtceu:gas_large_turbine", "Large Gas Turbine");
            case "large-plasma-turbine" -> new Ref("item", "gtceu:plasma_large_turbine", "Large Plasma Turbine");
            default -> null;
        };
    }

    private PowerResources() {}
}
