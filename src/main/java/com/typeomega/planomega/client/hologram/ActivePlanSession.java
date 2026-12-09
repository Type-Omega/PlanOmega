package com.typeomega.planomega.client.hologram;

import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Plan;
import com.typeomega.planomega.data.flowchart.balancer.BalanceResult;
import org.jetbrains.annotations.Nullable;

/**
 * In-memory cache of the active {@link Graph} and its latest {@link BalanceResult}
 * so the in-world hologram does not re-read disk or re-solve every frame.
 */
public final class ActivePlanSession {

    private static @Nullable Graph activeGraph;
    private static @Nullable BalanceResult activeBalance;
    private static long cachedSolveVersion = Long.MIN_VALUE;

    private ActivePlanSession() {}

    public static synchronized void update(final Graph graph, @Nullable final BalanceResult balance) {
        activeGraph = graph;
        activeBalance = balance;
        cachedSolveVersion = balance != null ? graph.solveVersion() : Long.MIN_VALUE;
    }

    public static synchronized void updateFromGraph(final Graph graph) {
        activeGraph = graph;
        activeBalance = null;
        cachedSolveVersion = Long.MIN_VALUE;
    }

    public static synchronized Graph getGraph() {
        if (Plan.loaded() != null) {
            final Graph currentActive = Plan.getActiveGraph();
            if (activeGraph != currentActive) {
                activeGraph = currentActive;
                activeBalance = null;
                cachedSolveVersion = Long.MIN_VALUE;
            }
        } else if (activeGraph == null) {
            activeGraph = Plan.getActiveGraph();
            activeBalance = null;
            cachedSolveVersion = Long.MIN_VALUE;
        }
        return activeGraph;
    }

    public static synchronized BalanceResult getSolveResult() {
        final Graph graph = getGraph();
        if (activeBalance == null || cachedSolveVersion != graph.solveVersion()) {
            activeBalance = graph.balance();
            cachedSolveVersion = graph.solveVersion();
        }
        return activeBalance;
    }

    public static synchronized void clear() {
        activeGraph = null;
        activeBalance = null;
        cachedSolveVersion = Long.MIN_VALUE;
    }
}
