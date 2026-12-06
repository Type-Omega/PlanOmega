/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/Config.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Runtime configuration values for the planner and balancer.
 */
public final class Config {

    public static boolean debugRouteDump = false;
    public static boolean hideMachineCountsSection = false;

    private static final String[] DEFAULT_FREE_INGREDIENTS = { "Water" };
    private static Set<String> freeIngredients = lowercased(DEFAULT_FREE_INGREDIENTS);

    public static boolean isFreeIngredient(final String displayName) {
        return freeIngredients.contains(displayName.trim().toLowerCase(Locale.ROOT));
    }

    public static void setFreeIngredients(final String... names) {
        freeIngredients = lowercased(names);
    }

    public static void resetFreeIngredients() {
        setFreeIngredients(DEFAULT_FREE_INGREDIENTS);
    }

    private static Set<String> lowercased(final String[] names) {
        final Set<String> set = new HashSet<>();
        for (final String name : names) {
            set.add(name.trim().toLowerCase(Locale.ROOT));
        }
        return set;
    }

    // EN: Clamp effort to [25, 200] percent so a bad config cannot freeze the solver thread for minutes.
    // PT: Limita o esforço a [25, 200] por cento para que uma config ruim não trave a thread do solver por minutos.
    // ZH: 将求解器努力度限制在 [25, 200]% 之间，防止错误配置导致求解线程长时间卡死。
    public static int solverEffortPercent = 100;
    public static final int SOLVER_EFFORT_MIN = 25;
    public static final int SOLVER_EFFORT_MAX = 200;

    public static int solverEffort() {
        return Math.max(SOLVER_EFFORT_MIN, Math.min(SOLVER_EFFORT_MAX, solverEffortPercent));
    }

    private Config() {}
}
