/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/Plan.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import com.typeomega.planomega.PlanOmega;
import com.typeomega.planomega.api.PlanAPI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

public class Plan {

    @Nullable
    private static Plan INSTANCE;

    private final transient List<Graph> graphs = new ArrayList<>();
    private boolean recoveryView;
    private int activeIndex = 0;
    private boolean snapToGrid;
    private Summary summary = new Summary();
    private final transient UndoHistories histories = new UndoHistories();

    @Nullable
    private static Plan aside;

    private Plan() {}

    public static Plan createForTest() {
        final Plan p = new Plan();
        p.graphs.add(new Graph("Plan 1"));
        return p;
    }

    static Plan recoveryView() {
        final Plan p = new Plan();
        p.graphs.add(new Graph("Plan 1"));
        p.recoveryView = true;
        return p;
    }

    void protectOriginal() {
        recoveryView = true;
    }

    public boolean isRecoveryView() {
        return recoveryView;
    }

    public List<Graph> getGraphs() {
        return graphs;
    }

    public int getActiveIndex() {
        return activeIndex;
    }

    public boolean isSnapToGrid() {
        return snapToGrid;
    }

    public void setSnapToGrid(final boolean snapToGrid) {
        this.snapToGrid = snapToGrid;
    }

    public Summary getSummary() {
        return summary;
    }

    public void setSummary(final Summary summary) {
        this.summary = summary;
    }

    public UndoHistories getHistories() {
        return histories;
    }

    public void setActiveIndex(final int index) {
        final long now = System.currentTimeMillis();
        if (activeIndex >= 0 && activeIndex < graphs.size()) {
            graphs.get(activeIndex).setLastOpen(now);
        }
        activeIndex = index;
        if (index >= 0 && index < graphs.size()) {
            graphs.get(index).setLastOpen(now);
            graphs.get(index).setOpen(true);
        }
    }

    public void closeSlot(final int index) {
        if (index < 0 || index >= graphs.size() || openSlots().size() <= 1) return;
        if (index == activeIndex) setActiveIndex(mostRecentOpenExcept(index));
        graphs.get(index).setOpen(false);
    }

    public void removeSlot(final int index) {
        deleteSlot(index);
    }

    public boolean deleteSlot(final int index) {
        if (index < 0 || index >= graphs.size()) return false;
        final Graph removed = graphs.get(index);
        histories.forget(removed);
        if (graphs.size() == 1) {
            graphs.set(0, new Graph("Plan 1"));
            activeIndex = 0;
            return true;
        }
        if (index == activeIndex) {
            int next = mostRecentOpenExcept(index);
            if (next < 0) next = index == 0 ? 1 : 0;
            setActiveIndex(next);
        }
        graphs.remove(index);
        if (activeIndex > index) activeIndex--;
        if (activeIndex < 0 || activeIndex >= graphs.size()) activeIndex = 0;
        graphs.get(activeIndex).setOpen(true);
        return true;
    }

    public boolean renameSlot(final int index, final String rawName) {
        if (index < 0 || index >= graphs.size() || rawName == null) return false;
        final String trimmed = rawName.trim();
        if (trimmed.isEmpty()) return false;
        graphs.get(index).setName(trimmed);
        return true;
    }

    public int duplicateSlot(final int index, final String copySuffix) {
        if (index < 0 || index >= graphs.size()) return -1;
        final Graph source = graphs.get(index);
        final Graph copy = Serializer.decode(Serializer.encode(source));
        copy.setSlot(UUID.randomUUID());
        copy.setName(uniqueCopyName(source.getName(), copySuffix));
        copy.setOpen(true);
        copy.setLastOpen(System.currentTimeMillis());
        final int insertAt = index + 1;
        graphs.add(insertAt, copy);
        setActiveIndex(insertAt);
        return insertAt;
    }

    public String nextDefaultName() {
        for (int n = 1; ; n++) {
            final String candidate = "Plan " + n;
            if (!hasName(candidate)) return candidate;
        }
    }

    public String uniqueCopyName(final String baseName, final String copySuffix) {
        final String base = (baseName == null || baseName.isBlank()) ? "Plan" : baseName.trim();
        final String suffix = (copySuffix == null || copySuffix.isBlank()) ? "Copy" : copySuffix.trim();
        final String first = base + " (" + suffix + ")";
        if (!hasName(first)) return first;
        for (int n = 2; ; n++) {
            final String candidate = base + " (" + suffix + " " + n + ")";
            if (!hasName(candidate)) return candidate;
        }
    }

    private boolean hasName(final String name) {
        for (final Graph g : graphs) {
            if (name.equalsIgnoreCase(g.getName())) return true;
        }
        return false;
    }

    private int mostRecentOpenExcept(final int index) {
        for (final int i : byRecency()) {
            if (i != index && graphs.get(i).isOpen()) return i;
        }
        return -1;
    }

    public List<Integer> openSlots() {
        final List<Integer> out = new ArrayList<>();
        for (int i = 0; i < graphs.size(); i++) {
            if (graphs.get(i).isOpen()) out.add(i);
        }
        return out;
    }

    public boolean reorderOpen(final List<Integer> order) {
        final List<Integer> open = openSlots();
        if (order.size() != open.size()
                || !new HashSet<>(order).equals(new HashSet<>(open))
                || order.equals(open)) {
            return false;
        }
        final List<Graph> before = new ArrayList<>(graphs);
        final Graph active = activeIndex >= 0 && activeIndex < before.size() ? before.get(activeIndex) : null;
        for (int k = 0; k < open.size(); k++) {
            graphs.set(open.get(k), before.get(order.get(k)));
        }
        if (active != null) activeIndex = graphs.indexOf(active);
        return true;
    }

    public List<Integer> byRecency() {
        final List<Integer> order = new ArrayList<>();
        for (int i = 0; i < graphs.size(); i++) order.add(i);
        order.sort((a, b) -> {
            if (a.equals(b)) return 0;
            if (a == activeIndex || b == activeIndex) return a == activeIndex ? -1 : 1;
            return Long.compare(graphs.get(b).getLastOpen(), graphs.get(a).getLastOpen());
        });
        return order;
    }

    public UndoHistory history(final Graph graph) {
        return histories.of(graph);
    }

    public static Plan getInstance() {
        if (INSTANCE == null) {
            INSTANCE = loadPlan();
        }
        return INSTANCE;
    }

    @Nullable
    public static Plan loaded() {
        return INSTANCE;
    }

    public static Graph getActiveGraph() {
        final Plan plan = getInstance();
        if (plan.graphs.isEmpty()) {
            plan.graphs.add(new Graph("Plan 1"));
        }
        if (plan.activeIndex < 0 || plan.activeIndex >= plan.graphs.size()) {
            plan.activeIndex = 0;
        }
        plan.reread(plan.activeIndex);
        return plan.graphs.get(plan.activeIndex);
    }

    private void reread(final int index) {
        final Graph g = graphs.get(index);
        if (g.getUnreadable() == null || !g.nodes.isEmpty()) return;
        try {
            final Graph read = Serializer.decode(g.getUnreadable());
            read.setName(g.getName());
            read.setOpen(g.isOpen());
            read.setLastOpen(g.getLastOpen());
            graphs.set(index, read);
            PlanOmega.LOGGER.info("Slot '{}' read on a second try", g.getName());
        } catch (final RuntimeException e) {
            PlanOmega.LOGGER.error("Slot '{}' still cannot be read; its data stays kept", g.getName(), e);
        }
    }

    private static Plan loadPlan() {
        final Plan local = loadLocal();
        if (local != null) return local;
        final Plan plan = new Plan();
        plan.getGraphs().add(new Graph("Plan 1"));
        return plan;
    }

    @Nullable
    public static Plan loadLocal() {
        try {
            final Path savePath = PlanAPI.getSaveFile().toPath();
            final Path legacyDir = savePath.getParent() != null ? savePath.getParent().resolve("plans") : null;
            return PlanStorage.loadFrom(savePath, legacyDir);
        } catch (final Exception | LinkageError unavailable) {
            return recoveryView();
        }
    }

    public static void refreshLoadedNodes() {
        final Plan plan = INSTANCE;
        if (plan == null) return;
        for (int i = 0; i < plan.graphs.size(); i++) {
            plan.reread(i);
            final Graph g = plan.graphs.get(i);
            for (final Node n : g.getNodes()) {
                n.initExtractor();
                n.refresh();
            }
            g.touch();
        }
    }

    public static void unloadPlan() {
        leaveSandbox();
        PlanAPI.save();
        INSTANCE = null;
    }

    public static void reload() {
        if (INSTANCE != null) PlanAPI.save();
        INSTANCE = null;
    }

    @Nullable
    public static Plan player() {
        return aside != null ? aside : INSTANCE;
    }

    public static boolean sandboxed() {
        return aside != null;
    }

    public static void enterSandbox() {
        if (aside != null) return;
        aside = getInstance();
        INSTANCE = new Plan();
        INSTANCE.graphs.add(new Graph("Plan 1"));
    }

    public static void replaceSandbox(final Plan plan) {
        if (aside != null) INSTANCE = plan;
    }

    public static void leaveSandbox() {
        if (aside == null) return;
        INSTANCE = aside;
        aside = null;
    }
}
