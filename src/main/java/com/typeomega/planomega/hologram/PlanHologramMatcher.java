package com.typeomega.planomega.hologram;

import com.typeomega.planomega.model.PlanEdge;
import com.typeomega.planomega.model.PlanGraph;
import com.typeomega.planomega.model.PlanNode;
import com.typeomega.planomega.model.ProcessNode;
import com.typeomega.planomega.model.ResourceKey;
import com.typeomega.planomega.model.ResourcePort;
import com.typeomega.planomega.solver.SolveResult;
import com.typeomega.planomega.solver.SolveResult.NodeSolveStats;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure-Java matching logic between in-world machines, PlanOmega graph nodes, planned rates, and inter-machine links.
 */
public final class PlanHologramMatcher {

    private PlanHologramMatcher() {
    }

    public record PortRate(
            ResourceKey resource,
            double ratePerSecond
    ) {
    }

    public record PlannedNodeRates(
            double craftsPerSecond,
            double machinesExact,
            int machinesCeil,
            List<PortRate> inputs,
            List<PortRate> outputs
    ) {
    }

    public record PinnedLink(
            HologramPin fromPin,
            HologramPin toPin,
            ResourceKey resource,
            double ratePerSecond
    ) {
    }

    /**
     * Returns all {@link ProcessNode}s in the plan whose recipe type matches any of the machine's supported types.
     * If {@code machineRecipeTypeIds} is empty, returns all non-external process nodes as a fallback.
     */
    public static List<ProcessNode> findMatchingNodes(@Nullable PlanGraph graph, Set<String> machineRecipeTypeIds) {
        if (graph == null || graph.nodes().isEmpty()) {
            return List.of();
        }
        Set<String> normalizedTypes = new HashSet<>();
        if (machineRecipeTypeIds != null) {
            for (String type : machineRecipeTypeIds) {
                if (type != null && !type.isBlank()) {
                    normalizedTypes.add(type.trim().toLowerCase(Locale.ROOT));
                }
            }
        }

        List<ProcessNode> matches = new ArrayList<>();
        for (PlanNode node : graph.nodes().values()) {
            if (!(node instanceof ProcessNode processNode)) {
                continue;
            }
            if (processNode.isExternalIo()) {
                continue;
            }
            if (normalizedTypes.isEmpty()) {
                matches.add(processNode);
                continue;
            }
            String nodeType = processNode.recipeTypeId().trim().toLowerCase(Locale.ROOT);
            if (normalizedTypes.contains(nodeType)) {
                matches.add(processNode);
            }
        }
        return matches;
    }

    /**
     * Computes planned crafts/s, expected machine count, and per-port item/fluid rates for a node.
     */
    public static PlannedNodeRates computePlannedRates(ProcessNode node, @Nullable SolveResult solveResult) {
        NodeSolveStats stats = solveResult != null ? solveResult.nodeStats().get(node.id()) : null;
        double craftsPerSecond;
        double machinesExact;
        int machinesCeil;
        if (stats != null && stats.craftsPerSecond() > 1e-9) {
            craftsPerSecond = stats.craftsPerSecond();
            machinesExact = stats.machinesExact();
            machinesCeil = Math.max(1, stats.machinesCeil());
        } else {
            // EN: Fall back to nominal 1-machine rate when no solver target drives this node yet.
            // PT: Usa a taxa nominal de 1 máquina quando nenhum alvo do solver dirige este nó ainda.
            // ZH: 当求解器尚未设定目标速率时，回退到单台机器的标称速率。
            craftsPerSecond = (20.0 / Math.max(1, node.durationTicks())) * Math.max(1, node.parallelCount());
            machinesExact = 1.0;
            machinesCeil = 1;
        }

        List<PortRate> inputs = new ArrayList<>(node.inputs().size());
        for (ResourcePort port : node.inputs()) {
            if (port.catalyst()) {
                continue;
            }
            inputs.add(new PortRate(port.resource(), craftsPerSecond * port.amount()));
        }

        List<PortRate> outputs = new ArrayList<>(node.outputs().size());
        for (ResourcePort port : node.outputs()) {
            outputs.add(new PortRate(port.resource(), craftsPerSecond * port.amount() * port.chance()));
        }

        return new PlannedNodeRates(craftsPerSecond, machinesExact, machinesCeil, inputs, outputs);
    }

    /**
     * Finds directed flow links between pinned machines whose plan nodes exchange a resource
     * (either via explicit {@link PlanEdge}s or matching output->input {@link ResourceKey}s).
     */
    public static List<PinnedLink> findPinnedLinks(
            @Nullable PlanGraph graph,
            Collection<HologramPin> pins,
            @Nullable SolveResult solveResult
    ) {
        if (graph == null || pins == null || pins.size() < 2) {
            return List.of();
        }

        Map<String, List<HologramPin>> pinsByNodeId = new HashMap<>();
        for (HologramPin pin : pins) {
            if (graph.node(pin.nodeId()).isPresent()) {
                pinsByNodeId.computeIfAbsent(pin.nodeId(), k -> new ArrayList<>()).add(pin);
            }
        }
        if (pinsByNodeId.isEmpty()) {
            return List.of();
        }

        List<PinnedLink> links = new ArrayList<>();
        Set<String> seenLinks = new HashSet<>();

        // 1. Explicit PlanEdges between pinned nodes
        for (PlanEdge edge : graph.edges().values()) {
            List<HologramPin> fromPins = pinsByNodeId.get(edge.fromNodeId());
            List<HologramPin> toPins = pinsByNodeId.get(edge.toNodeId());
            if (fromPins == null || toPins == null || edge.fromNodeId().equals(edge.toNodeId())) {
                continue;
            }
            double flowRate = solveResult != null ? solveResult.edgeFlows().getOrDefault(edge.id(), 0.0) : 0.0;
            for (HologramPin fromPin : fromPins) {
                for (HologramPin toPin : toPins) {
                    String dedupKey = fromPin.posKey() + "->" + toPin.posKey() + "|" + edge.resource().canonicalId();
                    if (seenLinks.add(dedupKey)) {
                        links.add(new PinnedLink(fromPin, toPin, edge.resource(), flowRate));
                    }
                }
            }
        }

        // 2. Implicit output->input resource matches between pinned nodes not already linked
        List<Map.Entry<String, List<HologramPin>>> entries = new ArrayList<>(pinsByNodeId.entrySet());
        for (Map.Entry<String, List<HologramPin>> fromEntry : entries) {
            if (!(graph.node(fromEntry.getKey()).orElse(null) instanceof ProcessNode fromNode)) {
                continue;
            }
            PlannedNodeRates fromRates = computePlannedRates(fromNode, solveResult);
            for (Map.Entry<String, List<HologramPin>> toEntry : entries) {
                if (fromEntry.getKey().equals(toEntry.getKey())) {
                    continue;
                }
                if (!(graph.node(toEntry.getKey()).orElse(null) instanceof ProcessNode toNode)) {
                    continue;
                }
                for (PortRate outRate : fromRates.outputs()) {
                    boolean matchesInput = false;
                    for (ResourcePort inPort : toNode.inputs()) {
                        if (!inPort.catalyst() && outRate.resource().isCompatibleWith(inPort.resource())) {
                            matchesInput = true;
                            break;
                        }
                    }
                    if (!matchesInput) {
                        continue;
                    }
                    for (HologramPin fromPin : fromEntry.getValue()) {
                        for (HologramPin toPin : toEntry.getValue()) {
                            String dedupKey = fromPin.posKey() + "->" + toPin.posKey() + "|" + outRate.resource().canonicalId();
                            if (seenLinks.add(dedupKey)) {
                                links.add(new PinnedLink(fromPin, toPin, outRate.resource(), outRate.ratePerSecond()));
                            }
                        }
                    }
                }
            }
        }

        return links;
    }
}
