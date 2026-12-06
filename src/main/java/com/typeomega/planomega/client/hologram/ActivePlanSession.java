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

    private ActivePlanSession() {}

    public static synchronized void update(final Graph graph, @Nullable final BalanceResult balance) {
        activeGraph = graph;
        activeBalance = balance;
    }

    public static synchronized void updateFromGraph(final Graph graph) {
        activeGraph = graph;
        activeBalance = null;
    }

    public static synchronized Graph getGraph() {
        if (activeGraph == null) {
            activeGraph = Plan.getActiveGraph();
            activeBalance = null;
        }
        return activeGraph;
    }

    public static synchronized BalanceResult getSolveResult() {
        final Graph graph = getGraph();
        if (activeBalance == null) {
            activeBalance = graph.balance();
        }
        return activeBalance;
    }
}
