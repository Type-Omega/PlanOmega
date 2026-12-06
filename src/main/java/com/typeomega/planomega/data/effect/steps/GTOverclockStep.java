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

        final int steamLevel = MachineProfile.getInt(settings, Settings.STEAM_LEVEL.key(), 0);
        if (steamLevel > 0) {
            return steam(baseDur, baseEut, parallels, settings);
        }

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

    // EN: GTNA large steam machine (GTNL parity, D-483): no electric overclock; time x spec / 2^n, EU/t x spec x 4^n
    // EN: per parallel; a recipe above the spec's tier is refused. Paid in steam at 2 mB per EU (PowerData).
    // PT: Máquina grande a vapor do GTNA (paridade GTNL, D-483): sem overclock elétrico; tempo x spec / 2^n, EU/t x
    // PT: spec x 4^n por paralelo; receita acima do tier do spec é recusada. Paga em vapor a 2 mB por EU (PowerData).
    // ZH: GTNA 大型蒸汽机器（GTNL 对等，D-483）：无电力超频；时间 x spec / 2^n，EU/t x spec x 4^n（每并行）；
    // ZH: 高于 spec 等级的配方被拒绝。以每 EU 2 mB 蒸汽支付（PowerData）。
    public static EffectResult steam(final int baseDur, final long baseEut, final int parallels,
                              final Map<String, Object> settings) {
        final int maxTier = MachineProfile.getInt(settings, Settings.STEAM_MAX_TIER.key(), 14);
        final int oc = Math.max(0, Math.min(4, MachineProfile.getInt(settings, Settings.STEAM_OC.key(), 0)));
        final double durMult = MachineProfile.getInt(settings, Settings.STEAM_DURATION_BP.key(), 10_000) / 10_000.0;
        final double euMult = MachineProfile.getInt(settings, Settings.STEAM_EU_PCT.key(), 100) / 100.0;
        if (Tiers.index(Tiers.forEuT(baseEut)) > maxTier) {
            return new EffectResult(baseDur, baseEut, parallels).stall("TIER");
        }
        final int dur = Math.max(1, (int) (baseDur * durMult / (1 << oc)));
        // EN: GTNA bills parallels x EU factor on the recipe's EU/t in one multiplier, so round once at the end.
        // PT: O GTNA cobra paralelos x fator de EU num só multiplicador sobre o EU/t, então arredonda uma vez no fim.
        // ZH: GTNA 将并行数 x EU 系数作为一个倍率作用于 EU/t，因此只在最后取整一次。
        final long eut = Math.max(1L, Math.round(baseEut * euMult * (1L << (2 * oc)) * parallels));
        return new EffectResult(dur, eut, parallels);
    }
}
