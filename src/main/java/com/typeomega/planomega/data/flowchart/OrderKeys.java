/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/OrderKeys.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;

public final class OrderKeys {

    private static final String DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final int BASE = DIGITS.length();

    private OrderKeys() {}

    public static final String FIRST = between(null, null);

    public static boolean valid(@Nullable final String key) {
        return key != null && !key.isEmpty();
    }

    private static int digit(final String s, final int at) {
        if (at >= s.length()) return 0;
        final char c = s.charAt(at);
        final int found = DIGITS.indexOf(c);
        if (found >= 0) return found;
        return c < '0' ? 0 : BASE - 1;
    }

    private static String midpoint(final String low, @Nullable final String high) {
        final StringBuilder prefix = new StringBuilder();
        for (int at = 0;; at++) {
            final int lowDigit = digit(low, at);
            final int highDigit = high == null || at >= high.length() ? BASE : digit(high, at);
            if (lowDigit == highDigit) {
                prefix.append(DIGITS.charAt(lowDigit));
                continue;
            }
            final int middle = (lowDigit + highDigit) / 2;
            if (middle > lowDigit) return prefix.append(DIGITS.charAt(middle)).toString();
            return prefix.append(DIGITS.charAt(lowDigit))
                    .append(midpoint(at + 1 <= low.length() ? low.substring(at + 1) : "", null))
                    .toString();
        }
    }

    public static String between(@Nullable final String a, @Nullable final String b) {
        final String low = a == null ? "" : a;
        if (b != null && b.compareTo(low) > 0) return midpoint(low, b);
        return midpoint(low, null);
    }

    public static List<String> sequence(final int n) {
        final List<String> out = new ArrayList<>(n);
        String last = null;
        for (int i = 0; i < n; i++) {
            last = between(last, null);
            out.add(last);
        }
        return out;
    }

    public static int compare(final String orderA, final String idA, final String orderB, final String idB) {
        final int c = orderA.compareTo(orderB);
        return c != 0 ? c : idA.compareTo(idB);
    }

    public static <T> Comparator<T> byOrder(final Function<T, String> order, final Function<T, String> id) {
        return (x, y) -> compare(order.apply(x), id.apply(x), order.apply(y), id.apply(y));
    }
}
