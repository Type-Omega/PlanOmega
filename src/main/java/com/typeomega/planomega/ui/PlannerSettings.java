/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/PlannerSettings.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui;

public final class PlannerSettings {

    private static float backgroundAlpha = 1.0f;
    private static boolean problemOutlines = true;
    private static boolean scrollChangesValues = true;
    private static boolean zoomedOutLod = true;
    private static float lodThreshold = 0.45f;
    private static boolean showMinimap = true;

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

    public static boolean scrollChangesValues() {
        return scrollChangesValues;
    }

    public static void setScrollChangesValues(final boolean enabled) {
        scrollChangesValues = enabled;
    }

    public static boolean zoomedOutLod() {
        return zoomedOutLod;
    }

    public static void setZoomedOutLod(final boolean enabled) {
        zoomedOutLod = enabled;
    }

    public static float lodThreshold() {
        return lodThreshold;
    }

    public static void setLodThreshold(final float threshold) {
        lodThreshold = Math.max(0.25f, Math.min(0.8f, threshold));
    }

    public static boolean showMinimap() {
        return showMinimap;
    }

    public static void setShowMinimap(final boolean enabled) {
        showMinimap = enabled;
    }
}
