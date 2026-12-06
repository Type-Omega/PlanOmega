package com.typeomega.planomega.client.ui;

import com.typeomega.planomega.model.PlanEdge;
import com.typeomega.planomega.model.PlanGraph;
import com.typeomega.planomega.model.PortDirection;
import com.typeomega.planomega.model.ProcessNode;
import com.typeomega.planomega.model.ProcessNode.NodeRole;
import com.typeomega.planomega.model.RecipeNode;
import com.typeomega.planomega.model.ResourcePort;
import com.typeomega.planomega.model.VirtualRecipeNode;
import com.typeomega.planomega.recipe.MachineCatalog;
import com.typeomega.planomega.recipe.MachineCatalog.MachineChoice;
import com.typeomega.planomega.solver.OverclockCalculator;
import com.typeomega.planomega.solver.SolveResult;
import com.typeomega.planomega.solver.SolveResult.NodeSolveStats;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Handles clicks on GTNH-Planner-style card header controls, machine dropdown,
 * tier/pin buttons, and Sink/Source drawer controls.
 *
 * // EN: Hit-testing and action dispatch for machine card buttons and Sink/Source drawer controls.
 * // PT: Detecção de cliques e ações para botões de cartão de máquina e controles de nós Sink/Source.
 * // ZH: 机器卡片按钮与输入源/输出汇节点控件的点击检测与事件分发。
 */
public final class CardInteractionHelper {

    public interface Callbacks {
        void openContextMenu(int screenX, int screenY);
        void openNodeEditor(ProcessNode node);
        void openMachineDropdown(RecipeNode node, List<MachineChoice> choices, int screenX, int screenY);
        void commitGraph(PlanGraph updated);
        void refreshAnalysis();
        void showToast(String message);
    }

    private CardInteractionHelper() {
    }

    public static boolean handleClick(
            ProcessNode proc,
            double wx,
            double wy,
            int mouseX,
            int mouseY,
            boolean shiftDown,
            PlanGraph graph,
            @Nullable SolveResult solveResult,
            Set<String> collapsedDrawerIds,
            Map<String, DrawerCardRenderer.RateMode> drawerRateModes,
            Callbacks cb
    ) {
        double lx = wx - proc.x();
        double ly = wy - proc.y();

        if (proc.isExternalIo()) {
            return handleDrawerClick(proc, lx, ly, graph, collapsedDrawerIds, drawerRateModes, cb);
        }
        return handleMachineCardClick(proc, lx, ly, mouseX, mouseY, shiftDown, graph, solveResult, cb);
    }

    private static boolean handleDrawerClick(
            ProcessNode proc,
            double lx,
            double ly,
            PlanGraph graph,
            Set<String> collapsedDrawerIds,
            Map<String, DrawerCardRenderer.RateMode> drawerRateModes,
            Callbacks cb
    ) {
        if (CardLayout.drawerCollapseBtn().contains(lx, ly)) {
            if (!collapsedDrawerIds.remove(proc.id())) {
                collapsedDrawerIds.add(proc.id());
            }
            return true;
        }
        boolean collapsed = collapsedDrawerIds.contains(proc.id());
        if (CardLayout.drawerSwapBtn().contains(lx, ly)) {
            swapSourceAndSink(proc, graph, cb);
            return true;
        }
        if (collapsed) {
            return false;
        }
        if (CardLayout.drawerModeBtn().contains(lx, ly)) {
            DrawerCardRenderer.RateMode cur = drawerRateModes.getOrDefault(proc.id(), DrawerCardRenderer.RateMode.EXACT);
            DrawerCardRenderer.RateMode next = cur.next();
            drawerRateModes.put(proc.id(), next);
            if (next == DrawerCardRenderer.RateMode.ANY) {
                cb.commitGraph(clearTarget(proc, graph));
            } else if (proc.targetRate() == null) {
                cb.openNodeEditor(proc);
            } else {
                cb.refreshAnalysis();
            }
            return true;
        }
        if (CardLayout.drawerRateBox().contains(lx, ly)) {
            cb.openNodeEditor(proc);
            return true;
        }
        return false;
    }

    private static boolean handleMachineCardClick(
            ProcessNode proc,
            double lx,
            double ly,
            int mouseX,
            int mouseY,
            boolean shiftDown,
            PlanGraph graph,
            @Nullable SolveResult solveResult,
            Callbacks cb
    ) {
        if (CardLayout.menuButton().contains(lx, ly)) {
            cb.openContextMenu(mouseX, mouseY);
            return true;
        }
        if (CardLayout.pinButton().contains(lx, ly) && proc instanceof RecipeNode rec) {
            togglePinMachineCount(rec, graph, solveResult, cb);
            return true;
        }
        if (CardLayout.gearButton().contains(lx, ly)) {
            cb.openNodeEditor(proc);
            return true;
        }

        CardLayout layout = CardLayout.compute(proc);
        OverclockCalculator.OverclockSpec oc = OverclockCalculator.compute(proc);
        NodeSolveStats stats = (solveResult != null && solveResult.isSolved())
                ? solveResult.nodeStats().get(proc.id())
                : null;
        double amps = stats != null && stats.amps() > 1e-4 ? stats.amps()
                : (oc.effectiveEut() > 0 ? NodeSolveStats.computeAmps(oc.effectiveEut(), oc.machineTier()) : 0.0);
        boolean hasAmps = amps > 0.01;

        if (CardLayout.machineDropdown(hasAmps).contains(lx, ly) && proc instanceof RecipeNode rec) {
            List<MachineChoice> choices = MachineCatalog.machinesForRecipeType(rec.recipeTypeId());
            if (!choices.isEmpty()) {
                cb.openMachineDropdown(rec, choices, mouseX - (int) lx + CardLayout.NAME_X, mouseY - (int) ly + CardLayout.HEADER + 2);
                return true;
            }
        }

        if (CardLayout.tierBadge().contains(lx, ly) && proc instanceof RecipeNode rec) {
            int nextTier = shiftDown ? Math.max(0, rec.tier() - 1) : Math.min(14, rec.tier() + 1);
            if (nextTier != rec.tier()) {
                RecipeNode updated = new RecipeNode(
                        rec.id(), rec.x(), rec.y(), rec.width(), rec.height(), rec.groupId(),
                        rec.recipeId(), rec.recipeTypeId(), rec.machineId(), rec.title(),
                        rec.inputs(), rec.outputs(), rec.eut(), rec.durationTicks(), nextTier,
                        rec.circuit(), rec.coilTemp(), rec.cleanroom(), rec.perfectOverclock(),
                        rec.parallelLimit(), rec.targetRate(), rec.targetPortId(), rec.lockedRate(),
                        rec.coilTier(), rec.parallelCount()
                );
                cb.commitGraph(graph.withNode(updated));
            }
            return true;
        }

        if (layout.countRect().contains(lx, ly)) {
            cb.openNodeEditor(proc);
            return true;
        }
        return false;
    }

    private static void togglePinMachineCount(RecipeNode rec, PlanGraph graph, @Nullable SolveResult solveResult, Callbacks cb) {
        Double nextLocked;
        if (rec.lockedRate() != null) {
            nextLocked = null;
            cb.showToast("Unpinned machine count");
        } else {
            NodeSolveStats stats = (solveResult != null && solveResult.isSolved())
                    ? solveResult.nodeStats().get(rec.id())
                    : null;
            double perMachine = OverclockCalculator.compute(rec).craftsPerSecondPerMachine();
            double count = (stats != null && stats.machinesExact() > 1e-6) ? Math.max(1.0, Math.round(stats.machinesExact())) : 1.0;
            nextLocked = count * perMachine;
            cb.showToast("Pinned ×" + (int) count);
        }
        RecipeNode updated = new RecipeNode(
                rec.id(), rec.x(), rec.y(), rec.width(), rec.height(), rec.groupId(),
                rec.recipeId(), rec.recipeTypeId(), rec.machineId(), rec.title(),
                rec.inputs(), rec.outputs(), rec.eut(), rec.durationTicks(), rec.tier(),
                rec.circuit(), rec.coilTemp(), rec.cleanroom(), rec.perfectOverclock(),
                rec.parallelLimit(), rec.targetRate(), rec.targetPortId(), nextLocked,
                rec.coilTier(), rec.parallelCount()
        );
        cb.commitGraph(graph.withNode(updated));
    }

    private static void swapSourceAndSink(ProcessNode proc, PlanGraph graph, Callbacks cb) {
        if (!(proc instanceof VirtualRecipeNode v)) {
            return;
        }
        NodeRole nextRole = proc.role() == NodeRole.SOURCE ? NodeRole.SINK : NodeRole.SOURCE;
        ResourcePort primary = DrawerCardRenderer.resolvePrimaryPort(proc);
        if (primary == null) {
            return;
        }
        List<ResourcePort> newIn = new ArrayList<>();
        List<ResourcePort> newOut = new ArrayList<>();
        if (nextRole == NodeRole.SOURCE) {
            newOut.add(ResourcePort.output(primary.id(), primary.resource(), primary.amount()));
        } else {
            newIn.add(ResourcePort.input(primary.id(), primary.resource(), primary.amount()));
        }
        VirtualRecipeNode swapped = new VirtualRecipeNode(
                v.id(), v.x(), v.y(), CardLayout.DRAWER_W, CardLayout.DRAWER_H, v.groupId(),
                v.baseRecipeId(), v.recipeTypeId(), v.machineId(), v.title(),
                newIn, newOut, v.eut(), v.durationTicks(), v.tier(),
                v.circuit(), v.coilTemp(), v.cleanroom(), v.perfectOverclock(),
                v.notes(), v.targetRate(), primary.id(), nextRole
        );
        PlanGraph updated = graph;
        for (PlanEdge e : List.copyOf(graph.edges().values())) {
            if (e.fromNodeId().equals(v.id()) || e.toNodeId().equals(v.id())) {
                updated = updated.withoutEdge(e.id());
            }
        }
        cb.commitGraph(updated.withNode(swapped));
    }

    private static PlanGraph clearTarget(ProcessNode proc, PlanGraph graph) {
        if (proc instanceof VirtualRecipeNode v) {
            return graph.withNode(v.withTarget(null, null));
        }
        if (proc instanceof RecipeNode r) {
            return graph.withNode(r.withTarget(null, null));
        }
        return graph;
    }
}
