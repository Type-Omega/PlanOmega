package com.typeomega.planomega.data.flowchart;

import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.integration.gtna.SteamMachineConfig;
import com.typeomega.planomega.machines.web.Tiers;
import com.typeomega.planomega.ui.card.CardFace;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * Pure-Java graph and node editing operations (wiring, pin rules, tiers, amps, deletion).
 */
public final class GraphActions {

    private static final int[] AMP_STEPS = { 1, 2, 4, 16, 64 };

    private GraphActions() {}

    public static void deleteNode(final Graph graph, final UUID nodeId) {
        graph.removeNode(nodeId);
        graph.removeDrawerAndHeal(nodeId);
        graph.notes.remove(nodeId);
    }

    public static void deleteEdge(final Graph graph, final UUID edgeId) {
        graph.edges.remove(edgeId);
        graph.touch();
    }

    @Nullable
    public static Node cloneNode(
            final Graph graph, final UUID nodeId, @Nullable final com.typeomega.planomega.data.RecipeRef resolvedRef) {
        final Node src = graph.nodes.get(nodeId);
        if (src == null) return null;
        final com.typeomega.planomega.data.RecipeRef ref = resolvedRef != null
                ? resolvedRef
                : new com.typeomega.planomega.data.RecipeRef(src.recipeId, src.recipeTypeId, src.machineName);
        final Node copy = src.isPower()
                ? Node.power(src.powerSource, src.powerSettings, src.x + 36, src.y + 36)
                : new Node(ref, src.x + 36, src.y + 36);
        copy.machineConfig.settings.putAll(src.machineConfig.settings);
        copy.refresh();
        graph.addNode(copy);
        return copy;
    }

    @Nullable
    public static Node replaceRecipe(final Graph graph, final UUID nodeId, final com.typeomega.planomega.data.RecipeRef newRef) {
        final Node old = graph.nodes.get(nodeId);
        if (old == null) return null;
        final int ox = old.x;
        final int oy = old.y;
        deleteNode(graph, nodeId);
        final Node created = new Node(newRef, ox, oy);
        graph.addNode(created);
        autoConnectNode(graph, created.id);
        return created;
    }

    public static Drawer addProductDrawerFromPort(
            final Graph graph,
            final UUID sourceNodeId,
            final int portIdx,
            final String resourceKey,
            final int x,
            final int y) {
        final Drawer d = new Drawer(Drawer.Kind.PRODUCT, resourceKey != null ? resourceKey : "");
        d.setX(x);
        d.setY(y);
        d.addPort(new Drawer.Link(sourceNodeId, portIdx), false);
        graph.addDrawer(d);
        return d;
    }

    public static void cyclePinRule(final Node n, final double solvedMachines) {
        final PinRule cur = PinRule.of(n);
        final PinRule next = cur.next();
        if (next == PinRule.ANY) {
            PinRule.set(n, PinRule.ANY);
        } else {
            final double set = cur == PinRule.ANY ? 0 : n.machineConfig.getMachineCount();
            final double count = CardFace.ruleCount(set, solvedMachines);
            PinRule.set(n, next, count);
        }
        n.refresh();
    }

    public static void stepMachineCount(final Node n, final double solvedMachines, final int dir) {
        final PinRule cur = PinRule.of(n);
        final double set = cur == PinRule.ANY ? 0 : n.machineConfig.getMachineCount();
        final Long nextCount = CardFace.wheel(cur, set, solvedMachines, dir);
        if (nextCount == null) {
            PinRule.set(n, PinRule.ANY);
        } else {
            final PinRule nextRule = CardFace.ruleForCount(cur, "custom-rate".equals(n.powerSource));
            PinRule.set(n, nextRule, nextCount);
        }
        n.refresh();
    }

    public static void setMachineCount(final Node n, final PinRule rule, final double count) {
        PinRule.set(n, rule, count);
        n.refresh();
    }

    public static void setPortTargetRate(
            final Node n, final int portIndex, final boolean output, final double ratePerSecond) {
        final var map = output ? n.targetOutputRates : n.targetInputRates;
        if (Double.isFinite(ratePerSecond) && ratePerSecond > 0) {
            map.put(portIndex, ratePerSecond);
        } else {
            map.remove(portIndex);
        }
    }

    public static void togglePortTarget(
            final Node n, final int portIndex, final boolean output, final double currentPerSecond) {
        final var map = output ? n.targetOutputRates : n.targetInputRates;
        if (map.containsKey(portIndex)) {
            map.remove(portIndex);
        } else {
            map.put(portIndex, currentPerSecond > 0 ? currentPerSecond : 1.0);
        }
    }

    public static double parsePositiveDouble(final String text) {
        if (text == null || text.isBlank()) return -1.0;
        try {
            final double val = Double.parseDouble(text.trim().replace(',', '.'));
            return Double.isFinite(val) && val > 0 ? val : -1.0;
        } catch (final NumberFormatException ignored) {
            return -1.0;
        }
    }

    public static void stepTier(final Node n, final String currentTier, final int dir) {
        final int idx = Math.max(0, Math.min(Tiers.NAMES.length - 1, Tiers.index(currentTier) + dir));
        // EN: Stepping voltage tier exits GTNA Large Steam mode so electric overclock resumes cleanly.
        // PT: Alterar o tier de tensão sai do modo GTNA Large Steam para que o overclock elétrico volte a atuar.
        // ZH: 切换电压等级时退出 GTNA 大型蒸汽模式，以便电力超频正常恢复。
        SteamMachineConfig.clear(n.machineConfig.settings);
        n.machineConfig.setString(Settings.VOLTAGE.key(), Tiers.NAMES[idx]);
    }

    public static void stepAmps(final Node n, final int dir) {
        final int cur = Math.max(1, n.machineConfig.getInt(Settings.AMP.key()));
        int idx = 0;
        for (int i = 0; i < AMP_STEPS.length; i++) {
            if (AMP_STEPS[i] >= cur) {
                idx = i;
                break;
            }
            idx = i;
        }
        final int nextIdx = Math.max(0, Math.min(AMP_STEPS.length - 1, idx + dir));
        n.machineConfig.setInt(Settings.AMP.key(), AMP_STEPS[nextIdx]);
    }

    public static void addAndWireFromPort(
            final Graph g,
            final Node newNode,
            @Nullable final UUID anchorNodeId,
            final int anchorPortIndex,
            final boolean anchorIsOutput) {
        g.addNode(newNode);
        if (anchorNodeId == null || anchorPortIndex < 0) return;
        final Node anchor = g.nodes.get(anchorNodeId);
        if (anchor == null) return;
        if (anchorIsOutput && anchorPortIndex < anchor.outputs.size()) {
            final Port<?> out = anchor.outputs.get(anchorPortIndex);
            for (int i = 0; i < newNode.inputs.size(); i++) {
                if (out.canConnect(newNode.inputs.get(i))) {
                    connectPorts(g, anchor.id, anchorPortIndex, newNode.id, i);
                    return;
                }
            }
        } else if (!anchorIsOutput && anchorPortIndex < anchor.inputs.size()) {
            final Port<?> in = anchor.inputs.get(anchorPortIndex);
            for (int i = 0; i < newNode.outputs.size(); i++) {
                if (newNode.outputs.get(i).canConnect(in)) {
                    connectPorts(g, newNode.id, i, anchor.id, anchorPortIndex);
                    return;
                }
            }
        }
    }

    public static boolean connectPorts(
            final Graph g,
            final UUID srcNodeId,
            final int srcOutIdx,
            final UUID dstNodeId,
            final int dstInIdx) {
        if (srcNodeId == null || dstNodeId == null || srcNodeId.equals(dstNodeId)) return false;
        final Node src = g.nodes.get(srcNodeId);
        final Node dst = g.nodes.get(dstNodeId);
        if (src == null || dst == null) return false;
        if (srcOutIdx < 0 || srcOutIdx >= src.outputs.size()) return false;
        if (dstInIdx < 0 || dstInIdx >= dst.inputs.size()) return false;

        final Port<?> out = src.outputs.get(srcOutIdx);
        final Port<?> in = dst.inputs.get(dstInIdx);
        if (!out.canConnect(in)) return false;

        for (final Edge e : g.getEdges()) {
            if (e.sourceNodeId.equals(srcNodeId)
                    && e.sourceOutputIndex == srcOutIdx
                    && e.targetNodeId.equals(dstNodeId)
                    && e.targetInputIndex == dstInIdx) {
                g.removeEdge(e.id);
                return true;
            }
        }
        g.addEdge(new Edge(UUID.randomUUID(), srcNodeId, dstNodeId, srcOutIdx, dstInIdx));
        return true;
    }

    public static boolean disconnectPort(final Graph g, final UUID nodeId, final int portIdx, final boolean output) {
        final boolean removed = g.edges.values().removeIf(e -> output
                ? (e.sourceNodeId.equals(nodeId) && e.sourceOutputIndex == portIdx)
                : (e.targetNodeId.equals(nodeId) && e.targetInputIndex == portIdx));
        if (removed) g.touch();
        return removed;
    }

    public static boolean disconnectAllEdges(final Graph g, final UUID nodeId) {
        final boolean removed = g.edges.values().removeIf(
                e -> e.sourceNodeId.equals(nodeId) || e.targetNodeId.equals(nodeId));
        if (removed) g.touch();
        return removed;
    }

    public static int autoConnectNode(final Graph g, final UUID nodeId) {
        final Node center = g.nodes.get(nodeId);
        if (center == null) return 0;
        int added = 0;

        for (int outIdx = 0; outIdx < center.outputs.size(); outIdx++) {
            final Port<?> out = center.outputs.get(outIdx);
            for (final Node other : g.getNodes()) {
                if (other.id.equals(nodeId)) continue;
                for (int inIdx = 0; inIdx < other.inputs.size(); inIdx++) {
                    if (!isInputWired(g, other.id, inIdx) && out.canConnect(other.inputs.get(inIdx))) {
                        g.addEdge(new Edge(UUID.randomUUID(), nodeId, other.id, outIdx, inIdx));
                        added++;
                        break;
                    }
                }
            }
        }

        for (int inIdx = 0; inIdx < center.inputs.size(); inIdx++) {
            if (isInputWired(g, nodeId, inIdx)) continue;
            final Port<?> in = center.inputs.get(inIdx);
            for (final Node other : g.getNodes()) {
                if (other.id.equals(nodeId)) continue;
                boolean connected = false;
                for (int outIdx = 0; outIdx < other.outputs.size(); outIdx++) {
                    if (other.outputs.get(outIdx).canConnect(in)
                            && !hasEdge(g, other.id, outIdx, nodeId, inIdx)) {
                        g.addEdge(new Edge(UUID.randomUUID(), other.id, nodeId, outIdx, inIdx));
                        added++;
                        connected = true;
                        break;
                    }
                }
                if (connected) break;
            }
        }
        return added;
    }

    private static boolean isInputWired(final Graph g, final UUID nodeId, final int inIdx) {
        for (final Edge e : g.getEdges()) {
            if (e.targetNodeId.equals(nodeId) && e.targetInputIndex == inIdx) return true;
        }
        return false;
    }

    private static boolean hasEdge(
            final Graph g, final UUID srcId, final int srcOut, final UUID dstId, final int dstIn) {
        for (final Edge e : g.getEdges()) {
            if (e.sourceNodeId.equals(srcId)
                    && e.sourceOutputIndex == srcOut
                    && e.targetNodeId.equals(dstId)
                    && e.targetInputIndex == dstIn) {
                return true;
            }
        }
        return false;
    }
}
