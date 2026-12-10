/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/canvas/WireLayer.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui.canvas;

import com.typeomega.planomega.data.flowchart.Drawer;
import com.typeomega.planomega.data.flowchart.Edge;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.layout.WireRouter;
import com.typeomega.planomega.ui.BoardSession;
import com.typeomega.planomega.ui.card.CardLayout;
import com.typeomega.planomega.ui.drawer.DrawerPaint;
import com.typeomega.planomega.ui.theme.Hyb;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * Routes and draws all wires (edges and drawer links) with {@link WireRouter} orthogonal/45-deg paths,
 * arrowheads, hover highlight, and resource colours.
 */
public final class WireLayer {

    private final WireRouter router = new WireRouter();
    private long lastVersion = Long.MIN_VALUE;
    private Map<UUID, List<int[]>> routed = Collections.emptyMap();
    private final Map<UUID, Integer> wireColors = new HashMap<>();
    private final Set<UUID> edgeIds = new HashSet<>();
    @Nullable
    private UUID hoveredEdgeId;

    @Nullable
    public UUID hoveredEdgeId() {
        return hoveredEdgeId;
    }

    public void updateHover(final float wx, final float wy) {
        hoveredEdgeId = null;
        double bestDist = 6.0;
        for (final var entry : routed.entrySet()) {
            if (!edgeIds.contains(entry.getKey())) continue;
            final List<int[]> pts = entry.getValue();
            for (int i = 0; i < pts.size() - 1; i++) {
                final double d = distToSeg(wx, wy, pts.get(i)[0], pts.get(i)[1], pts.get(i + 1)[0], pts.get(i + 1)[1]);
                if (d < bestDist) {
                    bestDist = d;
                    hoveredEdgeId = entry.getKey();
                }
            }
        }
    }

    public void draw(final BoardSession session, final boolean dragging) {
        final Graph graph = session.graph();
        if (graph.version() != lastVersion) {
            lastVersion = graph.version();
            routed = routeAll(session, graph, dragging);
        }

        Hyb.beginBatch();
        for (final var entry : routed.entrySet()) {
            final boolean hovered = entry.getKey().equals(hoveredEdgeId);
            final int color = wireColors.getOrDefault(entry.getKey(), 0xFF78B6F4);
            final List<int[]> pts = entry.getValue();
            if (pts.size() < 2) continue;

            final float borderW = hovered ? 6.4f : 4.8f;
            final int borderC = hovered ? Hyb.GOLD : 0xE014171D;
            final float coreW = hovered ? 4.0f : 2.6f;

            for (int i = 0; i < pts.size() - 1; i++) {
                final int[] a = pts.get(i);
                final int[] b = pts.get(i + 1);
                drawSegment(a[0], a[1], b[0], b[1], borderW, borderC);
            }
            for (int i = 0; i < pts.size() - 1; i++) {
                final int[] a = pts.get(i);
                final int[] b = pts.get(i + 1);
                drawSegment(a[0], a[1], b[0], b[1], coreW, color);
            }
            final int[] lastA = pts.get(pts.size() - 2);
            final int[] lastB = pts.get(pts.size() - 1);
            drawArrowhead(lastB[0] - 4f, lastB[1], lastB[0] - lastA[0], lastB[1] - lastA[1], color);
            int bestIdx = 0;
            double bestLen = -1;
            for (int i = 0; i < pts.size() - 1; i++) {
                final double len = Math.hypot(pts.get(i + 1)[0] - pts.get(i)[0], pts.get(i + 1)[1] - pts.get(i)[1]);
                if (len > bestLen) {
                    bestLen = len;
                    bestIdx = i;
                }
            }
            if (bestLen > 60.0) {
                final int[] a = pts.get(bestIdx);
                final int[] b = pts.get(bestIdx + 1);
                drawArrowhead((a[0] + b[0]) / 2f, (a[1] + b[1]) / 2f, b[0] - a[0], b[1] - a[1], color);
            }
        }
        Hyb.endBatch();
    }

    private Map<UUID, List<int[]>> routeAll(final BoardSession session, final Graph graph, final boolean fast) {
        wireColors.clear();
        edgeIds.clear();
        final List<WireRouter.Box> boxes = new ArrayList<>();
        final Map<UUID, Integer> boxIndex = new HashMap<>();
        for (final Node n : graph.getNodes()) {
            final CardLayout l = session.cardLayout(n.id);
            final int h = l != null ? l.height : CardLayout.PICTURE_MIN;
            boxIndex.put(n.id, boxes.size());
            boxes.add(new WireRouter.Box(n.x, n.y, CardLayout.W, h));
        }
        for (final Drawer d : graph.getDrawers()) {
            boxIndex.put(d.getId(), boxes.size());
            boxes.add(new WireRouter.Box(d.getX(), d.getY(), DrawerPaint.W, DrawerPaint.H));
        }

        final List<WireRouter.Wire> wires = new ArrayList<>();
        for (final Edge e : graph.getEdges()) {
            final Integer fromIdx = boxIndex.get(e.sourceNodeId);
            final Integer toIdx = boxIndex.get(e.targetNodeId);
            if (fromIdx == null || toIdx == null) continue;
            final Node src = graph.nodes.get(e.sourceNodeId);
            int color = 0xFF78B6F4;
            if (src != null && e.sourceOutputIndex >= 0 && e.sourceOutputIndex < src.outputs.size()) {
                color = src.outputs.get(e.sourceOutputIndex).getArrowColor();
            }
            wireColors.put(e.id, color);
            edgeIds.add(e.id);
            wires.add(new WireRouter.Wire(e.id, fromIdx, toIdx, WireRouter.RIGHT, WireRouter.LEFT, 1.0, e.waypoints));
        }
        for (final Drawer d : graph.getDrawers()) {
            final Integer dIdx = boxIndex.get(d.getId());
            if (dIdx == null) continue;
            for (final Drawer.Held h : d.held()) {
                final Integer nIdx = boxIndex.get(h.link().nodeId());
                if (nIdx == null) continue;
                final UUID key = UUID.nameUUIDFromBytes((d.getId() + ">" + h.link()).getBytes());
                final Node n = graph.nodes.get(h.link().nodeId());
                int color = 0xFF5EE9B5;
                if (n != null) {
                    final var list = h.input() ? n.inputs : n.outputs;
                    if (h.link().portIndex() >= 0 && h.link().portIndex() < list.size()) {
                        color = list.get(h.link().portIndex()).getArrowColor();
                    }
                }
                wireColors.put(key, color);
                if (h.input()) {
                    wires.add(new WireRouter.Wire(key, dIdx, nIdx, WireRouter.RIGHT, WireRouter.LEFT, 1.0, h.link().waypoints()));
                } else {
                    wires.add(new WireRouter.Wire(key, nIdx, dIdx, WireRouter.RIGHT, WireRouter.LEFT, 1.0, h.link().waypoints()));
                }
            }
        }
        if (wires.isEmpty()) return Collections.emptyMap();
        return fast ? router.reroute(boxes, wires, List.of(), false) : router.route(boxes, wires);
    }

    private static void drawSegment(final float x1, final float y1, final float x2, final float y2, final float w, final int c) {
        final float dx = x2 - x1;
        final float dy = y2 - y1;
        final float len = (float) Math.hypot(dx, dy);
        if (len < 0.5f) return;
        final float nx = -dy / len * (w / 2f);
        final float ny = dx / len * (w / 2f);
        Hyb.triangle(x1 + nx, y1 + ny, x1 - nx, y1 - ny, x2 + nx, y2 + ny, c);
        Hyb.triangle(x1 - nx, y1 - ny, x2 - nx, y2 - ny, x2 + nx, y2 + ny, c);
    }

    private static void drawArrowhead(final float cx, final float cy, final float dx, final float dy, final int c) {
        final float len = (float) Math.hypot(dx, dy);
        if (len < 1f) return;
        final float ux = dx / len;
        final float uy = dy / len;
        final float px = -uy;
        final float py = ux;
        final float tipX = cx + ux * 5f;
        final float tipY = cy + uy * 5f;
        final float baseX = cx - ux * 4f;
        final float baseY = cy - uy * 4f;
        Hyb.triangle(tipX, tipY, baseX + px * 4f, baseY + py * 4f, baseX - px * 4f, baseY - py * 4f, c);
    }

    private static double distToSeg(final float px, final float py, final float x1, final float y1, final float x2, final float y2) {
        final float dx = x2 - x1;
        final float dy = y2 - y1;
        final float lenSq = dx * dx + dy * dy;
        if (lenSq < 1e-4f) return Math.hypot(px - x1, py - y1);
        final float t = Math.max(0f, Math.min(1f, ((px - x1) * dx + (py - y1) * dy) / lenSq));
        return Math.hypot(px - (x1 + t * dx), py - (y1 + t * dy));
    }
}
