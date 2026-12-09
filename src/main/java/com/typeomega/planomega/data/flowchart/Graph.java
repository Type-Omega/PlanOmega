/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/Graph.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import com.typeomega.planomega.data.flowchart.balancer.BalanceMode;
import com.typeomega.planomega.data.flowchart.balancer.BalanceResult;
import com.typeomega.planomega.data.flowchart.balancer.BalanceView;
import com.typeomega.planomega.data.flowchart.balancer.ChoiceKey;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.jetbrains.annotations.Nullable;

public class Graph {

    public final SortedMap<UUID, Node> nodes = new TreeMap<>();
    public final SortedMap<UUID, Edge> edges = new TreeMap<>();
    public final SortedMap<UUID, Note> notes = new TreeMap<>();
    public final SortedMap<UUID, Group> groups = new TreeMap<>();
    public final SortedMap<UUID, Drawer> drawers = new TreeMap<>();
    public final SortedMap<UUID, BoardGroup> boardGroups = new TreeMap<>();

    private String name;
    private float zoom = 1f;
    private float panX;
    private float panY;
    private boolean snapToGrid;
    private long lastOpen;

    public final Map<String, List<String>> settingPins = new TreeMap<>();
    public final LinkedHashSet<UUID> pinList = new LinkedHashSet<>();
    public final Map<String, Map<String, Double>> spareShares = new TreeMap<>();

    private boolean open = true;
    private String description = "";
    @Nullable
    private String icon;
    @Nullable
    private transient String unreadable;
    private BalanceMode balanceMode = BalanceMode.AUTO;
    private transient UUID slot = UUID.randomUUID();
    @Nullable
    private List<BalanceView.Boundary> boundaryView = null;

    private static final AtomicLong VERSIONS = new AtomicLong();
    private transient long version = VERSIONS.incrementAndGet();
    private transient long solveVersion = version;
    private transient long solvedAt = -1;
    private transient boolean unstackPending;
    @Nullable
    private transient String arrivedRateUnit;

    public Graph() {
        this.name = "";
    }

    public Graph(final String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public void setName(final String name) {
        if (Objects.equals(this.name, name)) return;
        this.name = name;
        touchLayout();
    }

    public float getZoom() {
        return zoom;
    }

    public void setZoom(final float zoom) {
        this.zoom = zoom;
    }

    public float getPanX() {
        return panX;
    }

    public void setPanX(final float panX) {
        this.panX = panX;
    }

    public float getPanY() {
        return panY;
    }

    public void setPanY(final float panY) {
        this.panY = panY;
    }

    public boolean isSnapToGrid() {
        return snapToGrid;
    }

    public void setSnapToGrid(final boolean snapToGrid) {
        this.snapToGrid = snapToGrid;
    }

    public long getLastOpen() {
        return lastOpen;
    }

    public void setLastOpen(final long lastOpen) {
        this.lastOpen = lastOpen;
    }

    public boolean isOpen() {
        return open;
    }

    public void setOpen(final boolean open) {
        this.open = open;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(final String description) {
        if (Objects.equals(this.description, description)) return;
        this.description = description;
        touchLayout();
    }

    @Nullable
    public String getIcon() {
        return icon;
    }

    public void setIcon(@Nullable final String icon) {
        if (Objects.equals(this.icon, icon)) return;
        this.icon = icon;
        touchLayout();
    }

    @Nullable
    public String getUnreadable() {
        return unreadable;
    }

    public void setUnreadable(@Nullable final String unreadable) {
        this.unreadable = unreadable;
    }

    public BalanceMode getBalanceMode() {
        return balanceMode;
    }

    public void setBalanceMode(final BalanceMode mode) {
        balanceMode = mode;
        bumpVersion();
    }

    public long version() {
        return version;
    }

    public long solveVersion() {
        return solveVersion;
    }

    public UUID slot() {
        return slot;
    }

    void setSlot(final UUID slot) {
        if (slot != null) this.slot = slot;
    }

    public void setSpareSplit(final String leftover, @Nullable final Map<String, Double> shares) {
        if (shares == null || shares.isEmpty()) spareShares.remove(leftover);
        else spareShares.put(leftover, new TreeMap<>(shares));
        touch();
    }

    public void unstackWhenShown() {
        unstackPending = true;
    }

    public boolean takeUnstack() {
        final boolean pending = unstackPending;
        unstackPending = false;
        return pending;
    }

    public boolean unstackPending() {
        return unstackPending;
    }

    public void viewWhenShown(final String rateUnit) {
        arrivedRateUnit = rateUnit;
    }

    @Nullable
    public String takeView() {
        final String unit = arrivedRateUnit;
        arrivedRateUnit = null;
        return unit;
    }

    void takeSlotOf(final Graph replaced) {
        this.slot = replaced.slot;
        this.lastOpen = replaced.lastOpen;
        this.open = replaced.open;
        this.description = replaced.description;
        this.icon = replaced.icon;
    }

    private void bumpVersion() {
        version = VERSIONS.incrementAndGet();
        solveVersion = version;
    }

    public void touch() {
        bumpVersion();
    }

    public void touchLayout() {
        version = VERSIONS.incrementAndGet();
    }

    public ChoiceKey getExcessChoice() {
        return Plan.getInstance().getSummary().getExcessChoice();
    }

    public void setExcessChoice(final ChoiceKey choice) {
        Plan.getInstance().getSummary().setExcessChoice(choice);
        bumpVersion();
    }

    public void removeNode(final UUID id) {
        nodes.remove(id);
        edges.values().removeIf(e -> e.sourceNodeId.equals(id) || e.targetNodeId.equals(id));
        for (final Drawer drawer : drawers.values()) {
            drawer.removeLinksTo(id);
        }
        bumpVersion();
    }

    public Collection<Drawer> getDrawers() {
        return drawers.values();
    }

    @Nullable
    public Drawer getDrawer(final UUID id) {
        return drawers.get(id);
    }

    public void addDrawer(final Drawer drawer) {
        drawers.put(drawer.getId(), drawer);
        final boolean input = drawer.getKind().linksInputs();
        for (final Drawer.Link link : drawer.getLinks()) {
            releasePort(drawer, link, input);
        }
        for (final Drawer.Link link : drawer.getTakers()) {
            releasePort(drawer, link, true);
        }
        bumpVersion();
    }

    public void removeDrawer(final UUID id) {
        drawers.remove(id);
        bumpVersion();
    }

    public void removeDrawerAndHeal(final UUID id) {
        final Drawer drawer = drawers.get(id);
        if (drawer == null) return;
        final List<Drawer.Held> held = drawer.held();
        final List<Drawer.Link> makers = new ArrayList<>(), users = new ArrayList<>();
        for (final Drawer.Held h : held) (h.input() ? users : makers).add(h.link());
        removeDrawer(id);
        if (!makers.isEmpty() && !users.isEmpty()) {
            final List<Drawer.Link[]> pairs = new ArrayList<>();
            if (makers.size() == 1 || users.size() == 1) {
                for (final Drawer.Link m : makers) {
                    for (final Drawer.Link u : users) pairs.add(new Drawer.Link[] { m, u });
                }
            } else if (oneCard(makers) && oneCard(users)) {
                for (int i = 0; i < Math.min(makers.size(), users.size()); i++) {
                    pairs.add(new Drawer.Link[] { makers.get(i), users.get(i) });
                }
            }
            for (final Drawer.Link[] p : pairs) {
                final UUID from = p[0].nodeId(), to = p[1].nodeId();
                if (nodes.containsKey(from) && nodes.containsKey(to) && !from.equals(to)) {
                    addEdge(new Edge(UUID.randomUUID(), from, to, p[0].portIndex(), p[1].portIndex()));
                }
            }
            return;
        }
        final Drawer.Rule rule = drawer.effectiveRule();
        if (held.size() != 1
                || drawer.getKind() == Drawer.Kind.BUFFER
                || (rule != Drawer.Rule.AT_LEAST && rule != Drawer.Rule.EXACTLY)
                || !(drawer.getRate() > 0)) {
            return;
        }
        final Drawer.Held port = held.get(0);
        final Node node = nodes.get(port.link().nodeId());
        if (node == null
                || node.isMachineCountFixed()
                || !node.targetOutputRates.isEmpty()
                || !node.targetInputRates.isEmpty()) {
            return;
        }
        (port.input() ? node.targetInputRates : node.targetOutputRates)
                .put(port.link().portIndex(), drawer.getRate());
        bumpVersion();
    }

    private static boolean oneCard(final List<Drawer.Link> links) {
        for (final Drawer.Link l : links) {
            if (!l.nodeId().equals(links.get(0).nodeId())) return false;
        }
        return true;
    }

    public boolean linkDrawer(final UUID drawerId, final Drawer.Link link) {
        final Drawer drawer = drawers.get(drawerId);
        if (drawer == null) return false;
        final boolean input = drawer.getKind().linksInputs();
        releasePort(drawer, link, input);
        drawer.addLink(link);
        bumpVersion();
        return true;
    }

    public boolean linkDrawerPort(final UUID drawerId, final Drawer.Link link, final boolean input) {
        final Drawer drawer = drawers.get(drawerId);
        if (drawer == null || (drawer.getKind() == Drawer.Kind.TRASH && input)) return false;
        releasePort(drawer, link, input);
        drawer.addPort(link, input);
        bumpVersion();
        return true;
    }

    public boolean unlinkDrawerPort(final UUID drawerId, final Drawer.Link link, final boolean input) {
        final Drawer drawer = drawers.get(drawerId);
        if (drawer == null || !drawer.removePort(link, input)) return false;
        bumpVersion();
        return true;
    }

    public boolean unlinkDrawer(final UUID drawerId, final Drawer.Link link) {
        final Drawer drawer = drawers.get(drawerId);
        if (drawer == null || !drawer.removePort(link, drawer.getKind().linksInputs())) return false;
        bumpVersion();
        return true;
    }

    @Nullable
    public Drawer drawerAt(final UUID nodeId, final int portIndex, final boolean input) {
        for (final Drawer drawer : drawers.values()) {
            if (drawer.holds(nodeId, portIndex, input)) return drawer;
        }
        return null;
    }

    private void releasePort(final Drawer keeper, final Drawer.Link link, final boolean input) {
        for (final Drawer other : drawers.values()) {
            if (other != keeper && other.holds(link.nodeId(), link.portIndex(), input)) {
                other.removePort(link, input);
            }
        }
    }

    public BalanceResult balance() {
        if (solvedAt != solveVersion) {
            Plan.getInstance().getSummary().recompute(this);
            solvedAt = solveVersion;
            boundaryView = null;
        }
        return Plan.getInstance().getSummary().balance();
    }

    public List<BalanceView.Boundary> boundary() {
        balance();
        if (boundaryView == null) boundaryView = BalanceView.boundary(this);
        return boundaryView;
    }

    public Collection<Node> getNodes() {
        return nodes.values();
    }

    public void addNode(final Node node) {
        nodes.put(node.id, node);
        bumpVersion();
    }

    public Collection<Edge> getEdges() {
        return edges.values();
    }

    public void addEdge(final Edge edge) {
        edges.values().removeIf(
                e -> e.sourceNodeId.equals(edge.sourceNodeId)
                        && e.sourceOutputIndex == edge.sourceOutputIndex
                        && e.targetNodeId.equals(edge.targetNodeId)
                        && e.targetInputIndex == edge.targetInputIndex);
        edges.put(edge.id, edge);
        bumpVersion();
    }

    public void addEdgesLoaded(final List<Edge> loaded) {
        final Map<String, UUID> byPorts = new HashMap<>();
        for (final Edge e : edges.values()) byPorts.put(ports(e), e.id);
        for (final Edge e : loaded) {
            final UUID was = byPorts.put(ports(e), e.id);
            if (was != null) edges.remove(was);
            edges.put(e.id, e);
        }
        bumpVersion();
    }

    private static String ports(final Edge e) {
        return e.sourceNodeId + ">" + e.sourceOutputIndex + ">" + e.targetNodeId + ">" + e.targetInputIndex;
    }

    public void addDrawersLoaded(final List<Drawer> loaded) {
        final Map<String, Drawer> holder = new HashMap<>();
        for (final Drawer d : drawers.values()) {
            for (final Drawer.Link l : d.getLinks()) holder.put(held(d.getKind(), l), d);
            for (final Drawer.Link l : d.getTakers()) holder.put(held(true, l), d);
        }
        for (final Drawer d : loaded) {
            drawers.put(d.getId(), d);
            final boolean input = d.getKind().linksInputs();
            for (final Drawer.Link l : new ArrayList<>(d.getLinks())) {
                final Drawer other = holder.put(held(input, l), d);
                if (other != null && other != d) other.removePort(l, input);
            }
            for (final Drawer.Link l : new ArrayList<>(d.getTakers())) {
                final Drawer other = holder.put(held(true, l), d);
                if (other != null && other != d) other.removePort(l, true);
            }
        }
        bumpVersion();
    }

    public void linkDrawersLoaded(final List<LoadedLink> loaded) {
        if (loaded.isEmpty()) return;
        final Map<String, Drawer> holder = new HashMap<>();
        for (final Drawer d : drawers.values()) {
            for (final Drawer.Held h : d.held()) holder.put(held(h.input(), h.link()), d);
        }
        final Set<Drawer> buffers = new HashSet<>();
        for (final LoadedLink e : loaded) {
            final Drawer d = drawers.get(e.drawer());
            if (d == null || !d.takesSide(e.input())) continue;
            final Drawer other = holder.put(held(e.input(), e.link()), d);
            if (other != null && other != d) other.removePort(e.link(), e.input());
            d.addPort(e.link(), e.input());
            if (d.isBuffer()) buffers.add(d);
        }
        for (final Drawer d : buffers) d.sanitize();
        bumpVersion();
    }

    public record LoadedLink(UUID drawer, Drawer.Link link, boolean input) {}

    private static String held(final Drawer.Kind kind, final Drawer.Link l) {
        return held(kind.linksInputs(), l);
    }

    private static String held(final boolean input, final Drawer.Link l) {
        return input + ">" + l.nodeId() + ">" + l.portIndex();
    }

    public void removeEdge(final UUID id) {
        edges.remove(id);
        bumpVersion();
    }

    public int findCompatibleInput(final Node src, final int srcOutIdx, final Node dst) {
        if (src == dst || srcOutIdx < 0 || srcOutIdx >= src.outputs.size()) return -1;
        final Port<?> out = src.outputs.get(srcOutIdx);
        for (int i = 0; i < dst.inputs.size(); i++) {
            if (out.canConnect(dst.inputs.get(i))) return i;
        }
        return -1;
    }

    public void removeGroup(final UUID id) {
        groups.remove(id);
        bumpVersion();
    }

    public Collection<Group> getGroups() {
        return groups.values();
    }

    public Collection<Note> getNotes() {
        return notes.values();
    }
}
