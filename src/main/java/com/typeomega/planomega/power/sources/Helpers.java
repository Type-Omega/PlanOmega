/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/power/sources/Helpers.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.power.sources;

import com.typeomega.planomega.machines.web.Tiers;
import com.typeomega.planomega.power.PowerModel;
import com.typeomega.planomega.power.PowerModel.Flow;
import com.typeomega.planomega.power.PowerModel.Stat;
import com.typeomega.planomega.power.PowerSetting;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

/** Flow and stat builders and number formats for GTCEu power sources. */
public final class Helpers {

    public static Flow liters(final String name, final double perSecond) {
        return new Flow(name, perSecond, PowerModel.Unit.L);
    }

    public static Flow items(final String name, final double perSecond) {
        return new Flow(name, perSecond, PowerModel.Unit.ITEM);
    }

    public static Stat stat(final String label, final String value) {
        return new Stat(label, value);
    }

    public static String number(final double value) {
        if (Double.isNaN(value)) return "NaN";
        if (Double.isInfinite(value)) return value > 0 ? "∞" : "-∞";
        if (value == 0) return 1 / value < 0 ? "-0" : "0";
        final DecimalFormat format = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US));
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(new BigDecimal(Double.toString(value)));
    }

    public static String formatAmount(final double value) {
        if (!Double.isFinite(value)) return "-";
        if (Math.abs(value) >= 1_000_000_000) return number(value / 1_000_000_000) + "G";
        if (Math.abs(value) >= 1_000_000) return number(value / 1_000_000) + "M";
        return number(value);
    }

    public static String percent(final double value) {
        return number(value * 100) + "%";
    }

    public static double tierVoltage(final String tier) {
        return Tiers.maxEuT(tier);
    }

    public static List<PowerSetting.Option> basicGeneratorTiers() {
        return List.of(
                new PowerSetting.Option("LV", "LV (32 EU/t)"),
                new PowerSetting.Option("MV", "MV (128 EU/t)"),
                new PowerSetting.Option("HV", "HV (512 EU/t)"));
    }

    private Helpers() {}
}
