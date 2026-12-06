/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/UndoHistory.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import java.util.ArrayDeque;
import java.util.Deque;

public final class UndoHistory {

    private static final int MAX_DEPTH = 64;

    private final Deque<String> undoStack = new ArrayDeque<>();
    private final Deque<String> redoStack = new ArrayDeque<>();
    private final boolean off;

    public UndoHistory() {
        this(false);
    }

    private UndoHistory(final boolean off) {
        this.off = off;
    }

    private static final UndoHistory OFF = new UndoHistory(true);

    public static UndoHistory off() {
        return OFF;
    }

    public String beginEdit(final Graph graph) {
        return off ? "" : encodeNormalized(graph);
    }

    public boolean commitEdit(final String before, final Graph graph) {
        if (off) return before != null;
        if (before == null || before.equals(encodeNormalized(graph))) return false;
        undoStack.push(before);
        if (undoStack.size() > MAX_DEPTH) undoStack.removeLast();
        redoStack.clear();
        return true;
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public Graph undo(final Graph current) {
        redoStack.push(encodeNormalized(current));
        final Graph restored = Serializer.decode(undoStack.pop());
        restored.takeSlotOf(current);
        return restored;
    }

    public Graph redo(final Graph current) {
        undoStack.push(encodeNormalized(current));
        final Graph restored = Serializer.decode(redoStack.pop());
        restored.takeSlotOf(current);
        return restored;
    }

    private static String encodeNormalized(final Graph graph) {
        final float zoom = graph.getZoom();
        final float panX = graph.getPanX();
        final float panY = graph.getPanY();
        graph.setZoom(1f);
        graph.setPanX(0f);
        graph.setPanY(0f);
        try {
            return Serializer.encode(graph);
        } finally {
            graph.setZoom(zoom);
            graph.setPanX(panX);
            graph.setPanY(panY);
        }
    }
}
