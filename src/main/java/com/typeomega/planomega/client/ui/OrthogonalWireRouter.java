package com.typeomega.planomega.client.ui;

import com.typeomega.planomega.client.ui.CanvasGeometry.Vec2;
import com.typeomega.planomega.model.GroupNode;
import com.typeomega.planomega.model.PlanEdge;
import com.typeomega.planomega.model.PlanGraph;
import com.typeomega.planomega.model.PlanNode;
import com.typeomega.planomega.model.ProcessNode;
import com.typeomega.planomega.model.ResourcePort;
import com.typeomega.planomega.solver.OverclockCalculator;
import com.typeomega.planomega.solver.OverclockCalculator.OverclockSpec;
import com.typeomega.planomega.solver.SolveResult;
import com.typeomega.planomega.solver.SolveResult.NodeSolveStats;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Orthogonal wire router that routes around card bounding boxes, inserts schematic
 * jumper hops where wires cross, and detects source-supply deficits.
 */
public final class OrthogonalWireRouter {

    public static final double STUB = 16.0;
    public static final double OBSTACLE_PAD = 10.0;
    private static final double HOP_RADIUS = 5.0;
    private static final double HOP_OVERSHOOT = 4.0;
    private static final double EPS = 1e-4;

    private OrthogonalWireRouter() {
    }

    public record Rect(double x1, double y1, double x2, double y2) {
        public boolean intersectsSegment(Vec2 a, Vec2 b) {
            double minX = Math.min(a.x(), b.x());
            double maxX = Math.max(a.x(), b.x());
            double minY = Math.min(a.y(), b.y());
            double maxY = Math.max(a.y(), b.y());
            return maxX > x1 && minX < x2 && maxY > y1 && minY < y2;
        }
    }

    public record Segment(double x1, double y1, double x2, double y2) {
        public boolean isHorizontal() {
            return Math.abs(y1 - y2) < 0.5 && Math.abs(x1 - x2) > 1.0;
        }

        public boolean isVertical() {
            return Math.abs(x1 - x2) < 0.5 && Math.abs(y1 - y2) > 1.0;
        }
    }

    /**
     * Collects padded card bounding boxes for obstacle avoidance.
     */
    public static List<Rect> collectObstacles(PlanGraph graph) {
        List<Rect> rects = new ArrayList<>();
        for (PlanNode node : graph.nodes().values()) {
            if (node instanceof GroupNode g && !g.collapsed()) {
                continue;
            }
            if (graph.isHiddenByCollapsedGroup(node.id())) {
                continue;
            }
            double w = CanvasGeometry.visualWidth(node);
            double h = CanvasGeometry.visualHeight(node);
            rects.add(new Rect(
                    node.x() - OBSTACLE_PAD,
                    node.y() - OBSTACLE_PAD,
                    node.x() + w + OBSTACLE_PAD,
                    node.y() + h + OBSTACLE_PAD
            ));
        }
        return rects;
    }

    /**
     * Routes an orthogonal polyline from {@code start} (output port) to {@code end} (input port)
     * avoiding card obstacles where possible.
     */
    public static List<Vec2> route(Vec2 start, Vec2 end, List<Rect> obstacles) {
        Vec2 s1 = new Vec2(start.x() + STUB, start.y());
        Vec2 e1 = new Vec2(end.x() - STUB, end.y());

        if (e1.x() >= s1.x()) {
            double midX = (s1.x() + e1.x()) * 0.5;
            List<Vec2> direct = List.of(start, s1, new Vec2(midX, s1.y()), new Vec2(midX, e1.y()), e1, end);
            if (!hitsInnerObstacles(direct, obstacles)) {
                return simplify(direct);
            }
            // Try detouring above or below blocking obstacles between s1 and e1
            double minTop = Math.min(s1.y(), e1.y());
            double maxBot = Math.max(s1.y(), e1.y());
            for (Rect r : obstacles) {
                if (r.x2() > s1.x() && r.x1() < e1.x() && r.y2() > minTop && r.y1() < maxBot) {
                    minTop = Math.min(minTop, r.y1() - 8.0);
                    maxBot = Math.max(maxBot, r.y2() + 8.0);
                }
            }
            List<Vec2> above = List.of(start, s1, new Vec2(s1.x(), minTop), new Vec2(e1.x(), minTop), e1, end);
            List<Vec2> below = List.of(start, s1, new Vec2(s1.x(), maxBot), new Vec2(e1.x(), maxBot), e1, end);
            boolean aboveClear = !hitsInnerObstacles(above, obstacles);
            boolean belowClear = !hitsInnerObstacles(below, obstacles);
            if (aboveClear && belowClear) {
                return simplify(polylineLength(above) <= polylineLength(below) ? above : below);
            }
            if (aboveClear) {
                return simplify(above);
            }
            if (belowClear) {
                return simplify(below);
            }
            return simplify(direct);
        }

        // Backward or loop edge: route around via a horizontal lane above or below
        double minY = Math.min(start.y(), end.y()) - 40.0;
        double maxY = Math.max(start.y(), end.y()) + 40.0;
        for (Rect r : obstacles) {
            if (r.x2() > Math.min(s1.x(), e1.x()) - 4.0 && r.x1() < Math.max(s1.x(), e1.x()) + 4.0) {
                if (r.y1() < maxY && r.y2() > minY) {
                    minY = Math.min(minY, r.y1() - 10.0);
                    maxY = Math.max(maxY, r.y2() + 10.0);
                }
            }
        }
        List<Vec2> above = List.of(start, s1, new Vec2(s1.x(), minY), new Vec2(e1.x(), minY), e1, end);
        List<Vec2> below = List.of(start, s1, new Vec2(s1.x(), maxY), new Vec2(e1.x(), maxY), e1, end);
        return simplify(polylineLength(above) <= polylineLength(below) ? above : below);
    }

    /**
     * Inserts semicircular schematic jumper hops where {@code path} crosses any previously drawn
     * orthogonal {@code priorSegments}.
     */
    public static List<Vec2> applyHops(List<Vec2> path, List<Segment> priorSegments) {
        if (path.size() < 2 || priorSegments.isEmpty()) {
            return path;
        }
        List<Vec2> result = new ArrayList<>();
        result.add(path.get(0));

        for (int i = 0; i < path.size() - 1; i++) {
            Vec2 a = path.get(i);
            Vec2 b = path.get(i + 1);
            Segment seg = new Segment(a.x(), a.y(), b.x(), b.y());

            if (seg.isHorizontal()) {
                double y = a.y();
                double xMin = Math.min(a.x(), b.x());
                double xMax = Math.max(a.x(), b.x());
                List<Double> crossings = new ArrayList<>();
                for (Segment other : priorSegments) {
                    if (other.isVertical()) {
                        double ox = other.x1();
                        double oyMin = Math.min(other.y1(), other.y2());
                        double oyMax = Math.max(other.y1(), other.y2());
                        if (ox > xMin + HOP_RADIUS + HOP_OVERSHOOT && ox < xMax - HOP_RADIUS - HOP_OVERSHOOT
                                && y > oyMin + HOP_OVERSHOOT && y < oyMax - HOP_OVERSHOOT) {
                            crossings.add(ox);
                        }
                    }
                }
                if (!crossings.isEmpty()) {
                    boolean forward = b.x() >= a.x();
                    crossings.sort(forward ? Comparator.naturalOrder() : Comparator.reverseOrder());
                    for (double cx : crossings) {
                        double footX = forward ? cx - HOP_RADIUS : cx + HOP_RADIUS;
                        double landX = forward ? cx + HOP_RADIUS : cx - HOP_RADIUS;
                        result.add(new Vec2(footX, y));
                        int steps = 6;
                        for (int s = 1; s < steps; s++) {
                            double t = Math.PI * s / steps;
                            double hx = cx + (forward ? -Math.cos(t) : Math.cos(t)) * HOP_RADIUS;
                            double hy = y - Math.sin(t) * HOP_RADIUS;
                            result.add(new Vec2(hx, hy));
                        }
                        result.add(new Vec2(landX, y));
                    }
                }
            }
            result.add(b);
        }
        return result;
    }

    /**
     * Records all straight segments of a routed path for subsequent hop checks.
     */
    public static void recordSegments(List<Vec2> path, List<Segment> out) {
        for (int i = 0; i < path.size() - 1; i++) {
            Vec2 a = path.get(i);
            Vec2 b = path.get(i + 1);
            out.add(new Segment(a.x(), a.y(), b.x(), b.y()));
        }
    }

    /**
     * Returns true when the source node cannot supply what the target node demands on {@code edge}.
     */
    public static boolean isEdgeDeficit(
            PlanGraph graph,
            PlanEdge edge,
            @Nullable SolveResult solveResult
    ) {
        if (solveResult == null || solveResult.status() == SolveResult.Status.NO_TARGETS) {
            return false;
        }
        if (!solveResult.isSolved()) {
            return true;
        }
        PlanNode fromNode = graph.nodes().get(edge.fromNodeId());
        PlanNode toNode = graph.nodes().get(edge.toNodeId());
        if (!(fromNode instanceof ProcessNode src) || !(toNode instanceof ProcessNode dst)) {
            return false;
        }
        NodeSolveStats dstStats = solveResult.nodeStats().get(dst.id());
        if (dstStats == null || dstStats.craftsPerSecond() <= EPS) {
            return false;
        }
        Optional<ResourcePort> dstPortOpt = dst.findPort(edge.toPortId());
        if (dstPortOpt.isEmpty() || dstPortOpt.get().catalyst()) {
            return false;
        }
        OverclockSpec dstOc = OverclockCalculator.compute(dst);
        double requiredRate = OverclockCalculator.expectedAmountPerCraft(dstPortOpt.get(), dstOc.ocSteps())
                * dstStats.craftsPerSecond();
        if (requiredRate <= EPS) {
            return false;
        }

        // Check if incoming edges to this target port cover the target's required rate
        double incomingFlow = 0.0;
        for (PlanEdge e : graph.edges().values()) {
            if (e.toNodeId().equals(dst.id()) && e.toPortId().equals(edge.toPortId())) {
                incomingFlow += solveResult.edgeFlows().getOrDefault(e.id(), 0.0);
            }
        }
        if (incomingFlow + 1e-3 < requiredRate) {
            return true;
        }

        // Also check if source node is idle/zero while edge flow is expected
        NodeSolveStats srcStats = solveResult.nodeStats().get(src.id());
        double thisFlow = solveResult.edgeFlows().getOrDefault(edge.id(), 0.0);
        return (srcStats == null || srcStats.craftsPerSecond() <= EPS) && thisFlow <= EPS;
    }

    private static boolean hitsInnerObstacles(List<Vec2> pts, List<Rect> obstacles) {
        // Check middle segments (skipping the first/last stub attached to source/target cards)
        for (int i = 1; i < pts.size() - 2; i++) {
            Vec2 a = pts.get(i);
            Vec2 b = pts.get(i + 1);
            for (Rect r : obstacles) {
                if (r.intersectsSegment(a, b)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<Vec2> simplify(List<Vec2> pts) {
        if (pts.size() <= 2) {
            return pts;
        }
        List<Vec2> out = new ArrayList<>(pts.size());
        out.add(pts.get(0));
        for (int i = 1; i < pts.size() - 1; i++) {
            Vec2 prev = out.get(out.size() - 1);
            Vec2 curr = pts.get(i);
            Vec2 next = pts.get(i + 1);
            if (Math.hypot(curr.x() - prev.x(), curr.y() - prev.y()) < 0.5) {
                continue;
            }
            boolean colinearX = Math.abs(prev.x() - curr.x()) < 0.5 && Math.abs(curr.x() - next.x()) < 0.5;
            boolean colinearY = Math.abs(prev.y() - curr.y()) < 0.5 && Math.abs(curr.y() - next.y()) < 0.5;
            if (!colinearX && !colinearY) {
                out.add(curr);
            }
        }
        out.add(pts.get(pts.size() - 1));
        return out;
    }

    private static double polylineLength(List<Vec2> pts) {
        double len = 0.0;
        for (int i = 0; i < pts.size() - 1; i++) {
            len += Math.hypot(pts.get(i + 1).x() - pts.get(i).x(), pts.get(i + 1).y() - pts.get(i).y());
        }
        return len;
    }
}
