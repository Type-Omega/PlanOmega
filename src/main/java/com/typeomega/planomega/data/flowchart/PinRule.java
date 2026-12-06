/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/PinRule.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

public enum PinRule {
    ANY("Any"),
    UP_TO("Up to"),
    EXACT("Exactly");

    public final String label;

    PinRule(final String label) {
        this.label = label;
    }

    public PinRule next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public static PinRule of(final Node node) {
        if (!node.isMachineCountFixed()) return ANY;
        if ("custom-rate".equals(node.powerSource)) return EXACT;
        return node.isMachineCountExact() ? EXACT : UP_TO;
    }

    public static PinRule of(final MachineGroup group) {
        if (!group.isPinned() || group.getMachineCapacity() <= 0) return ANY;
        return group.isExact() ? EXACT : UP_TO;
    }

    public static void set(final Node node, final PinRule rule) {
        node.setMachineCountFixed(rule != ANY);
        node.setMachineCountExact(rule == EXACT);
    }

    public static void set(final Node node, final PinRule rule, final double count) {
        if (rule == ANY || !(count > 0) || Double.isInfinite(count)) {
            set(node, ANY);
            return;
        }
        node.machineConfig.setMachineCount(machines(count));
        set(node, rule);
    }

    public static void set(final MachineGroup group, final PinRule rule) {
        group.setPinned(rule != ANY);
        group.setExact(rule == EXACT);
    }

    public static void set(final MachineGroup group, final PinRule rule, final double count) {
        if (rule == ANY || !(count > 0) || Double.isInfinite(count)) {
            set(group, ANY);
            group.setMachineCapacity(0);
            return;
        }
        group.setMachineCapacity(machines(count));
        set(group, rule);
    }

    private static int machines(final double count) {
        return (int) Math.max(1, Math.min(Integer.MAX_VALUE, Math.round(count)));
    }
}
