/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/UndoHistories.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class UndoHistories {

    private final Map<UUID, UndoHistory> bySlot = new HashMap<>();

    public UndoHistory of(final Graph graph) {
        return bySlot.computeIfAbsent(graph.slot(), k -> new UndoHistory());
    }

    public void forget(final Graph graph) {
        bySlot.remove(graph.slot());
    }

    public void retainOnly(final Collection<Graph> live) {
        final Set<UUID> keep = new HashSet<>();
        for (final Graph graph : live) {
            keep.add(graph.slot());
        }
        bySlot.keySet().retainAll(keep);
    }
}
