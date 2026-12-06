/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/Group.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

public class Group extends GraphData {

    public static final int GROUP_MIN_W = 300;
    public static final int GROUP_MIN_H = 200;

    private static final Random colorRandom = new Random(12345);

    private int width = GROUP_MIN_W;
    private int height = GROUP_MIN_H;
    private int color = getRandomColor();
    private boolean collapsed;
    private boolean clampNodes;
    private boolean coverChildren;
    @NotNull
    private final SortedMap<UUID, GraphData> children = new TreeMap<>();
    @NotNull
    private final Set<UUID> nodeIds = new HashSet<>();

    public Group() {
        super(UUID.randomUUID());
    }

    protected Group(final UUID id) {
        super(id);
        final Random byId = new Random(id.getMostSignificantBits() ^ id.getLeastSignificantBits());
        this.color = 0x7F000000
                | (int) (byId.nextFloat() * 255) << 16
                | (int) (byId.nextFloat() * 255) << 8
                | (int) (byId.nextFloat() * 255);
    }

    @Override
    public String getType() {
        return "group";
    }

    public int getWidth() {
        return width;
    }

    public void setWidth(final int width) {
        this.width = width;
    }

    public int getHeight() {
        return height;
    }

    public void setHeight(final int height) {
        this.height = height;
    }

    public int getColor() {
        return color;
    }

    public void setColor(final int color) {
        this.color = color;
    }

    public boolean isCollapsed() {
        return collapsed;
    }

    public void setCollapsed(final boolean collapsed) {
        this.collapsed = collapsed;
    }

    public boolean isClampNodes() {
        return clampNodes;
    }

    public void setClampNodes(final boolean clampNodes) {
        this.clampNodes = clampNodes;
    }

    public boolean isCoverChildren() {
        return coverChildren;
    }

    public void setCoverChildren(final boolean coverChildren) {
        this.coverChildren = coverChildren;
    }

    @NotNull
    public SortedMap<UUID, GraphData> getChildren() {
        return children;
    }

    @NotNull
    public Set<UUID> getNodeIds() {
        return nodeIds;
    }

    private int getRandomColor() {
        final int r = (int) (colorRandom.nextFloat() * 255);
        final int g = (int) (colorRandom.nextFloat() * 255);
        final int b = (int) (colorRandom.nextFloat() * 255);
        return 0x7F000000 | r << 16 | g << 8 | b;
    }
}
