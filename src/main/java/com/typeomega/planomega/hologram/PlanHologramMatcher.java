package com.typeomega.planomega.hologram;

import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.flowchart.Edge;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.Port;
import com.typeomega.planomega.data.flowchart.balancer.BalanceResult;
import com.typeomega.planomega.data.flowchart.balancer.Balancer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * Matching logic between in-world machines, PlanOmega graph {@link Node}s, planned rates, and inter-machine links.
 */
public final class PlanHologramMatcher {

    private PlanHologramMatcher() {}

    public record PortRate(String resourceKey, String displayName, double ratePerSecond) {}

    public record PlannedNodeRates(
            double craftsPerSecond,
            double machinesExact,
            int machinesCeil,
            List<PortRate> inputs,
            List<PortRate> outputs) {}

    public record PinnedLink(
            HologramPin fromPin,
            HologramPin toPin,
            String resourceKey,
            double ratePerSecond) {}

    public record ResolvedPin(Graph graph, Node node) {}

    @Nullable
    public static ResolvedPin resolvePin(
            final List<Graph> graphs, @Nullable final Graph fallbackGraph, final HologramPin pin) {
        if (pin == null) return null;
        if (pin.planId() != null && !pin.planId().isBlank()) {
            for (final Graph g : graphs) {
                if (pin.planId().equals(g.slot().toString())) {
                    final Node n = findNodeById(g, pin.nodeId());
                    if (n != null) return new ResolvedPin(g, n);
                }
            }
        }
        if (fallbackGraph != null) {
            final Node n = findNodeById(fallbackGraph, pin.nodeId());
            if (n != null) return new ResolvedPin(fallbackGraph, n);
        }
        for (final Graph g : graphs) {
            final Node n = findNodeById(g, pin.nodeId());
            if (n != null) return new ResolvedPin(g, n);
        }
        return null;
    }

    public static List<Node> findMatchingNodes(@Nullable final Graph graph, final Set<String> machineRecipeTypeIds) {
        if (graph == null || graph.nodes.isEmpty()) return List.of();
        final List<Node> all = new ArrayList<>();
        final List<Node> matched = new ArrayList<>();
        for (final Node n : graph.getNodes()) {
            all.add(n);
            if (!machineRecipeTypeIds.isEmpty() && machineRecipeTypeIds.contains(n.recipeTypeId)) {
                matched.add(n);
            }
        }
        return matched.isEmpty() ? all : matched;
    }

    @Nullable
    public static Node findNodeById(@Nullable final Graph graph, final String nodeId) {
        if (graph == null || nodeId == null) return null;
        try {
            return graph.nodes.get(UUID.fromString(nodeId));
        } catch (final IllegalArgumentException ignored) {
            return null;
        }
    }

    @Nullable
    public static PlannedNodeRates computePlannedRates(
            @Nullable final Graph graph, @Nullable final BalanceResult balance, final Node node) {
        if (graph == null || balance == null) return null;
        final Balancer.NodeBalance nb = balance.nodeBalances().get(node.id);
        final double machinesExact = nb != null ? nb.operations() : 0.0;
        final double dur = nb != null ? Math.max(1.0, nb.durationPerOp()) : Math.max(1.0, node.getRecipeDuration());
        final int throughputFactor = node.isPower()
                ? 1
                : Math.max(1, node.machineConfig.getInt(Settings.PARALLELS.key()));
        final double craftsPerSec = machinesExact * 20.0 / dur * throughputFactor;
        final List<PortRate> ins = new ArrayList<>();
        for (final Port<?> p : node.inputs) {
            ins.add(new PortRate(p.key(), p.getDisplayName(), craftsPerSec * p.amount() * p.getChance()));
        }
        final List<PortRate> outs = new ArrayList<>();
        for (final Port<?> p : node.outputs) {
            outs.add(new PortRate(p.key(), p.getDisplayName(), craftsPerSec * p.amount() * p.getChance()));
        }
        return new PlannedNodeRates(craftsPerSec, machinesExact, (int) Math.ceil(machinesExact), ins, outs);
    }

    public static List<PinnedLink> resolvePinnedLinks(
            @Nullable final Graph graph, @Nullable final BalanceResult balance, final Collection<HologramPin> pins) {
        if (graph == null || pins.isEmpty()) return List.of();
        final Map<String, HologramPin> byNodeId = new HashMap<>();
        for (final HologramPin pin : pins) {
            byNodeId.putIfAbsent(pin.nodeId(), pin);
        }
        final List<PinnedLink> result = new ArrayList<>();
        for (final Edge e : graph.getEdges()) {
            final HologramPin from = byNodeId.get(e.sourceNodeId.toString());
            final HologramPin to = byNodeId.get(e.targetNodeId.toString());
            if (from != null && to != null) {
                final Node src = graph.nodes.get(e.sourceNodeId);
                String rk = "";
                if (src != null && e.sourceOutputIndex >= 0 && e.sourceOutputIndex < src.outputs.size()) {
                    rk = src.outputs.get(e.sourceOutputIndex).key();
                }
                result.add(new PinnedLink(from, to, rk, 0.0));
            }
        }
        return result;
    }
}
