/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/GraphData.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import java.util.UUID;
import org.apache.commons.lang3.StringUtils;

public abstract class GraphData {

    protected final UUID id;
    protected int x;
    protected int y;
    protected String header;
    protected final String type = getType();

    protected GraphData(final UUID id) {
        this.id = id;
        this.header = StringUtils.capitalize(getType());
    }

    public UUID getId() {
        return id;
    }

    public int getX() {
        return x;
    }

    public void setX(final int x) {
        this.x = x;
    }

    public int getY() {
        return y;
    }

    public void setY(final int y) {
        this.y = y;
    }

    public String getHeader() {
        return header;
    }

    public void setHeader(final String header) {
        this.header = header;
    }

    public abstract String getType();
}
