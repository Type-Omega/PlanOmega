/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/power/sources/Engines.java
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
 * GTCEu Modern Combustion Engine multiblocks:
 * {@code LargeCombustionEngineMachine} (EV, 2048 EU/t base, 1.5x with Oxygen) and
 * {@code ExtremeCombustionEngineMachine} (IV, 8192 EU/t base, 2.0x with Liquid Oxygen).
 */
public final class Engines {

    private Engines() {}

    public static List<PowerSource> sources() {
        final List<FuelEntry> fuels = PowerData.get().combustionFuels;
        return List.of(
                buildEngine(
                        "large-combustion-engine",
                        "Large Combustion Engine",
                        "EV",
                        "2,048 EU/t base (6,144 EU/t boosted with Oxygen).",
                        PowerData.LARGE_COMBUSTION_ENGINE_BASE_EUT,
                        PowerData.LARGE_COMBUSTION_ENGINE_OXYGEN_BOOST,
                        "fluid:gtceu:oxygen",
                        20.0,
                        fuels),
                buildEngine(
                        "extreme-combustion-engine",
                        "Extreme Combustion Engine",
                        "IV",
                        "8,192 EU/t base (32,768 EU/t boosted with Liquid Oxygen).",
                        PowerData.EXTREME_COMBUSTION_ENGINE_BASE_EUT,
                        PowerData.EXTREME_COMBUSTION_ENGINE_LIQUID_OXYGEN_BOOST,
                        "fluid:gtceu:liquid_oxygen",
                        80.0,
                        fuels));
    }

    private static PowerSource buildEngine(
            final String id,
            final String name,
            final String unlock,
            final String blurb,
            final long baseEut,
            final double oxygenBoost,
            final String oxygenFluidKey,
            final double oxygenPerSecond,
            final List<FuelEntry> fuels) {
        final String defaultFuel = fuels.isEmpty() ? "None" : fuels.get(0).name();
        final List<PowerSetting> settings = List.of(
                new PowerSetting.Select("fuel", "Fuel", PowerData.fuelOptions(fuels), defaultFuel),
                new PowerSetting.Toggle("boosted", "Oxygen Boost", false));

        return new PowerSource(id, name, PowerGroup.ENGINES, unlock, blurb, settings, read -> {
            final FuelEntry fuel = PowerData.findFuel(fuels, read.select("fuel"));
            if (fuel == null || fuel.euPerUnit() <= 0) {
                return new PowerModel(0, List.of(), List.of(), List.of(stat("Status", "No fuel recipe")));
            }
            final boolean boosted = read.on("boosted");
            // LargeCombustionEngineMachine: boosted doubles max voltage (2x fuel rate) and multiplies output by 1.5x or 2.0x
            final double fuelEuPerSecond = boosted ? baseEut * 2.0 * 20.0 : baseEut * 20.0;
            final double outputEut = boosted ? baseEut * 2.0 * oxygenBoost : baseEut;
            final double fuelPerSecond = fuelEuPerSecond / fuel.euPerUnit();

            final List<Flow> inputs = new ArrayList<>();
            inputs.add(liters(fuel.key(), fuelPerSecond));
            // LargeCombustionEngineMachine: 1 mB Lubricant every 72 ticks = 20/72 mB/s
            inputs.add(liters("fluid:gtceu:lubricant", 20.0 / 72.0));
            if (boosted) {
                inputs.add(liters(oxygenFluidKey, oxygenPerSecond));
            }
            return new PowerModel(
                    outputEut,
                    inputs,
                    List.of(),
                    List.of(stat("Boost", boosted ? number(oxygenBoost) + "x" : "1x")));
        });
    }
}
