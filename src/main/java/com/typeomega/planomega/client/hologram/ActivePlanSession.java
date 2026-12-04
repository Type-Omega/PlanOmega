package com.typeomega.planomega.client.hologram;

import com.typeomega.planomega.client.storage.PlanStorage;
import com.typeomega.planomega.model.PlanGraph;
import com.typeomega.planomega.solver.ProductionSolver;
import com.typeomega.planomega.solver.SolveResult;
import org.jetbrains.annotations.Nullable;

/**
 * In-memory cache of the active {@link PlanGraph} and its latest {@link SolveResult}
 * so the in-world hologram does not re-read disk or re-solve every frame.
 */
public final class ActivePlanSession {

    private static @Nullable PlanGraph activeGraph;
    private static @Nullable SolveResult activeSolveResult;

    private ActivePlanSession() {
    }

    public static synchronized void update(PlanGraph graph, @Nullable SolveResult solveResult) {
        activeGraph = graph;
        activeSolveResult = solveResult;
    }

    public static synchronized void updateFromGraph(PlanGraph graph) {
        activeGraph = graph;
        activeSolveResult = null;
    }

    public static synchronized PlanGraph getGraph() {
        if (activeGraph == null) {
            activeGraph = PlanStorage.loadAutosaveOrDefault();
            activeSolveResult = null;
        }
        return activeGraph;
    }

    public static synchronized SolveResult getSolveResult() {
        PlanGraph graph = getGraph();
        if (activeSolveResult == null) {
            activeSolveResult = ProductionSolver.solve(graph);
        }
        return activeSolveResult;
    }
}
