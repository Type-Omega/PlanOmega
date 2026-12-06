/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/power/sources/SteamMakers.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.power.sources;

import static com.typeomega.planomega.power.sources.Helpers.*;

import com.typeomega.planomega.power.PowerData;
import com.typeomega.planomega.power.PowerData.FuelEntry;
import com.typeomega.planomega.power.PowerGroup;
import com.typeomega.planomega.power.PowerModel;
import com.typeomega.planomega.power.PowerModel.Flow;
import com.typeomega.planomega.power.PowerSetting;
import com.typeomega.planomega.power.PowerSource;
import java.util.ArrayList;
import java.util.List;

/**
 * GTCEu Modern Large Boilers:
 * {@code com.gregtechceu.gtceu.common.machine.multiblock.steam.LargeBoilerMachine} and
 * {@code com.gregtechceu.gtceu.config.ConfigHolder.MachineConfigs.LargeBoilers}.
 */
public final class SteamMakers {

    private SteamMakers() {}

    public static List<PowerSource> sources() {
        final List<FuelEntry> fuels = PowerData.get().largeBoilerFuels;
        return List.of(
                buildBoiler("large-bronze-boiler", "Large Bronze Boiler", "LV", PowerData.LARGE_BOILER_BRONZE_STEAM_PT, fuels),
                buildBoiler("large-steel-boiler", "Large Steel Boiler", "MV", PowerData.LARGE_BOILER_STEEL_STEAM_PT, fuels),
                buildBoiler("large-titanium-boiler", "Large Titanium Boiler", "HV", PowerData.LARGE_BOILER_TITANIUM_STEAM_PT, fuels),
                buildBoiler("large-tungstensteel-boiler", "Large Tungstensteel Boiler", "EV", PowerData.LARGE_BOILER_TUNGSTENSTEEL_STEAM_PT, fuels));
    }

    private static PowerSource buildBoiler(
            final String id,
            final String name,
            final String unlock,
            final int steamPerTick,
            final List<FuelEntry> fuels) {
        final String defaultFuel = fuels.isEmpty() ? "None" : fuels.get(0).name();
        final List<PowerSetting> settings = List.of(
                new PowerSetting.Select("fuel", "Fuel", PowerData.fuelOptions(fuels), defaultFuel),
                new PowerSetting.Number("throttle", "Throttle %", 100, 25, 100, 5));

        return new PowerSource(
                id,
                name,
                PowerGroup.STEAM,
                unlock,
                formatAmount(steamPerTick) + " mB/t Steam at 100% throttle (GTCEu LargeBoilerMachine).",
                settings,
                read -> {
                    final double throttle = Math.max(0.25, Math.min(1.0, read.number("throttle") / 100.0));
                    final double actualSteamPerSec = steamPerTick * throttle * 20.0;
                    final double waterPerSec = actualSteamPerSec / PowerData.LARGE_BOILER_STEAM_PER_WATER;
                    final FuelEntry fuel = PowerData.findFuel(fuels, read.select("fuel"));

                    final List<Flow> inputs = new ArrayList<>();
                    inputs.add(liters("fluid:minecraft:water", waterPerSec));
                    if (fuel != null && fuel.durationTicks() > 0) {
                        // In GTCEu LargeBoilerMachine, recipe duration scales inversely with maxTemperature / 800
                        // and throttle scales fuel consumption linearly.
                        final double boilerSpeed = steamPerTick / (double) PowerData.LARGE_BOILER_BRONZE_STEAM_PT;
                        final double fuelPerSec = (fuel.inputAmount() * 20.0 / fuel.durationTicks()) * boilerSpeed * throttle;
                        inputs.add(fuel.fluid() ? liters(fuel.key(), fuelPerSec) : items(fuel.key(), fuelPerSec));
                    }

                    return new PowerModel(
                            0,
                            inputs,
                            List.of(liters("fluid:gtceu:steam", actualSteamPerSec)),
                            List.of(stat("Steam", formatAmount(steamPerTick * throttle) + " mB/t")));
                });
    }
}
