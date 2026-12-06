/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/Waypoints.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

public final class Waypoints {

    public static final int CELL = 10, SITE_GRID = 20;

    private Waypoints() {}

    public static int onLine(final int v) {
        return Math.floorDiv(v, CELL) * CELL + CELL / 2;
    }

    public static List<int[]> clean(@Nullable final List<int[]> points) {
        if (points == null || points.isEmpty()) return List.of();
        final List<int[]> out = new ArrayList<>(points.size());
        for (final int[] p : points) {
            if (p != null && p.length >= 2) out.add(new int[] { p[0], p[1] });
        }
        return out.isEmpty() ? List.of() : Collections.unmodifiableList(out);
    }

    public static boolean same(final List<int[]> a, final List<int[]> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (!Arrays.equals(a.get(i), b.get(i))) return false;
        }
        return true;
    }

    public static List<int[]> shifted(final List<int[]> points, final int dx, final int dy) {
        if (points.isEmpty() || (dx == 0 && dy == 0)) return points;
        final List<int[]> out = new ArrayList<>(points.size());
        for (final int[] p : points) out.add(new int[] { p[0] + dx, p[1] + dy });
        return Collections.unmodifiableList(out);
    }

    public static List<int[]> inserted(final List<int[]> points, final int index, final int[] point) {
        final List<int[]> out = new ArrayList<>(points);
        out.add(Math.max(0, Math.min(out.size(), index)), new int[] { point[0], point[1] });
        return Collections.unmodifiableList(out);
    }

    public static List<int[]> moved(final List<int[]> points, final int index, final int[] point) {
        final List<int[]> out = new ArrayList<>(points);
        if (index >= 0 && index < out.size()) out.set(index, new int[] { point[0], point[1] });
        return Collections.unmodifiableList(out);
    }

    public static List<int[]> removed(final List<int[]> points, final int index) {
        final List<int[]> out = new ArrayList<>(points);
        if (index >= 0 && index < out.size()) out.remove(index);
        return out.isEmpty() ? List.of() : Collections.unmodifiableList(out);
    }

    public static void afterArrange(final Graph g, final Map<UUID, int[]> groupMoves) {
        for (final Edge e : g.getEdges()) {
            if (!e.waypoints.isEmpty()) {
                e.waypoints = arranged(g, groupMoves, e.sourceNodeId, e.targetNodeId, e.waypoints);
            }
        }
        for (final Drawer d : g.getDrawers()) {
            for (final Drawer.Held h : d.held()) {
                final List<int[]> stops = h.link().waypoints();
                if (!stops.isEmpty()) {
                    d.setWaypoints(h.link(), h.input(), arranged(g, groupMoves, d.getId(), h.link().nodeId(), stops));
                }
            }
        }
    }

    public static void dropAt(final Graph g, final Set<UUID> ids) {
        for (final Edge e : g.getEdges()) {
            if (ids.contains(e.sourceNodeId) || ids.contains(e.targetNodeId)) e.waypoints = List.of();
        }
        for (final Drawer d : g.getDrawers()) {
            for (final Drawer.Held h : d.held()) {
                if (h.link().waypoints().isEmpty()
                        || (!ids.contains(d.getId()) && !ids.contains(h.link().nodeId()))) {
                    continue;
                }
                d.setWaypoints(h.link(), h.input(), List.of());
            }
        }
    }

    private static List<int[]> arranged(
            final Graph g,
            final Map<UUID, int[]> groupMoves,
            final UUID a,
            final UUID b,
            final List<int[]> stops) {
        final List<UUID> upA = Groups.ancestors(g, a);
        final List<UUID> upB = Groups.ancestors(g, b);
        if (upA.isEmpty() || upB.isEmpty() || !upA.get(upA.size() - 1).equals(upB.get(upB.size() - 1))) {
            return List.of();
        }
        final int[] move = groupMoves.get(upA.get(upA.size() - 1));
        return move == null ? stops : shifted(stops, move[0], move[1]);
    }

    public static JsonArray toJson(final List<int[]> points) {
        final JsonArray out = new JsonArray();
        for (final int[] p : points) {
            final JsonArray xy = new JsonArray();
            xy.add(new JsonPrimitive(p[0]));
            xy.add(new JsonPrimitive(p[1]));
            out.add(xy);
        }
        return out;
    }

    public static List<int[]> fromJson(@Nullable final JsonElement saved) {
        return read(saved, false);
    }

    public static JsonArray toSite(final List<int[]> points) {
        final JsonArray out = new JsonArray();
        for (final int[] p : points) {
            final JsonObject xy = new JsonObject();
            xy.addProperty("x", toSite(p[0]));
            xy.addProperty("y", toSite(p[1]));
            out.add(xy);
        }
        return out;
    }

    public static int toSite(final int v) {
        return Math.round(v / (float) SITE_GRID) * SITE_GRID;
    }

    public static List<int[]> fromSite(@Nullable final JsonElement site) {
        return read(site, true);
    }

    private static List<int[]> read(@Nullable final JsonElement json, final boolean snap) {
        if (json == null || !json.isJsonArray()) return List.of();
        final List<int[]> out = new ArrayList<>();
        for (final JsonElement e : json.getAsJsonArray()) {
            final double[] xy = xy(e);
            if (xy == null) continue;
            final int x = (int) Math.round(xy[0]);
            final int y = (int) Math.round(xy[1]);
            out.add(snap ? new int[] { onLine(x), onLine(y) } : new int[] { x, y });
        }
        return out.isEmpty() ? List.of() : Collections.unmodifiableList(out);
    }

    @Nullable
    private static double[] xy(final JsonElement e) {
        try {
            final double x, y;
            if (e.isJsonObject()) {
                final JsonObject o = e.getAsJsonObject();
                if (!o.has("x") || !o.has("y")) return null;
                x = o.get("x").getAsDouble();
                y = o.get("y").getAsDouble();
            } else if (e.isJsonArray() && e.getAsJsonArray().size() >= 2) {
                x = e.getAsJsonArray().get(0).getAsDouble();
                y = e.getAsJsonArray().get(1).getAsDouble();
            } else {
                return null;
            }
            return Double.isFinite(x) && Double.isFinite(y) ? new double[] { x, y } : null;
        } catch (final RuntimeException ignored) {
            return null;
        }
    }
}
