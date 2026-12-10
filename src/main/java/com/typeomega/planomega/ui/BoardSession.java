/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/BoardSession.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui;

import com.typeomega.planomega.api.PlanAPI;
import com.typeomega.planomega.client.hologram.ActivePlanSession;
import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.flowchart.Drawer;
import com.typeomega.planomega.data.flowchart.Edge;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.GraphActions;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.PinRule;
import com.typeomega.planomega.data.flowchart.Plan;
import com.typeomega.planomega.data.flowchart.UndoHistory;
import com.typeomega.planomega.data.flowchart.balancer.BalanceMode;
import com.typeomega.planomega.data.flowchart.balancer.BalanceResult;
import com.typeomega.planomega.data.flowchart.balancer.Note;
import com.typeomega.planomega.data.flowchart.balancer.SolveInput;
import com.typeomega.planomega.data.flowchart.balancer.SolveService;
import com.typeomega.planomega.data.flowchart.balancer.Unanchored;
import com.typeomega.planomega.layout.arrange.Arrange;
import com.typeomega.planomega.layout.arrange.ArrangeCard;
import com.typeomega.planomega.layout.arrange.ArrangeWire;
import com.typeomega.planomega.layout.arrange.Point;
import com.typeomega.planomega.machines.web.Tiers;
import com.typeomega.planomega.ui.card.CardLayout;
import com.typeomega.planomega.ui.card.CardModel;
import com.typeomega.planomega.ui.drawer.DrawerModel;
import com.typeomega.planomega.ui.sound.Sfx;
import com.typeomega.planomega.ui.theme.Fmt;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * Manages the active {@link Graph}, background {@link SolveService}, cached {@link CardModel}s,
 * {@link DrawerModel}s, undo/redo, and board edits.
 */
public final class BoardSession {

    @Nullable
    private static BoardSession current;

    private Graph graph;
    private long seenSolveVersion = Long.MIN_VALUE;
    private long seenGraphVersion = Long.MIN_VALUE;
    @Nullable
    private BalanceResult result;
    private Map<UUID, CardModel> models = Collections.emptyMap();
    private Map<UUID, CardLayout> layouts = Collections.emptyMap();
    private Map<UUID, DrawerModel> drawerModels = Collections.emptyMap();
    private List<Note> notices = List.of();
    private Set<UUID> unset = Set.of();
    private Fmt.RateUnit rateUnit = Fmt.RateUnit.SECOND;
    private boolean energyView = false;
    private final SolveService solver = new SolveService();
    @Nullable
    private SolveService.Result lastResult;

    public final Set<UUID> selected = new HashSet<>();

    public BoardSession() {
        this.graph = Plan.getActiveGraph();
        current = this;
        tick();
    }

    @Nullable
    public static BoardSession current() {
        return current;
    }

    public void close() {
        solver.close();
        PlanAPI.save();
        if (current == this) current = null;
    }

    public Graph graph() {
        return graph;
    }

    public Fmt.RateUnit rateUnit() {
        return rateUnit;
    }

    public void cycleRateUnit() {
        final Fmt.RateUnit[] vals = Fmt.RateUnit.values();
        rateUnit = vals[(rateUnit.ordinal() + 1) % vals.length];
        Sfx.CLICK.play();
    }

    public boolean energyView() {
        return energyView;
    }

    public void toggleEnergyView() {
        energyView = !energyView;
        Sfx.CLICK.play();
    }

    @Nullable
    public BalanceResult result() {
        return result;
    }

    public List<Note> notices() {
        return notices;
    }

    public boolean isUnset(final UUID id) {
        return unset.contains(id);
    }

    @Nullable
    public CardModel cardModel(final UUID id) {
        return models.get(id);
    }

    @Nullable
    public CardLayout cardLayout(final UUID id) {
        return layouts.get(id);
    }

    @Nullable
    public DrawerModel drawerModel(final UUID id) {
        return drawerModels.get(id);
    }

    public void tick() {
        if (graph.solveVersion() != seenSolveVersion) {
            seenSolveVersion = graph.solveVersion();
            solver.request(seenSolveVersion, () -> SolveInput.of(graph, BalanceMode.AUTO, null));
        }
        final SolveService.Result latest = solver.latest();
        if (latest != null && latest != lastResult && latest.version() == graph.solveVersion()) {
            lastResult = latest;
            result = latest.balance();
            notices = result != null ? result.notes() : List.of();
            unset = Unanchored.of(graph);
            ActivePlanSession.update(graph, result);
            rebuildModels();
            seenGraphVersion = graph.version();
        } else if (graph.version() != seenGraphVersion) {
            rebuildModels();
            seenGraphVersion = graph.version();
        }
    }

    private void rebuildModels() {
        final Map<UUID, CardModel> nextModels = new LinkedHashMap<>();
        final Map<UUID, CardLayout> nextLayouts = new LinkedHashMap<>();
        for (final Node n : graph.getNodes()) {
            final CardModel cm = CardModel.build(n, graph, result);
            nextModels.put(n.id, cm);
            nextLayouts.put(n.id, new CardLayout(cm, graph));
        }
        final Map<UUID, DrawerModel> nextDrawers = new LinkedHashMap<>();
        for (final Drawer d : graph.getDrawers()) {
            nextDrawers.put(d.getId(), DrawerModel.of(d, result));
        }
        this.models = nextModels;
        this.layouts = nextLayouts;
        this.drawerModels = nextDrawers;
    }

    public void edit(final Runnable action) {
        PlanAPI.recordEdit(graph, action);
        graph.touch();
        PlanAPI.save();
        tick();
    }

    public void undo() {
        final UndoHistory h = PlanAPI.undoHistory(graph);
        if (!h.canUndo()) return;
        final Plan plan = Plan.getInstance();
        final int idx = plan.getGraphs().indexOf(graph);
        graph = h.undo(graph);
        if (idx >= 0) plan.getGraphs().set(idx, graph);
        seenSolveVersion = Long.MIN_VALUE;
        seenGraphVersion = Long.MIN_VALUE;
        ActivePlanSession.update(graph, null);
        PlanAPI.save();
        Sfx.CLICK.play();
        tick();
    }

    public void redo() {
        final UndoHistory h = PlanAPI.undoHistory(graph);
        if (!h.canRedo()) return;
        final Plan plan = Plan.getInstance();
        final int idx = plan.getGraphs().indexOf(graph);
        graph = h.redo(graph);
        if (idx >= 0) plan.getGraphs().set(idx, graph);
        seenSolveVersion = Long.MIN_VALUE;
        seenGraphVersion = Long.MIN_VALUE;
        ActivePlanSession.update(graph, null);
        PlanAPI.save();
        Sfx.CLICK.play();
        tick();
    }

    public void switchSlot(final int index) {
        final Plan plan = Plan.getInstance();
        if (index < 0 || index >= plan.getGraphs().size()) return;
        plan.setActiveIndex(index);
        this.graph = Plan.getActiveGraph();
        this.selected.clear();
        this.seenSolveVersion = Long.MIN_VALUE;
        this.seenGraphVersion = Long.MIN_VALUE;
        this.result = null;
        ActivePlanSession.update(graph, null);
        Sfx.CLICK.play();
        tick();
    }

    public void newPlan() {
        final Plan plan = Plan.getInstance();
        final Graph g = new Graph(plan.nextDefaultName());
        plan.getGraphs().add(g);
        switchSlot(plan.getGraphs().size() - 1);
        PlanAPI.save();
    }

    public void deletePlan(final int index) {
        final Plan plan = Plan.getInstance();
        if (!plan.deleteSlot(index)) return;
        this.graph = Plan.getActiveGraph();
        this.selected.clear();
        this.seenSolveVersion = Long.MIN_VALUE;
        this.seenGraphVersion = Long.MIN_VALUE;
        this.result = null;
        ActivePlanSession.update(graph, null);
        PlanAPI.save();
        Sfx.CLICK.play();
        tick();
    }

    public void renamePlan(final int index, final String name) {
        final Plan plan = Plan.getInstance();
        if (!plan.renameSlot(index, name)) return;
        ActivePlanSession.update(graph, null);
        PlanAPI.save();
        Sfx.CLICK.play();
    }

    public void duplicatePlan(final int index) {
        final Plan plan = Plan.getInstance();
        final String suffix = com.typeomega.planomega.util.Lang.tr("planomega.plan.copy_suffix");
        final int newIdx = plan.duplicateSlot(index, suffix);
        if (newIdx < 0) return;
        switchSlot(newIdx);
        PlanAPI.save();
    }

    public Node addRecipe(final RecipeRef ref, final int x, final int y) {
        final Node node = new Node(ref, x, y);
        edit(() -> graph.addNode(node));
        return node;
    }

    public Node addRecipeAnchored(
            final RecipeRef ref,
            final int x,
            final int y,
            @Nullable final UUID anchorNodeId,
            final int anchorPortIdx,
            final boolean anchorIsOutput) {
        final Node node = new Node(ref, x, y);
        edit(() -> com.typeomega.planomega.data.flowchart.GraphActions.addAndWireFromPort(
                graph, node, anchorNodeId, anchorPortIdx, anchorIsOutput));
        return node;
    }

    public Node addPowerNode(final String sourceId, final int x, final int y) {
        final Node node = Node.power(sourceId, Map.of(), x, y);
        com.typeomega.planomega.power.game.PowerPorts.build(node);
        edit(() -> graph.addNode(node));
        return node;
    }

    public void stepTier(final UUID nodeId, final int dir) {
        final Node n = graph.nodes.get(nodeId);
        if (n == null) return;
        final CardModel cm = models.get(nodeId);
        final String cur = cm != null ? cm.tier : n.machineConfig.getString(Settings.VOLTAGE.key());
        edit(() -> { GraphActions.stepTier(n, cur, dir); graph.touch(); });
    }

    public void stepAmps(final UUID nodeId, final int dir) {
        final Node n = graph.nodes.get(nodeId);
        if (n == null) return;
        edit(() -> { GraphActions.stepAmps(n, dir); graph.touch(); });
    }

    public void togglePin(final UUID nodeId) {
        final Node n = graph.nodes.get(nodeId);
        if (n == null) return;
        edit(() -> {
            final PinRule cur = PinRule.of(n);
            if (cur == PinRule.ANY) {
                final CardModel cm = models.get(nodeId);
                final double runs = cm != null && cm.machines > 0 ? Math.ceil(cm.machines) : 1;
                PinRule.set(n, PinRule.EXACT, runs);
            } else {
                PinRule.set(n, PinRule.ANY);
            }
            graph.touch();
        });
    }

    public void cyclePinRule(final UUID nodeId) {
        final Node n = graph.nodes.get(nodeId);
        if (n == null) return;
        final CardModel cm = models.get(nodeId);
        final double solved = cm != null ? cm.machines : 1;
        edit(() -> {
            GraphActions.cyclePinRule(n, solved);
            graph.touch();
        });
    }

    public void stepMachineCount(final UUID nodeId, final int dir) {
        final Node n = graph.nodes.get(nodeId);
        if (n == null) return;
        final CardModel cm = models.get(nodeId);
        final double solved = cm != null ? cm.machines : 1;
        edit(() -> {
            GraphActions.stepMachineCount(n, solved, dir);
            graph.touch();
        });
    }

    public void setMachineCount(final UUID nodeId, final PinRule rule, final double count) {
        final Node n = graph.nodes.get(nodeId);
        if (n == null) return;
        edit(() -> {
            GraphActions.setMachineCount(n, rule, count);
            graph.touch();
        });
    }

    public void setPortTargetRate(
            final UUID nodeId, final int portIndex, final boolean output, final double ratePerSecond) {
        final Node n = graph.nodes.get(nodeId);
        if (n == null) return;
        edit(() -> {
            GraphActions.setPortTargetRate(n, portIndex, output, ratePerSecond);
            graph.touch();
        });
    }

    public void togglePortTarget(
            final UUID nodeId, final int portIndex, final boolean output, final double currentPerSecond) {
        final Node n = graph.nodes.get(nodeId);
        if (n == null) return;
        edit(() -> {
            GraphActions.togglePortTarget(n, portIndex, output, currentPerSecond);
            graph.touch();
        });
    }

    public void deleteNode(final UUID nodeId) {
        if (!graph.nodes.containsKey(nodeId)) return;
        edit(() -> {
            GraphActions.deleteNode(graph, nodeId);
            selected.remove(nodeId);
        });
    }

    public boolean connectPorts(
            final UUID srcNodeId, final int srcOutIdx, final UUID dstNodeId, final int dstInIdx) {
        final boolean[] ok = { false };
        edit(() -> ok[0] = GraphActions.connectPorts(graph, srcNodeId, srcOutIdx, dstNodeId, dstInIdx));
        if (ok[0]) Sfx.CLICK.play();
        return ok[0];
    }

    public void disconnectPort(final UUID nodeId, final int portIdx, final boolean output) {
        edit(() -> GraphActions.disconnectPort(graph, nodeId, portIdx, output));
    }

    public void disconnectAllEdges(final UUID nodeId) {
        edit(() -> GraphActions.disconnectAllEdges(graph, nodeId));
    }

    public void deleteEdge(final UUID edgeId) {
        edit(() -> GraphActions.deleteEdge(graph, edgeId));
    }

    public void cloneNode(final UUID nodeId) {
        final Node n = graph.nodes.get(nodeId);
        final RecipeRef ref = n != null && !n.isPower() ? com.typeomega.planomega.recipe.RecipeCatalog.get().findById(n.recipeId) : null;
        edit(() -> GraphActions.cloneNode(graph, nodeId, ref));
    }

    public void replaceRecipe(final UUID nodeId, final RecipeRef ref) {
        edit(() -> GraphActions.replaceRecipe(graph, nodeId, ref));
    }

    public void addProductDrawerFromPort(
            final UUID sourceNodeId, final int portIdx, final String key, final int x, final int y) {
        edit(() -> GraphActions.addProductDrawerFromPort(graph, sourceNodeId, portIdx, key, x, y));
        Sfx.CLICK.play();
    }

    public int autoConnectNode(final UUID nodeId) {
        final int[] added = { 0 };
        edit(() -> added[0] = GraphActions.autoConnectNode(graph, nodeId));
        if (added[0] > 0) Sfx.CLICK.play();
        return added[0];
    }

    public void commitDragMove(final UUID id, final int origX, final int origY, final int newX, final int newY) {
        if (origX == newX && origY == newY) return;
        final Node n = graph.nodes.get(id);
        if (n != null) {
            n.x = origX; n.y = origY;
            edit(() -> { n.x = newX; n.y = newY; graph.touchLayout(); });
            return;
        }
        final Drawer d = graph.drawers.get(id);
        if (d != null) {
            d.setX(origX); d.setY(origY);
            edit(() -> { d.setX(newX); d.setY(newY); graph.touchLayout(); });
        }
    }

    public void deleteSelected() {
        if (selected.isEmpty()) return;
        final Set<UUID> toDelete = new HashSet<>(selected);
        edit(() -> {
            for (final UUID id : toDelete) {
                GraphActions.deleteNode(graph, id);
            }
            selected.clear();
        });
    }

    public void arrange() {
        final List<ArrangeCard> cards = new ArrayList<>();
        for (final Node n : graph.getNodes()) {
            final CardLayout l = layouts.get(n.id);
            cards.add(new ArrangeCard(n.id.toString(), n.x, n.y, CardLayout.W, l != null ? l.height : CardLayout.PICTURE_MIN, false));
        }
        for (final Drawer d : graph.getDrawers()) {
            cards.add(new ArrangeCard(d.getId().toString(), d.getX(), d.getY(), 116, 56, true));
        }
        if (cards.isEmpty()) return;
        final List<ArrangeWire> wires = new ArrayList<>();
        for (final Edge e : graph.getEdges()) {
            wires.add(new ArrangeWire(e.id.toString(), e.sourceNodeId.toString(), e.targetNodeId.toString(), null, null, 1.0, 2.0));
        }
        for (final Drawer d : graph.getDrawers()) {
            for (final Drawer.Held h : d.held()) {
                final String from = h.input() ? d.getId().toString() : h.link().nodeId().toString();
                final String to = h.input() ? h.link().nodeId().toString() : d.getId().toString();
                wires.add(new ArrangeWire(null, from, to, null, null, 1.0, 2.0));
            }
        }
        final Arrange.Result arranged = Arrange.arrange(new Arrange.Input(cards, wires, new Point(-320, -180), "compact", null, null, null, null, () -> false));
        if (arranged == null || arranged.positions().isEmpty()) return;
        edit(() -> {
            for (final var e : arranged.positions().entrySet()) {
                final UUID id = UUID.fromString(e.getKey());
                final Node n = graph.nodes.get(id);
                if (n != null) {
                    n.x = (int) Math.round(e.getValue().x());
                    n.y = (int) Math.round(e.getValue().y());
                }
                final Drawer d = graph.drawers.get(id);
                if (d != null) {
                    d.setX((int) Math.round(e.getValue().x()));
                    d.setY((int) Math.round(e.getValue().y()));
                }
            }
            graph.touchLayout();
        });
        Sfx.ARRANGE.play();
    }
}
