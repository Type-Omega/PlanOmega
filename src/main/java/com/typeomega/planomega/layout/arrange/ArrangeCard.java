/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/layout/arrange/ArrangeCard.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.layout.arrange;

/**
 * A card or drawer to place: its id, where its top-left stands today, its size, and whether it is storage (a drawer).
 * A storage whose every wire meets one other card rides that card as a satellite.
 */
public record ArrangeCard(String id, double x, double y, double width, double height, boolean storage) {}
