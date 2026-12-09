package com.typeomega.planomega.ui.card;

import org.jetbrains.annotations.Nullable;

/**
 * Pure-Java math for card machine counts, parallel-scaled port rates, and EU/t totals.
 */
public final class CardRateMath {

    private CardRateMath() {}

    public static double effectiveMachines(
            final boolean power,
            @Nullable final String stall,
            @Nullable final Double solvedOps,
            final boolean fixed,
            final int configuredCount) {
        if (!power && stall != null) return 0.0;
        return solvedOps != null ? solvedOps : (fixed ? configuredCount : 0.0);
    }

    public static double craftsPerSecond(
            final double machines, final double durationTicks, final int throughputFactor, final boolean power) {
        final double dur = Math.max(1.0, durationTicks);
        final int tf = power ? 1 : Math.max(1, throughputFactor);
        return machines * 20.0 / dur * tf;
    }

    public static double euIn(final long euPerTick, final double machines) {
        return euPerTick > 0 && machines > 0 ? euPerTick * machines : 0.0;
    }

    public static double euOut(final long genEuPerTick, final double powerMadePerMachine, final double machines) {
        if (machines <= 0) return 0.0;
        double out = 0.0;
        if (genEuPerTick > 0) out += genEuPerTick * machines;
        if (powerMadePerMachine > 0) out += powerMadePerMachine * machines;
        return out;
    }
}
