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
 * GTCEu Modern overclocking step: computes overclocked duration, EU/t, coil heat discounts/perfect OCs,
 * parallel throughput, and tier-too-low stalls.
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

        final String reqTier = MachineProfile.getString(settings, Settings.VOLTAGE.key(), "OFF");
        final int minTierIdx = Tiers.index(Tiers.forEuT(baseEut));
        final int runTierIdx = "OFF".equals(reqTier) ? minTierIdx : Tiers.index(reqTier);

        if (runTierIdx < minTierIdx) {
            return new EffectResult(baseDur, baseEut, parallels).stall("TIER");
        }
        if (recipeHeat > 0 && machineHeat > 0 && machineHeat < recipeHeat) {
            return new EffectResult(baseDur, baseEut, parallels).stall("HEAT");
        }

        // EN: GTCEu Modern coil mechanics: 5% EU discount per 900K excess heat, 1 perfect OC per 1800K excess heat.
        // PT: Mecânica de bobinas GTCEu Modern: 5% de desconto de EU a cada 900K extras, 1 OC perfeito a cada 1800K.
        // ZH: GTCEu Modern 线圈机制：每超出 900K 减少 5% EU 消耗，每超出 1800K 获得 1 次完美超频。
        double eutMult = Math.max(0.01, 1.0 - eutDiscountPct / 100.0);
        int bonusPerfectOcs = 0;
        if (recipeHeat > 0 && machineHeat > recipeHeat) {
            final int excess = machineHeat - recipeHeat;
            eutMult *= Math.pow(0.95, excess / 900);
            bonusPerfectOcs = excess / 1800;
        }

        final long maxBudget = (long) (Tiers.MAX_EUT[runTierIdx] * amp);
        long eut = Math.max(1L, Math.round(baseEut * eutMult));
        int dur = baseDur;

        if (!noOc && baseEut > 0) {
            int ocs = 0;
            while (dur > 1 && eut * 4L <= maxBudget) {
                eut *= 4L;
                final boolean isPerfect = perfectOc || ocs < bonusPerfectOcs;
                dur = Math.max(1, isPerfect ? dur / 4 : dur / 2);
                ocs++;
            }
        }

        final EffectResult out = new EffectResult(dur, eut * parallels, parallels);
        ctx.properties().putIfAbsent(GTKeys.TOTAL_EU, out.energyPerT() * out.durationTicks());
        return out;
    }
}
