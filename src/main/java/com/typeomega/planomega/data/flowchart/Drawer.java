/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/Drawer.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

public class Drawer extends GraphData {

    public static final String TYPE = "drawer";

    public enum Kind {
        SOURCE,
        PRODUCT,
        BYPRODUCT,
        TRASH,
        BUFFER;

        public boolean linksInputs() {
            return this == SOURCE;
        }

        public boolean hasRule() {
            return this == SOURCE || this == PRODUCT || this == BUFFER;
        }

        public Kind next() {
            return switch (this) {
                case SOURCE -> SOURCE;
                case BUFFER -> BUFFER;
                case PRODUCT, BYPRODUCT -> TRASH;
                case TRASH -> PRODUCT;
            };
        }
    }

    public enum Rule {
        ANY,
        AT_LEAST,
        EXACTLY,
        AT_MOST
    }

    public static final class Link {

        private final UUID nodeId;
        private final int portIndex;
        @Nullable
        private final List<int[]> waypoints;

        public Link(final UUID nodeId, final int portIndex) {
            this(nodeId, portIndex, null);
        }

        private Link(final UUID nodeId, final int portIndex, @Nullable final List<int[]> waypoints) {
            this.nodeId = Objects.requireNonNull(nodeId, "nodeId");
            this.portIndex = portIndex;
            this.waypoints = waypoints;
        }

        public UUID nodeId() {
            return nodeId;
        }

        public int portIndex() {
            return portIndex;
        }

        public List<int[]> waypoints() {
            return waypoints == null ? List.of() : Collections.unmodifiableList(waypoints);
        }

        public Link withWaypoints(final List<int[]> points) {
            final List<int[]> clean = Waypoints.clean(points);
            return new Link(nodeId, portIndex, clean.isEmpty() ? null : new ArrayList<>(clean));
        }

        Link sanitized() {
            return waypoints == null ? this : withWaypoints(waypoints);
        }

        @Override
        public boolean equals(final Object o) {
            if (this == o) return true;
            if (!(o instanceof final Link other)) return false;
            return portIndex == other.portIndex && nodeId.equals(other.nodeId);
        }

        @Override
        public int hashCode() {
            return 31 * nodeId.hashCode() + portIndex;
        }

        @Override
        public String toString() {
            return nodeId + "#" + portIndex;
        }
    }

    private Kind kind = Kind.PRODUCT;
    private Rule rule = Rule.ANY;
    private double rate;
    private List<Link> links = new ArrayList<>();
    private List<Link> takers = new ArrayList<>();
    private String resourceKey = "";
    private String label = "";
    @Nullable
    private UUID group;

    public Drawer() {
        super(UUID.randomUUID());
    }

    public Drawer(final Kind kind, final String resourceKey) {
        this();
        this.kind = Objects.requireNonNull(kind, "kind");
        this.resourceKey = Objects.requireNonNull(resourceKey, "resourceKey");
        byproductToProduct();
    }

    public Drawer(final UUID id, final Kind kind, final String resourceKey) {
        super(id);
        this.kind = Objects.requireNonNull(kind, "kind");
        this.resourceKey = Objects.requireNonNull(resourceKey, "resourceKey");
        byproductToProduct();
    }

    @Override
    public String getType() {
        return TYPE;
    }

    public Kind getKind() {
        return kind;
    }

    public void setKind(final Kind kind) {
        Objects.requireNonNull(kind, "kind");
        if (kind.linksInputs() != this.kind.linksInputs()) links.clear();
        if (kind != Kind.BUFFER) takers.clear();
        this.kind = kind;
        byproductToProduct();
    }

    public List<Link> getTakers() {
        return Collections.unmodifiableList(takers);
    }

    public boolean addPort(final Link link, final boolean input) {
        Objects.requireNonNull(link, "link");
        if (kind == Kind.BUFFER) {
            final List<Link> side = input ? takers : links;
            if (side.contains(link)) return false;
            side.add(link);
            return true;
        }
        if (kind.linksInputs() == input) return addLink(link);
        if (kind == Kind.TRASH) return false;
        if (kind == Kind.SOURCE) {
            takers = new ArrayList<>(links);
            links = new ArrayList<>();
        }
        kind = Kind.BUFFER;
        (input ? takers : links).add(link);
        return true;
    }

    public boolean removePort(final Link link, final boolean input) {
        if (kind != Kind.BUFFER) return kind.linksInputs() == input && links.remove(link);
        final boolean removed = (input ? takers : links).remove(link);
        if (removed) settleBuffer();
        return removed;
    }

    private void settleBuffer() {
        if (kind != Kind.BUFFER) return;
        if (takers.isEmpty()) {
            kind = Kind.PRODUCT;
        } else if (links.isEmpty()) {
            kind = Kind.SOURCE;
            links = takers;
            takers = new ArrayList<>();
        }
    }

    private void byproductToProduct() {
        if (kind != Kind.BYPRODUCT) return;
        kind = Kind.PRODUCT;
        rule = Rule.ANY;
    }

    public Rule getRule() {
        return rule;
    }

    public void setRule(final Rule rule) {
        this.rule = Objects.requireNonNull(rule, "rule");
    }

    public double getRate() {
        return rate;
    }

    public void setRate(final double rate) {
        this.rate = Double.isFinite(rate) && rate > 0 ? rate : 0;
    }

    public void setTarget(final Rule rule, final double rate) {
        setRule(rule);
        setRate(rate);
    }

    public List<Link> getLinks() {
        return Collections.unmodifiableList(links);
    }

    public boolean addLink(final Link link) {
        Objects.requireNonNull(link, "link");
        if (links.contains(link)) return false;
        links.add(link);
        return true;
    }

    public boolean removeLink(final Link link) {
        return links.remove(link);
    }

    public boolean setWaypoints(final Link link, final boolean taker, final List<int[]> points) {
        final List<Link> side = taker && kind == Kind.BUFFER ? takers : links;
        final int at = side.indexOf(link);
        if (at < 0) return false;
        side.set(at, side.get(at).withWaypoints(points));
        return true;
    }

    public boolean removeLinksTo(final UUID nodeId) {
        final boolean any = links.removeIf(l -> l.nodeId().equals(nodeId))
                | takers.removeIf(l -> l.nodeId().equals(nodeId));
        if (any) settleBuffer();
        return any;
    }

    public boolean isLinked(final UUID nodeId, final int portIndex) {
        return links.contains(new Link(nodeId, portIndex));
    }

    public String getResourceKey() {
        return resourceKey;
    }

    public void setResourceKey(final String resourceKey) {
        this.resourceKey = Objects.requireNonNull(resourceKey, "resourceKey");
    }

    @Nullable
    public UUID getGroup() {
        return group;
    }

    public void setGroup(@Nullable final UUID group) {
        this.group = group;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(final String label) {
        this.label = Objects.requireNonNull(label, "label");
    }

    public Rule effectiveRule() {
        return kind.hasRule() ? rule : Rule.ANY;
    }

    public boolean isAnchor() {
        final Rule r = effectiveRule();
        return (r == Rule.AT_LEAST || r == Rule.EXACTLY) && rate > 0;
    }

    void sanitize() {
        if (kind == null) kind = Kind.PRODUCT;
        if (rule == null) rule = Rule.ANY;
        byproductToProduct();
        if (!Double.isFinite(rate) || rate < 0) rate = 0;
        if (resourceKey == null) resourceKey = "";
        if (label == null) label = "";
        final List<Link> clean = new ArrayList<>();
        if (links != null) {
            for (final Link link : links) {
                if (link != null && link.nodeId != null && !clean.contains(link)) {
                    clean.add(link.sanitized());
                }
            }
        }
        links = clean;
        final List<Link> cleanTakers = new ArrayList<>();
        if (takers != null && kind == Kind.BUFFER) {
            for (final Link link : takers) {
                if (link != null && link.nodeId != null && !cleanTakers.contains(link)) {
                    cleanTakers.add(link.sanitized());
                }
            }
        }
        takers = cleanTakers;
        if (kind == Kind.BUFFER && links.isEmpty() && takers.isEmpty()) {
            kind = Kind.PRODUCT;
        } else {
            settleBuffer();
        }
    }

    public boolean holds(final UUID nodeId, final int portIndex, final boolean input) {
        if (kind == Kind.BUFFER && input) return takers.contains(new Link(nodeId, portIndex));
        return kind.linksInputs() == input && isLinked(nodeId, portIndex);
    }

    public record Held(Link link, boolean input) {}

    public List<Held> held() {
        final boolean input = kind.linksInputs();
        final List<Held> out = new ArrayList<>(links.size() + takers.size());
        for (final Link l : links) out.add(new Held(l, input));
        for (final Link l : takers) out.add(new Held(l, true));
        return out;
    }

    public boolean isTaker(final Link link) {
        return takers.contains(link);
    }

    public boolean sideOf(final Link link) {
        return kind.linksInputs() || isTaker(link);
    }

    public boolean takesSide(final boolean input) {
        if (kind == Kind.BUFFER || kind.linksInputs() == input) return true;
        return kind != Kind.TRASH;
    }

    public boolean isBuffer() {
        return kind == Kind.BUFFER;
    }
}
