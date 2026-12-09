/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/RailTotals.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.flowchart.Drawer;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.balancer.BalanceResult;
import com.typeomega.planomega.data.flowchart.balancer.External;
import com.typeomega.planomega.data.flowchart.balancer.PortRef;
import com.typeomega.planomega.ui.card.CardModel;
import com.typeomega.planomega.ui.card.CardRateMath;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * Computes INPUTS, OUTPUTS, INTERNAL, and MACHINES totals for the left OVERVIEW rail.
 */
public final class RailTotals {

    public record ResourceLine(String key, String name, @Nullable ItemStack item, @Nullable FluidStack fluid, double perSecond) {}

    public record MachineLine(Node node, CardModel model) {}

    public final List<ResourceLine> inputs = new ArrayList<>();
    public final List<ResourceLine> outputs = new ArrayList<>();
    public final List<ResourceLine> internal = new ArrayList<>();
    public final List<MachineLine> machines = new ArrayList<>();
    public double totalEuIn;
    public double totalEuOut;

    public static RailTotals compute(
            final Graph graph, @Nullable final BalanceResult result, final BoardSession session) {
        final RailTotals totals = new RailTotals();
        final Map<String, ResourceLine> inMap = new LinkedHashMap<>();
        final Map<String, ResourceLine> outMap = new LinkedHashMap<>();
        final Map<String, ResourceLine> intMap = new LinkedHashMap<>();

        for (final Drawer d : graph.getDrawers()) {
            final double r = result != null ? result.drawerRates().getOrDefault(d.getId(), 0.0) : 0.0;
            final String key = d.getResourceKey();
            final String name = d.getLabel().isEmpty() ? Resources.name(key) : d.getLabel();
            final ItemStack item = Resources.item(key);
            final FluidStack fluid = Resources.fluid(key);
            if (d.getKind() == Drawer.Kind.SOURCE) {
                merge(inMap, key, name, item, fluid, r);
            } else if (d.getKind() == Drawer.Kind.PRODUCT || d.getKind() == Drawer.Kind.TRASH) {
                merge(outMap, key, name, item, fluid, r);
            } else if (d.getKind() == Drawer.Kind.BUFFER) {
                merge(intMap, key, name, item, fluid, r);
            }
        }

        if (result instanceof final BalanceResult.Solved solved) {
            for (final External ext : solved.auto().terminalInputs) {
                addExternal(graph, ext, inMap);
            }
            for (final External ext : solved.auto().terminalOutputs) {
                addExternal(graph, ext, outMap);
            }
        }

        for (final Node n : graph.getNodes()) {
            final CardModel cm = session.cardModel(n.id);
            if (cm == null) continue;
            totals.machines.add(new MachineLine(n, cm));
            totals.totalEuIn += CardRateMath.euIn(cm.euPerTick, cm.machines);
            totals.totalEuOut += CardRateMath.euOut(
                    cm.genEuPerTick, cm.power != null ? cm.power.madePerMachine() : 0.0, cm.machines);
            for (final var p : cm.inputs) {
                if (p.wired() && !p.isPower()) {
                    merge(intMap, p.key(), p.name(), p.item(), p.fluid(), p.wiredPerSecond());
                }
            }
        }

        totals.inputs.addAll(inMap.values());
        totals.outputs.addAll(outMap.values());
        totals.internal.addAll(intMap.values());
        return totals;
    }

    private static void addExternal(final Graph graph, final External ext, final Map<String, ResourceLine> target) {
        final PortRef ref = ext.port();
        final Node n = graph.nodes.get(ref.nodeId());
        if (n == null) return;
        final var ports = ext.port().input() ? n.inputs : n.outputs;
        if (ref.portIndex() < 0 || ref.portIndex() >= ports.size()) return;
        final var p = ports.get(ref.portIndex());
        final ItemStack item = p.getValue() instanceof final ItemStack is ? is : p.getDisplayStack();
        final FluidStack fluid = p.getValue() instanceof final FluidStack fs ? fs : null;
        merge(target, p.key(), p.getDisplayName(), item, fluid, ext.ratePerSecond());
    }

    private static void merge(
            final Map<String, ResourceLine> map,
            final String key,
            final String name,
            @Nullable final ItemStack item,
            @Nullable final FluidStack fluid,
            final double rate) {
        map.merge(key, new ResourceLine(key, name, item, fluid, rate),
                (a, b) -> new ResourceLine(a.key(), a.name(), a.item(), a.fluid(), a.perSecond() + b.perSecond()));
    }
}
