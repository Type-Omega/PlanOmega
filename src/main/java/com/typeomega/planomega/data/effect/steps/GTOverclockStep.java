/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/effect/steps/GTOverclockStep.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.effect.steps;

import com.typeomega.planomega.api.RecipePropertyAPI;
import com.typeomega.planomega.data.MachineProfile;
import com.typeomega.planomega.data.RecipeContext;
import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.effect.EffectResult;
import com.typeomega.planomega.data.effect.EffectStep;
import com.typeomega.planomega.data.provider.GTKeys;
import com.typeomega.planomega.machines.web.Tiers;
import java.util.Map;

/**
 * GTCEu Modern 7.5.3 overclocking step:
 * <ul>
 *   <li>Standard OC: 4x EU/t for 2x speed ({@code OverclockingLogic#NON_PERFECT_OVERCLOCK}),
 *       or 4x speed when perfect OC is enabled ({@code OverclockingLogic#PERFECT_OVERCLOCK}).</li>
 *   <li>ULV rule: ULV recipes lose 1 OC step ({@code OverclockingLogic#getModifier}:
 *       {@code if (recipeTier == GTValues.ULV) OCs--}).</li>
 *   <li>Tick limit: non-subtick OC stops if next duration &lt; 1 tick ({@code OverclockingLogic#standardOC}).</li>
 *   <li>Heating coils: 5% EU/t discount per 900K excess heat ({@code OverclockingLogic#getCoilEUtDiscount},
 *       {@code COIL_EUT_DISCOUNT_TEMPERATURE = 900}) and 1 perfect OC per 1800K excess heat
 *       ({@code OverclockingLogic#heatingCoilOC}).</li>
 * </ul>
 */
public final class GTOverclockStep implements EffectStep {

    private static final GTOverclockStep INSTANCE = new GTOverclockStep();

    private GTOverclockStep() {}

    public static GTOverclockStep create() {
        return INSTANCE;
    }

    @Override
    public EffectResult apply(final EffectResult current, final Map<String, Object> settings, final RecipeContext ctx) {
        final int baseDur = Math.max(1, ctx.getOrDefault(RecipePropertyAPI.DURATION_TICKS, current.durationTicks()));
        final long baseEut = Math.max(0L, ctx.getOrDefault(GTKeys.EU_PER_TICK, 0L));
        final int recipeHeat = ctx.getOrDefault(GTKeys.COIL_HEAT, 0);
        final int parallels = Math.max(1, MachineProfile.getInt(settings, Settings.PARALLELS.key(), 1));
        final int amp = Math.max(1, MachineProfile.getInt(settings, Settings.AMP.key(), 1));
        final boolean noOc = MachineProfile.getBool(settings, Settings.NO_OVERCLOCK.key(), false);
        final boolean perfectOc = MachineProfile.getBool(settings, Settings.PERFECT_OC.key(), false);
        final int machineHeat = MachineProfile.getInt(settings, Settings.MACHINE_HEAT.key(), 0);
        final int eutDiscountPct = MachineProfile.getInt(settings, Settings.EUT_DISCOUNT.key(), 0);
        final int speedPct = Math.max(10, MachineProfile.getInt(settings, Settings.SPEED.key(), 100));

        final String reqTier = MachineProfile.getString(settings, Settings.VOLTAGE.key(), "OFF");
        final int minTierIdx = Tiers.index(Tiers.forEuT(baseEut));
        final int runTierIdx = "OFF".equals(reqTier) ? minTierIdx : Tiers.index(reqTier);

        if (runTierIdx < minTierIdx) {
            return new EffectResult(baseDur, baseEut, parallels).stall("TIER");
        }
        if (recipeHeat > 0 && machineHeat > 0 && machineHeat < recipeHeat) {
            return new EffectResult(baseDur, baseEut, parallels).stall("HEAT");
        }

        // Source: OverclockingLogic#getCoilEUtDiscount, #heatingCoilOC
        double eutMult = Math.max(0.01, 1.0 - eutDiscountPct / 100.0);
        int bonusPerfectOcs = 0;
        if (recipeHeat > 0 && machineHeat > recipeHeat) {
            final int excess = machineHeat - recipeHeat;
            if (recipeHeat >= 900) {
                eutMult *= Math.pow(0.95, excess / 900);
            }
            bonusPerfectOcs = excess / 1800;
        }

        final long maxBudget = (long) (Tiers.MAX_EUT[runTierIdx] * amp);
        long eut = Math.max(1L, Math.round(baseEut * eutMult));
        int dur = Math.max(1, Math.round(baseDur * (speedPct / 100.0f)));

        if (!noOc && baseEut > 0) {
            // Source: OverclockingLogic#getModifier — ULV recipes get 1 fewer OC
            int maxOcs = Integer.MAX_VALUE;
            if (minTierIdx == 0 && amp == 1) {
                maxOcs = Math.max(0, runTierIdx - 1);
            }
            int ocs = 0;
            // Source: OverclockingLogic#standardOC — stop if potentialDuration < 1 or potentialEUt > maxVoltage
            while (ocs < maxOcs && eut * 4L <= maxBudget) {
                final boolean isPerfect = perfectOc || ocs < bonusPerfectOcs;
                final int nextDur = isPerfect ? dur / 4 : dur / 2;
                if (nextDur < 1) break;
                eut *= 4L;
                dur = nextDur;
                ocs++;
            }
        }

        final EffectResult out = new EffectResult(dur, eut * parallels, parallels);
        ctx.properties().putIfAbsent(GTKeys.TOTAL_EU, out.energyPerT() * out.durationTicks());
        return out;
    }
}
