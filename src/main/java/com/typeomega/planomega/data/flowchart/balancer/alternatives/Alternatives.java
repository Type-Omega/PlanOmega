/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/balancer/alternatives/Alternatives.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart.balancer.alternatives;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.typeomega.planomega.data.flowchart.balancer.ChoiceKey;
import com.typeomega.planomega.data.flowchart.balancer.Note;

/**
 * Every answer worth showing for one chart, default first. {@code complete} is false when the
 * search stopped on its budget or its swap cap rather than on exhaustion, so the UI can say
 * "at least these" instead of claiming a list it never proved.
 */
public record Alternatives(@Nullable ChoiceKey chosen, List<Alternative> options, boolean complete, List<Note> notes) {}
