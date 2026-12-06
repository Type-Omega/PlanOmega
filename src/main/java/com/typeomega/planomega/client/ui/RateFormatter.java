package com.typeomega.planomega.client.ui;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Compact rate and power formatting helpers matching GTNH Planner's display conventions.
 *
 * // EN: Compact number formatting (500, 5.93, 1.11k) and unit toggles (/s, /m, /hr, EU/t).
 * // PT: Formatação compacta de números (500, 5.93, 1.11k) e alternância de unidades (/s, /m, /hr, EU/t).
 * // ZH: 紧凑数字格式化（500、5.93、1.11k）与单位切换（/s、/m、/hr、EU/t）。
 */
public final class RateFormatter {

    public enum RateUnit {
        PER_SECOND(1.0, "/s"),
        PER_MINUTE(60.0, "/m"),
        PER_HOUR(3600.0, "/hr");

        public final double multiplier;
        public final String suffix;

        RateUnit(double multiplier, String suffix) {
            this.multiplier = multiplier;
            this.suffix = suffix;
        }

        public RateUnit next() {
            RateUnit[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    private static final DecimalFormat FMT_INT = new DecimalFormat("#", DecimalFormatSymbols.getInstance(Locale.ROOT));
    private static final DecimalFormat FMT_1 = new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT));
    private static final DecimalFormat FMT_2 = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));

    private RateFormatter() {
    }

    public static String compact(double value) {
        double abs = Math.abs(value);
        if (abs < 1e-6) {
            return "0";
        }
        String sign = value < 0 ? "-" : "";
        if (abs >= 1_000_000_000.0) {
            return sign + FMT_2.format(abs / 1_000_000_000.0) + "G";
        }
        if (abs >= 1_000_000.0) {
            return sign + FMT_2.format(abs / 1_000_000.0) + "M";
        }
        if (abs >= 1_000.0) {
            return sign + FMT_2.format(abs / 1_000.0) + "k";
        }
        if (abs >= 100.0 || Math.abs(abs - Math.round(abs)) < 0.005) {
            return sign + FMT_INT.format(Math.round(abs));
        }
        if (abs >= 10.0) {
            return sign + FMT_1.format(abs);
        }
        return sign + FMT_2.format(abs);
    }

    public static String unitSuffix(boolean fluid, RateUnit unit) {
        return fluid ? (" L" + unit.suffix) : unit.suffix;
    }

    public static String formatPower(double eut) {
        return compact(Math.abs(eut));
    }

    public static String formatCount(double count) {
        if (count < 1e-6) {
            return "×0";
        }
        return "×" + compact(count);
    }
}
