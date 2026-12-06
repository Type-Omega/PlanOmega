/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/MachineGroup.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class MachineGroup extends Group {

    public static final String TYPE = "machine_group";

    private int machineCapacity;
    private boolean pinned;
    private Boolean exact;
    private final List<UUID> sections = new ArrayList<>();

    public MachineGroup() {
        setHeader("Machine Group");
    }

    public MachineGroup(final UUID id) {
        super(id);
        setHeader("Machine Group");
    }

    @Override
    public String getType() {
        return TYPE;
    }

    public int getMachineCapacity() {
        return machineCapacity;
    }

    public void setMachineCapacity(final int machineCapacity) {
        this.machineCapacity = machineCapacity;
    }

    public boolean isPinned() {
        return pinned;
    }

    public void setPinned(final boolean pinned) {
        this.pinned = pinned;
        if (!pinned) exact = null;
    }

    public boolean isExact() {
        return pinned && Boolean.TRUE.equals(exact);
    }

    public void setExact(final boolean exact) {
        this.exact = exact ? Boolean.TRUE : null;
    }

    public List<UUID> getSections() {
        return sections;
    }

    public boolean isShared() {
        return sections.size() >= 2;
    }

    public void addSection(final UUID nodeId) {
        if (sections.contains(nodeId)) return;
        sections.add(nodeId);
        getNodeIds().add(nodeId);
    }

    public void removeSection(final UUID nodeId) {
        sections.remove(nodeId);
        getNodeIds().remove(nodeId);
    }
}
