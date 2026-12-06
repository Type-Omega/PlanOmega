/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/Note.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class Note extends GraphData {

    public static final int MIN_W = 100, MIN_H = 40;
    public static final int DEFAULT_W = 180, DEFAULT_H = 120;
    public static final int DEFAULT_FONT = 14, MIN_FONT = 8, MAX_FONT = 96, FONT_STEP = 2;
    public static final String DEFAULT_COLOR = "yellow";

    public static final String BOX = "box", ZONE = "zone", ARROW = "arrow", IMAGE = "image", TEXT = "text";
    public static final int DRAWING_MIN = 10;

    @NotNull
    private List<String> text = new ArrayList<>();
    private int width = DEFAULT_W;
    private int height = DEFAULT_H;
    private String color = DEFAULT_COLOR;
    private int fontSize = DEFAULT_FONT;
    @Nullable
    private String kind;
    @Nullable
    private String arrowDirection;
    @Nullable
    private List<int[]> points;
    @Nullable
    private String arrowHeads;
    private int arrowWidth;
    @Nullable
    private String imageUrl;
    @Nullable
    private String border;
    @Nullable
    private String borderColor, fillColor;
    @Nullable
    private String fill;
    @Nullable
    private String marks;
    @Nullable
    private UUID group;

    public Note() {
        super(UUID.randomUUID());
    }

    public Note(final UUID id) {
        super(id);
    }

    @Override
    public String getType() {
        return "note";
    }

    @NotNull
    public List<String> getText() {
        return text;
    }

    public void setText(@NotNull final List<String> text) {
        this.text = text;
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

    public String getColor() {
        return color;
    }

    public void setColor(final String color) {
        this.color = color;
    }

    public int getFontSize() {
        return fontSize;
    }

    public void setFontSize(final int fontSize) {
        this.fontSize = fontSize;
    }

    @Nullable
    public String getKind() {
        return kind;
    }

    public void setKind(@Nullable final String kind) {
        this.kind = kind;
    }

    @Nullable
    public String getArrowDirection() {
        return arrowDirection;
    }

    public void setArrowDirection(@Nullable final String arrowDirection) {
        this.arrowDirection = arrowDirection;
    }

    @Nullable
    public List<int[]> getPoints() {
        return points;
    }

    public void setPoints(@Nullable final List<int[]> points) {
        this.points = points;
    }

    @Nullable
    public String getArrowHeads() {
        return arrowHeads;
    }

    public void setArrowHeads(@Nullable final String arrowHeads) {
        this.arrowHeads = arrowHeads;
    }

    public int getArrowWidth() {
        return arrowWidth;
    }

    public void setArrowWidth(final int arrowWidth) {
        this.arrowWidth = arrowWidth;
    }

    @Nullable
    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(@Nullable final String imageUrl) {
        this.imageUrl = imageUrl;
    }

    @Nullable
    public String getBorder() {
        return border;
    }

    public void setBorder(@Nullable final String border) {
        this.border = border;
    }

    @Nullable
    public String getBorderColor() {
        return borderColor;
    }

    public void setBorderColor(@Nullable final String borderColor) {
        this.borderColor = borderColor;
    }

    @Nullable
    public String getFillColor() {
        return fillColor;
    }

    public void setFillColor(@Nullable final String fillColor) {
        this.fillColor = fillColor;
    }

    @Nullable
    public String getFill() {
        return fill;
    }

    public void setFill(@Nullable final String fill) {
        this.fill = fill;
    }

    @Nullable
    public String getMarks() {
        return marks;
    }

    public void setMarks(@Nullable final String marks) {
        this.marks = marks;
    }

    @Nullable
    public UUID getGroup() {
        return group;
    }

    public void setGroup(@Nullable final UUID group) {
        this.group = group;
    }

    public String kind() {
        return kind == null || kind.isEmpty() ? TEXT : kind;
    }

    public boolean isDrawing() {
        return !TEXT.equals(kind());
    }

    public boolean isHidden() {
        return IMAGE.equals(kind());
    }

    public int arrowThickness() {
        return arrowWidth <= 0 ? 2 : Math.min(8, arrowWidth);
    }

    public boolean bothHeads() {
        return "both".equals(arrowHeads);
    }

    public boolean isBackdrop() {
        final String k = kind();
        return BOX.equals(k) || ZONE.equals(k);
    }

    public String borderStyle() {
        return border == null || border.isEmpty() ? "solid" : border;
    }

    public String fillStyle() {
        return fill == null || fill.isEmpty() ? "tint" : fill;
    }

    public String marksStyle() {
        return marks == null || marks.isEmpty() ? "none" : marks;
    }

    public String joined() {
        return String.join("\n", text);
    }

    public void setJoined(final String joined) {
        text = new ArrayList<>(Arrays.asList((joined == null ? "" : joined).split("\n", -1)));
        if (text.size() == 1 && text.get(0).isEmpty()) text.clear();
    }

    public String colorTag() {
        return color == null || color.isEmpty() ? DEFAULT_COLOR : color;
    }

    public int fontSizeOrDefault() {
        return fontSize <= 0 ? DEFAULT_FONT : Math.max(MIN_FONT, Math.min(MAX_FONT, fontSize));
    }

    public Note copy() {
        final Note n = new Note();
        n.x = x;
        n.y = y;
        n.header = header;
        n.text = new ArrayList<>(text);
        n.width = width;
        n.height = height;
        n.color = color;
        n.fontSize = fontSize;
        n.kind = kind;
        n.arrowDirection = arrowDirection;
        n.arrowHeads = arrowHeads;
        n.arrowWidth = arrowWidth;
        if (points != null) {
            n.points = new ArrayList<>();
            for (final int[] p : points) n.points.add(p.clone());
        }
        n.imageUrl = imageUrl;
        n.border = border;
        n.borderColor = borderColor;
        n.fillColor = fillColor;
        n.fill = fill;
        n.marks = marks;
        return n;
    }
}
