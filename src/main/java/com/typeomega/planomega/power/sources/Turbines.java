/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/power/sources/Turbines.java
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
 * GTCEu Modern Large Turbines:
 * {@code com.gregtechceu.gtceu.common.machine.multiblock.generator.LargeTurbineMachine} and
 * {@code com.gregtechceu.gtceu.common.data.machines.GTMultiMachines}.
 */
public final class Turbines {

    private Turbines() {}

    public static List<PowerSource> sources() {
        final PowerData data = PowerData.get();
        return List.of(
                buildTurbine("large-steam-turbine", "Large Steam Turbine", "HV",
                        PowerData.LARGE_STEAM_TURBINE_BASE_EUT, data.steamFuels),
                buildTurbine("large-gas-turbine", "Large Gas Turbine", "EV",
                        PowerData.LARGE_GAS_TURBINE_BASE_EUT, data.gasFuels),
                buildTurbine("large-plasma-turbine", "Large Plasma Turbine", "IV",
                        PowerData.LARGE_PLASMA_TURBINE_BASE_EUT, data.plasmaFuels));
    }

    private static PowerSource buildTurbine(
            final String id,
            final String name,
            final String unlock,
            final long baseEut,
            final List<FuelEntry> fuels) {
        final String defaultFuel = fuels.isEmpty() ? "None" : fuels.get(0).name();
        final List<PowerSetting> settings = List.of(
                new PowerSetting.Select("fuel", "Fuel", PowerData.fuelOptions(fuels), defaultFuel),
                new PowerSetting.Number("rotorPower", "Rotor Power %", 100, 50, 400, 10),
                new PowerSetting.Number("rotorEfficiency", "Rotor Efficiency %", 100, 50, 200, 5));

        return new PowerSource(
                id,
                name,
                PowerGroup.TURBINES,
                unlock,
                "GTCEu LargeTurbineMachine: base " + formatAmount(baseEut) + " EU/t scaled by rotor power & efficiency.",
                settings,
                read -> {
                    final FuelEntry fuel = PowerData.findFuel(fuels, read.select("fuel"));
                    if (fuel == null || fuel.euPerUnit() <= 0) {
                        return new PowerModel(0, List.of(), List.of(), List.of(stat("Status", "No fuel recipe")));
                    }
                    // LargeTurbineMachine: maxOutput = BASE_EU_OUTPUT * rotorHolder.getTotalPower() / 100
                    // durationMultiplier = rotorHolder.getTotalEfficiency() / 100.0
                    final double powerMult = Math.max(0.1, read.number("rotorPower") / 100.0);
                    final double effMult = Math.max(0.1, read.number("rotorEfficiency") / 100.0);
                    final double outputEut = baseEut * powerMult;
                    final double fuelPerSec = (outputEut * 20.0) / (fuel.euPerUnit() * effMult);

                    final List<Flow> inputs = List.of(liters(fuel.key(), fuelPerSec));
                    final List<Flow> outputs = new ArrayList<>();
                    if (fuel.byproductKey() != null && fuel.byproductPerUnit() > 0) {
                        outputs.add(liters(fuel.byproductKey(), fuelPerSec * fuel.byproductPerUnit()));
                    }
                    return new PowerModel(
                            outputEut,
                            inputs,
                            outputs,
                            List.of(stat("Efficiency", percent(effMult))));
                });
    }
}
