/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/machines/web/Tiers.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.machines.web;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * GTCEu Modern voltage tiers (ULV to MAX) and tier lookup helpers.
 */
public final class Tiers {

    private Tiers() {}

    // EN: GTCEu Modern tier names (GTValues.VN) and voltages (GTValues.V): ULV(0) through MAX(14).
    // PT: Nomes dos tiers (GTValues.VN) e tensões (GTValues.V) do GTCEu Modern: ULV(0) até MAX(14).
    // ZH: GTCEu Modern 电压等级名称（GTValues.VN）与电压（GTValues.V）：ULV(0) 至 MAX(14)。
    // Source: com.gregtechceu.gtceu.api.GTValues#VN, #V
    public static final String[] NAMES = {
        "ULV", "LV", "MV", "HV", "EV", "IV", "LuV", "ZPM", "UV", "UHV", "UEV", "UIV", "UXV", "OpV", "MAX"
    };

    public static final double[] MAX_EUT = {
        8, 32, 128, 512, 2048, 8192, 32768, 131072, 524288, 2097152, 8388608, 33554432, 134217728, 536870912, 2147483647d
    };

    public static String forEuT(final double euT) {
        if (!Double.isFinite(euT) || euT <= 0) return "ULV";
        final double abs = Math.abs(euT);
        for (int i = 0; i < NAMES.length; i++) {
            if (abs <= MAX_EUT[i]) return NAMES[i];
        }
        return "MAX";
    }

    public static String withinEuT(final double euT) {
        if (!Double.isFinite(euT) || euT <= 0) return "ULV";
        String tier = "ULV";
        for (int i = 0; i < NAMES.length; i++) {
            if (MAX_EUT[i] <= euT) tier = NAMES[i];
        }
        return tier;
    }

    public static int index(@Nullable final String tier) {
        if (tier == null) return 0;
        for (int i = 0; i < NAMES.length; i++) {
            if (NAMES[i].equals(tier)) return i;
        }
        return NAMES.length - 1;
    }

    public static boolean isName(@Nullable final String value) {
        for (final String n : NAMES) {
            if (n.equals(value)) return true;
        }
        return false;
    }

    public static double maxEuT(@Nullable final String tier) {
        for (int i = 0; i < NAMES.length; i++) {
            if (NAMES[i].equals(tier)) return MAX_EUT[i];
        }
        return Double.POSITIVE_INFINITY;
    }

    @Nullable
    public static String at(final int index) {
        return index >= 0 && index < NAMES.length ? NAMES[index] : null;
    }

    public static String resolve(@Nullable final String value, final String defaultTier) {
        if (isName(value)) return value;
        return defaultTier;
    }

    public static String recipeMinimum(final double eut, @Nullable final String minimumTier) {
        final String powerTier = forEuT(eut);
        final String declared = resolve(minimumTier, powerTier);
        return index(declared) >= index(powerTier) ? declared : powerTier;
    }

    public static List<String> available(@Nullable final List<String> availableTiers) {
        if (availableTiers == null) return List.of();
        final List<String> out = new ArrayList<>();
        for (final String n : NAMES) {
            if (availableTiers.contains(n)) out.add(n);
        }
        return out;
    }
}
