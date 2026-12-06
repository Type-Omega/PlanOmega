/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/power/sources/Singleblocks.java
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
 * GTCEu Modern singleblock generators: Steam Turbine, Gas Turbine, and Combustion Generator (LV/MV/HV).
 * Source: {@code com.gregtechceu.gtceu.common.data.GTMachines#COMBUSTION}, {@code #STEAM_TURBINE}, {@code #GAS_TURBINE}.
 */
public final class Singleblocks {

    private Singleblocks() {}

    public static List<PowerSource> sources() {
        final PowerData data = PowerData.get();
        return List.of(
                build("steam-turbine", "Steam Turbine", "LV", "Burns steam at 2 mB/EU (LV-HV).", data.steamFuels),
                build("gas-turbine", "Gas Turbine", "LV", "Burns gas fuels from gtceu:gas_turbine (LV-HV).", data.gasFuels),
                build("combustion-generator", "Combustion Generator", "LV",
                        "Burns liquid fuels from gtceu:combustion_generator (LV-HV).", data.combustionFuels));
    }

    private static PowerSource build(
            final String id,
            final String name,
            final String unlock,
            final String blurb,
            final List<FuelEntry> fuels) {
        final String defaultFuel = fuels.isEmpty() ? "None" : fuels.get(0).name();
        final List<PowerSetting> settings = List.of(
                new PowerSetting.Select("tier", "Tier", basicGeneratorTiers(), "LV"),
                new PowerSetting.Select("fuel", "Fuel", PowerData.fuelOptions(fuels), defaultFuel));

        return new PowerSource(id, name, PowerGroup.BURNERS, unlock, blurb, settings, read -> {
            final String tier = read.select("tier");
            final double eut = tierVoltage(tier);
            final FuelEntry fuel = PowerData.findFuel(fuels, read.select("fuel"));
            if (fuel == null || fuel.euPerUnit() <= 0) {
                return new PowerModel(0, List.of(), List.of(), List.of(stat("Status", "No fuel recipe")));
            }
            final double unitsPerSecond = (eut * 20.0) / fuel.euPerUnit();
            final List<Flow> inputs = List.of(fuel.fluid() ? liters(fuel.key(), unitsPerSecond) : items(fuel.key(), unitsPerSecond));
            final List<Flow> outputs = new ArrayList<>();
            if (fuel.byproductKey() != null && fuel.byproductPerUnit() > 0) {
                outputs.add(liters(fuel.byproductKey(), unitsPerSecond * fuel.byproductPerUnit()));
            }
            return new PowerModel(
                    eut,
                    inputs,
                    outputs,
                    List.of(stat("Energy", formatAmount(fuel.euPerUnit()) + " EU/" + (fuel.fluid() ? "mB" : "item"))));
        });
    }
}
