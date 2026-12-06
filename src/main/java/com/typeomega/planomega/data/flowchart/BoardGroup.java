/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/BoardGroup.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

public class BoardGroup {

    public static final int STRIP = 20;
    public static final int PAD = 10;
    public static final int MIN_W = 160;
    public static final int MIN_H = 80;

    private final UUID id;
    @Nullable
    private String ffId;
    private String name = "";
    @Nullable
    private String color;
    @Nullable
    private UUID parent;
    private int x, y, width = MIN_W, height = MIN_H;
    private boolean collapsed;
    @Nullable
    private String theme, pattern;

    public BoardGroup() {
        this(UUID.randomUUID());
    }

    public BoardGroup(final UUID id) {
        this.id = id;
    }

    public UUID getId() {
        return id;
    }

    @Nullable
    public String getFfId() {
        return ffId;
    }

    public void setFfId(@Nullable final String ffId) {
        this.ffId = ffId;
    }

    public String getName() {
        return name;
    }

    public void setName(final String name) {
        this.name = name;
    }

    @Nullable
    public String getColor() {
        return color;
    }

    public void setColor(@Nullable final String color) {
        this.color = color;
    }

    @Nullable
    public UUID getParent() {
        return parent;
    }

    public void setParent(@Nullable final UUID parent) {
        this.parent = parent;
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

    public boolean isCollapsed() {
        return collapsed;
    }

    public void setCollapsed(final boolean collapsed) {
        this.collapsed = collapsed;
    }

    @Nullable
    public String getTheme() {
        return theme;
    }

    public void setTheme(@Nullable final String theme) {
        this.theme = theme;
    }

    @Nullable
    public String getPattern() {
        return pattern;
    }

    public void setPattern(@Nullable final String pattern) {
        this.pattern = pattern;
    }

    public String webId() {
        return ffId != null && !ffId.isEmpty() ? ffId : "pocket-" + id;
    }

    public String colorTag() {
        if (color != null && !color.isEmpty()) return color;
        return themeColor(theme != null && !theme.isEmpty() ? theme : paperForId(webId()));
    }

    public static final List<String> PAPERS =
            List.of("slate", "blueprint", "chalkboard", "graphite", "gunmetal", "midnight", "charcoal", "void");

    public static String paperForId(final String id) {
        return PAPERS.get(Math.abs(id.hashCode()) % PAPERS.size());
    }

    public static String themeColor(final String theme) {
        return switch (theme) {
            case "blueprint" -> "azure";
            case "chalkboard" -> "green";
            case "graphite" -> "brown";
            case "gunmetal" -> "light_gray";
            case "midnight" -> "blue";
            case "charcoal" -> "onyx";
            case "void" -> "black";
            case "parchment" -> "amber";
            case "paper" -> "white";
            default -> "steel";
        };
    }

    public static final List<String> NEW_COLORS = List.of(
            "light_blue",
            "lime",
            "orange",
            "magenta",
            "yellow",
            "cyan",
            "pink",
            "purple",
            "scarlet",
            "emerald",
            "azure",
            "amber");

    public static String newColor(final Collection<String> worn) {
        for (final String c : NEW_COLORS) {
            if (!worn.contains(c)) return c;
        }
        return NEW_COLORS.get(0);
    }

    public BoardGroup copy() {
        final BoardGroup g = new BoardGroup();
        g.name = name;
        g.color = colorTag();
        g.parent = parent;
        g.x = x;
        g.y = y;
        g.width = width;
        g.height = height;
        g.collapsed = collapsed;
        g.theme = theme;
        g.pattern = pattern;
        return g;
    }
}
