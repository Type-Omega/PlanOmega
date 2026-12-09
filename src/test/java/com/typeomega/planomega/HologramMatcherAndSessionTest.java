package com.typeomega.planomega;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.typeomega.planomega.client.hologram.ActivePlanSession;
import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.balancer.BalanceResult;
import com.typeomega.planomega.data.flowchart.balancer.Balancer;
import com.typeomega.planomega.data.flowchart.balancer.DrawerReadout;
import com.typeomega.planomega.harness.GtnhFlowLoader;
import com.typeomega.planomega.hologram.HologramPin;
import com.typeomega.planomega.hologram.HologramStatus;
import com.typeomega.planomega.hologram.PlanHologramMatcher;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HologramMatcherAndSessionTest {

    @BeforeAll
    static void initProfiles() {
        GtnhFlowLoader.ensureDefaultMachineProfile();
    }

    @AfterEach
    void cleanup() {
        ActivePlanSession.clear();
    }

    @Test
    void resolvePinFindsNodeAcrossMultiplePlansAndFallsBackForLegacyPin() {
        final Graph g1 = new Graph("Plan A");
        final Graph g2 = new Graph("Plan B");
        final Node n2 = new Node(UUID.randomUUID(), 0, 0);
        n2.machineName = "EBF";
        g2.addNode(n2);

        final HologramPin exactPin = new HologramPin(
                "minecraft:overworld", 10, 64, 10, g2.slot().toString(), n2.id.toString(), "EBF", "gtceu:ebf");
        final PlanHologramMatcher.ResolvedPin resolved =
                PlanHologramMatcher.resolvePin(List.of(g1, g2), g1, exactPin);
        assertNotNull(resolved);
        assertSame(g2, resolved.graph());
        assertSame(n2, resolved.node());

        final HologramPin legacyPin = new HologramPin(
                "minecraft:overworld", 10, 64, 10, "unknown-slot", n2.id.toString(), "EBF", "gtceu:ebf");
        final PlanHologramMatcher.ResolvedPin fallback =
                PlanHologramMatcher.resolvePin(List.of(g1, g2), g1, legacyPin);
        assertNotNull(fallback);
        assertSame(g2, fallback.graph());
        assertSame(n2, fallback.node());
    }

    @Test
    void computePlannedRatesScalesByParallelsAndHandlesNullBalance() {
        final Graph g = new Graph("Parallel Test");
        final Node n = new Node(UUID.randomUUID(), 0, 0);
        n.machineConfig.settings.put(Settings.PARALLELS.key(), 4);
        g.addNode(n);

        assertNull(PlanHologramMatcher.computePlannedRates(g, null, n));

        final BalanceResult balance = new BalanceResult.Fallback(
                Map.of(n.id, new Balancer.NodeBalance(2.0, 40.0, 0L, 20.0, Map.of(), Map.of())),
                Map.of(),
                2.0,
                20,
                List.of(),
                DrawerReadout.NONE);

        final PlanHologramMatcher.PlannedNodeRates rates =
                PlanHologramMatcher.computePlannedRates(g, balance, n);
        assertNotNull(rates);
        // 2 machines * (20 / 20s) * 4 parallels = 8.0 crafts/s
        assertEquals(8.0, rates.craftsPerSecond(), 1e-6);
        assertEquals(2, rates.machinesCeil());
    }

    @Test
    void activePlanSessionTracksGraphUpdatesAndClear() {
        final Graph g = new Graph("Live");
        final BalanceResult initial = new BalanceResult.Fallback(
                Map.of(), Map.of(), 0.0, 0, List.of(), DrawerReadout.NONE);
        ActivePlanSession.update(g, initial);
        assertSame(g, ActivePlanSession.getGraph());
        assertSame(initial, ActivePlanSession.getSolveResult());

        // Touching the graph bumps solveVersion, invalidating the cached balance
        g.touch();
        ActivePlanSession.clear();
    }

    @Test
    void hologramStatusDistinguishesMatchedMismatchedAndIdle() {
        final Node n = new Node(UUID.randomUUID(), 0, 0);
        n.recipeId = "gtceu:macerator/iron";

        final var matched = HologramStatus.evaluate(n, new HologramStatus.LiveMachineState(
                HologramStatus.MachinePhase.WORKING, "gtceu:macerator/iron", 40, 2));
        assertEquals(HologramStatus.State.MATCHED, matched.state());
        assertTrue(matched.rateSynced());
        assertEquals(1.0, matched.liveCraftsPerSecond(), 1e-6);

        final var mismatched = HologramStatus.evaluate(n, new HologramStatus.LiveMachineState(
                HologramStatus.MachinePhase.WORKING, "gtceu:macerator/copper", 40, 1));
        assertEquals(HologramStatus.State.MISMATCHED, mismatched.state());
        assertFalse(mismatched.rateSynced());

        final var idle = HologramStatus.evaluate(n, new HologramStatus.LiveMachineState(
                HologramStatus.MachinePhase.IDLE, null, 0, 1));
        assertEquals(HologramStatus.State.IDLE_OR_BLOCKED, idle.state());
        assertFalse(idle.rateSynced());
    }
}
