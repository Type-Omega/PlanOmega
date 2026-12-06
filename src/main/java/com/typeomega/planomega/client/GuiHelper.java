/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/client/GuiHelper.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.client;

import java.util.Locale;

/**
 * Shared formatting and rate helpers used by both the headless solver/model and the board UI.
 */
public final class GuiHelper {

    public static final int TICKS_PER_SECOND = 20;

    private GuiHelper() {}

    public static int zq(final float v, final float zoom) {
        return Math.round(v * zoom);
    }

    public static String formatCount(final double count) {
        final long rounded = Math.round(count);
        if (Math.abs(count - rounded) < 5e-3 && (rounded != 0 || count == 0)) {
            return String.valueOf(rounded);
        }
        return count > 0 && count < 0.01 ? trimTrailingZeros(String.format(Locale.ROOT, "%.5f", count))
                : String.format(Locale.ROOT, "%.2f", count);
    }

    public static String trimTrailingZeros(final String s) {
        if (s.indexOf('.') < 0 && s.indexOf(',') < 0) return s;
        int end = s.length();
        while (end > 0 && s.charAt(end - 1) == '0') {
            end--;
        }
        while (end > 0 && (s.charAt(end - 1) == '.' || s.charAt(end - 1) == ',')) {
            end--;
        }
        return s.substring(0, end);
    }

    // EN: SI-like k/M/G/T/P/E suffixes (G instead of B so billions are distinct from fluid buckets B).
    // PT: Sufixos k/M/G/T/P/E (G em vez de B para distinguir bilhões de baldes B de fluido).
    // ZH: 使用 k/M/G/T/P/E 后缀（用 G 而非 B 以免与流体桶 B 混淆）。
    public static String formatRate(final float rate) {
        if (rate >= 1e18f) return String.format(Locale.ROOT, "%.1fE", rate / 1e18f);
        if (rate >= 1e15f) return String.format(Locale.ROOT, "%.1fP", rate / 1e15f);
        if (rate >= 1e12f) return String.format(Locale.ROOT, "%.1fT", rate / 1e12f);
        if (rate >= 1e9f) return String.format(Locale.ROOT, "%.1fG", rate / 1e9f);
        if (rate >= 1e6f) return String.format(Locale.ROOT, "%.1fM", rate / 1e6f);
        if (rate >= 1000f) return String.format(Locale.ROOT, "%.1fk", rate / 1000f);
        if (rate >= 1f) return String.format(Locale.ROOT, "%.2f", rate);
        return trimTrailingZeros(String.format(Locale.ROOT, "%.5f", rate));
    }

    public static final class DoubleClickDetector {
        private long lastClickTime = 0;

        public boolean check() {
            final long now = System.currentTimeMillis();
            if (now - lastClickTime < 300) {
                lastClickTime = 0;
                return true;
            }
            lastClickTime = now;
            return false;
        }
    }
}
