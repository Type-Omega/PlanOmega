/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/balancer/stages/PushStage.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart.balancer.stages;

import com.typeomega.planomega.data.flowchart.balancer.Outcome;
import com.typeomega.planomega.data.flowchart.balancer.SolveContext;
import com.typeomega.planomega.data.flowchart.balancer.Solver;
import com.typeomega.planomega.data.flowchart.balancer.Stage;
import com.typeomega.planomega.data.flowchart.balancer.UpTo;

/**
 * Between the trades and least flow (docs/design/up-to.md): every Up to card pushed as high as the plan lets it, fairly
 * ({@link UpTo#push}), then the drawer stages ({@link TradeStage#settleDrawers}). What the point is settled under, the
 * trades and the push's bands without the drawer stages, is kept for the read-out
 * ({@link SolveContext#committedTrades}). Hands the held trading on unchanged without Up to pools.
 */
public final class PushStage implements Stage<Solver.Trades, Solver.Trades> {

    @Override
    public String name() {
        return "up to push";
    }

    @Override
    public Outcome<Solver.Trades> run(final SolveContext ctx, final Solver.Trades held) {
        final Solver.Trades pushed = UpTo.push(ctx, held);
        ctx.committedTrades = pushed;
        return new Outcome.Continue<>(TradeStage.settleDrawers(ctx, pushed));
    }
}
