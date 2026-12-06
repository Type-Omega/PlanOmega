/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/PlannerSettings.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui;

public final class PlannerSettings {

    private static float backgroundAlpha = 1.0f;
    private static boolean problemOutlines = true;

    private PlannerSettings() {}

    public static float backgroundAlpha() {
        return backgroundAlpha;
    }

    public static void setBackgroundAlpha(final float alpha) {
        backgroundAlpha = Math.max(0.25f, Math.min(1.0f, alpha));
    }

    public static boolean problemOutlines() {
        return problemOutlines;
    }

    public static void setProblemOutlines(final boolean enabled) {
        problemOutlines = enabled;
    }
}
