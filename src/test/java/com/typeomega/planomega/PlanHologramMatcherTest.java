package com.typeomega.planomega;

import com.typeomega.planomega.hologram.HologramPin;
import com.typeomega.planomega.hologram.HologramStatus;
import com.typeomega.planomega.hologram.HologramStatus.LiveComparison;
import com.typeomega.planomega.hologram.HologramStatus.LiveMachineState;
import com.typeomega.planomega.hologram.HologramStatus.MachinePhase;
import com.typeomega.planomega.hologram.PlanHologramMatcher;
import com.typeomega.planomega.hologram.PlanHologramMatcher.PinnedLink;
import com.typeomega.planomega.hologram.PlanHologramMatcher.PlannedNodeRates;
import com.typeomega.planomega.model.PlanEdge;
import com.typeomega.planomega.model.PlanGraph;
import com.typeomega.planomega.model.ProcessNode;
import com.typeomega.planomega.model.ProcessNode.NodeRole;
import com.typeomega.planomega.model.RecipeNode;
import com.typeomega.planomega.model.ResourceKey;
import com.typeomega.planomega.model.ResourcePort;
import com.typeomega.planomega.model.VirtualRecipeNode;
import com.typeomega.planomega.solver.SolveResult;
import com.typeomega.planomega.solver.SolveResult.NodeSolveStats;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlanHologramMatcherTest {

    private static RecipeNode maceratorNode() {
        return new RecipeNode(
                "n_mac", 0, 0, 210, 90, null,
                "gtceu:macerator/iron_ore", "gtceu:macerator", "gtceu:lv_macerator",
                "Macerate Iron Ore",
                List.of(ResourcePort.input("in_0", ResourceKey.item("minecraft:iron_ore"), 1)),
                List.of(ResourcePort.output("out_0", ResourceKey.item("gtceu:crushed_iron_ore"), 2)),
                8, 200, 1, null, 0, false, false, 1, null, null, null
        );
    }

    private static RecipeNode furnaceNode() {
        return new RecipeNode(
                "n_smelt", 250, 0, 210, 90, null,
                "gtceu:electric_blast_furnace/iron", "gtceu:electric_blast_furnace", "gtceu:electric_blast_furnace",
                "Smelt Crushed Iron",
                List.of(ResourcePort.input("in_0", ResourceKey.item("gtceu:crushed_iron_ore"), 1)),
                List.of(ResourcePort.output("out_0", ResourceKey.item("minecraft:iron_ingot"), 1)),
                120, 100, 2, null, 1800, false, false, 1, 2.0, "out_0", null
        );
    }

    @Test
    void matchesNodesByRecipeTypeAndExcludesExternalIo() {
        RecipeNode mac = maceratorNode();
        RecipeNode ebf = furnaceNode();
        VirtualRecipeNode source = new VirtualRecipeNode(
                "n_src", -200, 0, 180, 70, null,
                "virtual:source", "planomega:virtual", null, "Ore Source",
                List.of(), List.of(ResourcePort.output("out_0", ResourceKey.item("minecraft:iron_ore"), 1)),
                0, 20, 0, null, 0, false, false, null, null, null, NodeRole.SOURCE
        );

        PlanGraph graph = PlanGraph.empty("Iron Chain")
                .withNode(mac)
                .withNode(ebf)
                .withNode(source);

        List<ProcessNode> macMatches = PlanHologramMatcher.findMatchingNodes(graph, Set.of("GTCEU:MACERATOR"));
        assertEquals(1, macMatches.size());
        assertEquals("n_mac", macMatches.get(0).id());

        List<ProcessNode> allFallback = PlanHologramMatcher.findMatchingNodes(graph, Set.of());
        assertEquals(2, allFallback.size());
    }

    @Test
    void discoversExplicitAndImplicitLinksBetweenPinnedMachines() {
        RecipeNode mac = maceratorNode();
        RecipeNode ebf = furnaceNode();
        PlanEdge explicitEdge = new PlanEdge(
                "e_1", mac.id(), "out_0", ebf.id(), "in_0", ResourceKey.item("gtceu:crushed_iron_ore"), false
        );
        PlanGraph graph = PlanGraph.empty("Iron Chain")
                .withNode(mac)
                .withNode(ebf)
                .withEdge(explicitEdge);

        HologramPin macPin = new HologramPin("minecraft:overworld", 0, 64, 0, graph.id(), mac.id(), mac.title(), mac.recipeTypeId());
        HologramPin ebfPin = new HologramPin("minecraft:overworld", 4, 64, 0, graph.id(), ebf.id(), ebf.title(), ebf.recipeTypeId());

        SolveResult solveResult = new SolveResult(
                SolveResult.Status.OPTIMAL,
                Map.of(
                        mac.id(), new NodeSolveStats(mac.id(), 1.0, 10.0, 10, 8, 80, 80, 200, 1, 1),
                        ebf.id(), new NodeSolveStats(ebf.id(), 2.0, 10.0, 10, 120, 1200, 1200, 100, 1, 2)
                ),
                Map.of("e_1", 2.0),
                Map.of(),
                Map.of(),
                1280.0,
                0.0,
                20,
                null
        );

        PlannedNodeRates macRates = PlanHologramMatcher.computePlannedRates(mac, solveResult);
        assertEquals(10, macRates.machinesCeil());
        assertEquals(2.0, macRates.outputs().get(0).ratePerSecond(), 1e-6);

        List<PinnedLink> links = PlanHologramMatcher.findPinnedLinks(graph, List.of(macPin, ebfPin), solveResult);
        assertEquals(1, links.size());
        assertEquals(macPin, links.get(0).fromPin());
        assertEquals(ebfPin, links.get(0).toPin());
        assertEquals(2.0, links.get(0).ratePerSecond(), 1e-6);

        // Also works without an explicit edge via implicit output->input resource matching
        PlanGraph unlinkedGraph = PlanGraph.empty("Unlinked")
                .withNode(mac)
                .withNode(ebf);
        List<PinnedLink> implicitLinks = PlanHologramMatcher.findPinnedLinks(unlinkedGraph, List.of(macPin, ebfPin), solveResult);
        assertEquals(1, implicitLinks.size());
    }

    @Test
    void evaluatesLiveMachineStatusColorsAndSyncState() {
        RecipeNode mac = maceratorNode();

        LiveComparison matched = HologramStatus.evaluate(mac,
                new LiveMachineState(MachinePhase.WORKING, "gtceu:macerator/iron_ore", 100, 2));
        assertEquals(HologramStatus.State.MATCHED, matched.state());
        assertTrue(matched.rateSynced());
        assertNotNull(matched.liveCraftsPerSecond());
        assertEquals(0.4, matched.liveCraftsPerSecond(), 1e-6);

        LiveComparison mismatched = HologramStatus.evaluate(mac,
                new LiveMachineState(MachinePhase.WORKING, "gtceu:macerator/copper_ore", 100, 1));
        assertEquals(HologramStatus.State.MISMATCHED, mismatched.state());

        LiveComparison idle = HologramStatus.evaluate(mac,
                new LiveMachineState(MachinePhase.IDLE, "gtceu:macerator/iron_ore", 100, 1));
        assertEquals(HologramStatus.State.IDLE_OR_BLOCKED, idle.state());

        LiveComparison unsynced = HologramStatus.evaluate(mac, null);
        assertEquals(HologramStatus.State.IDLE_OR_BLOCKED, unsynced.state());
        assertFalse(unsynced.rateSynced());
    }
}
