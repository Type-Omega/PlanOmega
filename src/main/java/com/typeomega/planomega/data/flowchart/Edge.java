/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/Edge.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

public class Edge {

    @NotNull
    public final UUID id;
    @NotNull
    public final UUID sourceNodeId;
    @NotNull
    public final UUID targetNodeId;
    public int sourceOutputIndex;
    public int targetInputIndex;
    @NotNull
    public List<int[]> waypoints = List.of();

    public Edge(
            final UUID id,
            final UUID sourceNodeId,
            final UUID targetNodeId,
            final int sourceOutputIndex,
            final int targetInputIndex) {
        this.id = id;
        this.sourceNodeId = sourceNodeId;
        this.targetNodeId = targetNodeId;
        this.sourceOutputIndex = sourceOutputIndex;
        this.targetInputIndex = targetInputIndex;
    }
}
