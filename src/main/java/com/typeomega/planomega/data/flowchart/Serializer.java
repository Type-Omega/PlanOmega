/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/Serializer.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.typeomega.planomega.data.MachineConfig;
import com.typeomega.planomega.data.MachineProfile;
import com.typeomega.planomega.data.MachineProfileRegistry;
import com.typeomega.planomega.data.SettingDef;
import com.typeomega.planomega.data.flowchart.balancer.BalanceMode;
import com.typeomega.planomega.data.flowchart.balancer.ChoiceKey;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.jetbrains.annotations.NotNull;

/**
 * Versioned JSON + GZIP/Base64 serializer for {@link Plan} and {@link Graph}.
 */
public final class Serializer {

    private static final Logger LOG = Logger.getLogger(Serializer.class.getName());

    public static final int FORMAT_VERSION = 2;

    public static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .enableComplexMapKeySerialization()
            .create();

    private Serializer() {}

    @NotNull
    public static String encode(final Graph graph) {
        return encode(graph, true);
    }

    @NotNull
    public static String encodeShared(final Graph graph) {
        return encode(graph, false);
    }

    @NotNull
    private static String encode(final Graph graph, final boolean pictures) {
        try {
            final String json = GSON.toJson(graphToJson(graph, pictures));
            final ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (final GZIPOutputStream gzip = new GZIPOutputStream(baos);
                    final OutputStreamWriter writer = new OutputStreamWriter(gzip, StandardCharsets.UTF_8)) {
                writer.write(json);
            }
            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (final Exception e) {
            throw new RuntimeException("Failed to encode flowchart", e);
        }
    }

    @NotNull
    public static Graph decode(final String data) {
        try {
            final byte[] bytes = Base64.getDecoder().decode(data);
            final ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
            final StringBuilder json = new StringBuilder();
            try (final GZIPInputStream gzip = new GZIPInputStream(bais);
                    final InputStreamReader reader = new InputStreamReader(gzip, StandardCharsets.UTF_8)) {
                final char[] buf = new char[4096];
                int len;
                while ((len = reader.read(buf)) != -1) {
                    json.append(buf, 0, len);
                }
            }
            final JsonObject root = GSON.fromJson(json.toString(), JsonObject.class);
            return jsonToGraph(root);
        } catch (final Exception e) {
            throw new RuntimeException("Failed to decode flowchart", e);
        }
    }

    @NotNull
    public static String encodePlan(final Plan plan) {
        final JsonObject root = new JsonObject();
        root.addProperty("formatVersion", FORMAT_VERSION);
        root.addProperty("activeIndex", plan.getActiveIndex());
        root.addProperty("snapToGrid", plan.isSnapToGrid());
        final JsonArray arr = new JsonArray();
        for (final Graph g : plan.getGraphs()) {
            final JsonObject slot = new JsonObject();
            slot.addProperty("slot", g.slot().toString());
            slot.addProperty("name", g.getName());
            slot.addProperty("open", g.isOpen());
            slot.addProperty("lastOpen", g.getLastOpen());
            if (g.getUnreadable() != null && g.nodes.isEmpty()) {
                slot.addProperty("data", g.getUnreadable());
            } else {
                slot.addProperty("data", encode(g));
            }
            arr.add(slot);
        }
        root.add("graphs", arr);
        return GSON.toJson(root);
    }

    @NotNull
    public static Plan decodePlan(final String jsonStr) {
        final JsonObject root = GSON.fromJson(jsonStr, JsonObject.class);
        if (root == null) {
            throw new IllegalArgumentException("Empty or invalid PlanOmega save JSON");
        }
        final Plan plan = newPlan();
        if (root.has("formatVersion")) {
            final int ver = root.get("formatVersion").getAsBigDecimal().intValueExact();
            if (ver < 1 || ver > FORMAT_VERSION) {
                throw new IllegalArgumentException("Unsupported PlanOmega save formatVersion: " + ver);
            }
            decodeGraphsArray(root, plan);
        } else if (root.has("schemaVersion") || root.has("nodes")) {
            if (root.has("schemaVersion") && root.get("schemaVersion").getAsBigDecimal().intValueExact() != 1) {
                throw new IllegalArgumentException("Unsupported legacy schemaVersion");
            }
            if (!root.has("nodes") || !root.get("nodes").isJsonArray()) {
                throw new IllegalArgumentException("Legacy save requires a nodes array");
            }
            plan.getGraphs().add(LegacyPlanMigration.migrateSchemaV1(root));
        } else if (root.has("graphs")) {
            decodeGraphsArray(root, plan);
        } else {
            throw new IllegalArgumentException("Unrecognized PlanOmega save format");
        }

        if (plan.getGraphs().isEmpty()) {
            plan.getGraphs().add(new Graph("Plan 1"));
        }
        final int requested = root.has("activeIndex") ? root.get("activeIndex").getAsInt() : 0;
        final int clamped = Math.max(0, Math.min(plan.getGraphs().size() - 1, requested));
        plan.setSnapToGrid(root.has("snapToGrid") && root.get("snapToGrid").getAsBoolean());
        plan.setActiveIndex(clamped);
        return plan;
    }

    private static void decodeGraphsArray(final JsonObject root, final Plan plan) {
        if (!root.has("graphs") || !root.get("graphs").isJsonArray()) {
            throw new IllegalArgumentException("Plan save requires a graphs array");
        }
        for (final JsonElement el : root.getAsJsonArray("graphs")) {
            final JsonObject slot = el.getAsJsonObject();
            final String name = slot.has("name") ? slot.get("name").getAsString() : "Plan";
            final JsonElement payload = slot.get("data");
            if (payload == null || !payload.isJsonPrimitive() || !payload.getAsJsonPrimitive().isString()) {
                throw new IllegalArgumentException("Plan slot requires a string payload");
            }
            final String data = payload.getAsString();
            Graph g;
            try {
                g = decode(data);
            } catch (final RuntimeException e) {
                LOG.log(Level.WARNING, "Could not decode slot '" + name + "'; keeping raw data", e);
                g = new Graph(name);
                g.setUnreadable(data);
            }
            if (slot.has("slot")) {
                try {
                    g.setSlot(UUID.fromString(slot.get("slot").getAsString()));
                } catch (final IllegalArgumentException ignored) {}
            }
            g.setName(name);
            if (slot.has("open")) g.setOpen(slot.get("open").getAsBoolean());
            if (slot.has("lastOpen")) g.setLastOpen(slot.get("lastOpen").getAsLong());
            plan.getGraphs().add(g);
        }
    }

    private static Plan newPlan() {
        try {
            final var ctor = Plan.class.getDeclaredConstructor();
            ctor.setAccessible(true);
            return ctor.newInstance();
        } catch (final Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static JsonObject graphToJson(final Graph graph, final boolean pictures) {
        final JsonObject root = new JsonObject();
        root.addProperty("formatVersion", FORMAT_VERSION);
        root.addProperty("slot", graph.slot().toString());
        root.addProperty("name", graph.getName());
        root.addProperty("zoom", graph.getZoom());
        root.addProperty("panX", graph.getPanX());
        root.addProperty("panY", graph.getPanY());
        root.addProperty("snapToGrid", graph.isSnapToGrid());
        root.addProperty("balanceMode", graph.getBalanceMode().name());
        if (!graph.getDescription().isEmpty()) root.addProperty("description", graph.getDescription());
        if (graph.getIcon() != null) root.addProperty("icon", graph.getIcon());

        final JsonArray nodesArr = new JsonArray();
        for (final Node n : graph.getNodes()) {
            nodesArr.add(nodeToJson(n));
        }
        root.add("nodes", nodesArr);

        final JsonArray edgesArr = new JsonArray();
        for (final Edge e : graph.getEdges()) {
            final JsonObject eo = new JsonObject();
            eo.addProperty("id", e.id.toString());
            eo.addProperty("sourceNodeId", e.sourceNodeId.toString());
            eo.addProperty("targetNodeId", e.targetNodeId.toString());
            eo.addProperty("sourceOutputIndex", e.sourceOutputIndex);
            eo.addProperty("targetInputIndex", e.targetInputIndex);
            if (!e.waypoints.isEmpty()) eo.add("waypoints", Waypoints.toJson(e.waypoints));
            edgesArr.add(eo);
        }
        root.add("edges", edgesArr);

        final JsonArray drawersArr = new JsonArray();
        for (final Drawer d : graph.getDrawers()) {
            drawersArr.add(drawerToJson(d));
        }
        root.add("drawers", drawersArr);

        final JsonArray notesArr = new JsonArray();
        for (final Note n : graph.getNotes()) {
            notesArr.add(GSON.toJsonTree(n));
        }
        root.add("notes", notesArr);

        final JsonArray bgArr = new JsonArray();
        for (final BoardGroup bg : graph.boardGroups.values()) {
            bgArr.add(GSON.toJsonTree(bg));
        }
        root.add("boardGroups", bgArr);

        return root;
    }

    private static JsonObject nodeToJson(final Node n) {
        final JsonObject no = new JsonObject();
        no.addProperty("id", n.id.toString());
        no.addProperty("x", n.x);
        no.addProperty("y", n.y);
        if (n.group != null) no.addProperty("group", n.group.toString());
        no.addProperty("machineName", n.machineName);
        no.addProperty("recipeId", n.recipeId);
        no.addProperty("recipeTypeId", n.recipeTypeId);
        no.addProperty("machineCountFixed", n.isMachineCountFixed());
        if (n.isMachineCountExact()) no.addProperty("machineCountExact", true);
        if (n.powerSource != null) {
            no.addProperty("powerSource", n.powerSource);
            no.add("powerSettings", GSON.toJsonTree(n.powerSettings));
        }
        if (!n.targetOutputRates.isEmpty()) no.add("targetOutputRates", GSON.toJsonTree(n.targetOutputRates));
        if (!n.targetInputRates.isEmpty()) no.add("targetInputRates", GSON.toJsonTree(n.targetInputRates));
        if (!n.inputPicks.isEmpty()) no.add("inputPicks", GSON.toJsonTree(n.inputPicks));
        final JsonObject cfg = new JsonObject();
        cfg.addProperty("profileId", n.machineConfig.profileId);
        cfg.add("settings", GSON.toJsonTree(n.machineConfig.settings));
        no.add("machineConfig", cfg);
        return no;
    }

    private static JsonObject drawerToJson(final Drawer d) {
        final JsonObject o = new JsonObject();
        o.addProperty("id", d.getId().toString());
        o.addProperty("x", d.getX());
        o.addProperty("y", d.getY());
        o.addProperty("kind", d.getKind().name());
        o.addProperty("rule", d.getRule().name());
        o.addProperty("rate", d.getRate());
        o.addProperty("resourceKey", d.getResourceKey());
        o.addProperty("label", d.getLabel());
        if (d.getGroup() != null) o.addProperty("group", d.getGroup().toString());
        o.add("links", linksToJson(d.getLinks()));
        if (!d.getTakers().isEmpty()) o.add("takers", linksToJson(d.getTakers()));
        return o;
    }

    private static JsonArray linksToJson(final List<Drawer.Link> links) {
        final JsonArray arr = new JsonArray();
        for (final Drawer.Link l : links) {
            final JsonObject lo = new JsonObject();
            lo.addProperty("nodeId", l.nodeId().toString());
            lo.addProperty("portIndex", l.portIndex());
            if (!l.waypoints().isEmpty()) lo.add("waypoints", Waypoints.toJson(l.waypoints()));
            arr.add(lo);
        }
        return arr;
    }

    public static Graph jsonToGraph(final JsonObject root) {
        if (root.has("formatVersion")) {
            final int version = root.get("formatVersion").getAsBigDecimal().intValueExact();
            if (version < 1 || version > FORMAT_VERSION) {
                throw new IllegalArgumentException("Unsupported graph formatVersion: " + version);
            }
        }
        if (!root.has("nodes") || !root.get("nodes").isJsonArray()) {
            throw new IllegalArgumentException("Graph requires a nodes array");
        }
        for (final String field : List.of("edges", "drawers", "notes", "boardGroups")) {
            if (root.has(field) && !root.get(field).isJsonArray()) {
                throw new IllegalArgumentException("Graph requires an array for " + field);
            }
        }
        final Graph g = new Graph(root.has("name") ? root.get("name").getAsString() : "");
        if (root.has("slot")) {
            try {
                g.setSlot(UUID.fromString(root.get("slot").getAsString()));
            } catch (final IllegalArgumentException ignored) {}
        }
        if (root.has("zoom")) g.setZoom(root.get("zoom").getAsFloat());
        if (root.has("panX")) g.setPanX(root.get("panX").getAsFloat());
        if (root.has("panY")) g.setPanY(root.get("panY").getAsFloat());
        if (root.has("snapToGrid")) g.setSnapToGrid(root.get("snapToGrid").getAsBoolean());
        if (root.has("balanceMode")) {
            try {
                g.setBalanceMode(BalanceMode.valueOf(root.get("balanceMode").getAsString()));
            } catch (final IllegalArgumentException ignored) {}
        }
        if (root.has("description")) g.setDescription(root.get("description").getAsString());
        if (root.has("icon")) g.setIcon(root.get("icon").getAsString());

        if (root.has("nodes") && root.get("nodes").isJsonArray()) {
            for (final JsonElement el : root.getAsJsonArray("nodes")) {
                final Node n = jsonToNode(el.getAsJsonObject());
                g.nodes.put(n.id, n);
            }
        }
        if (root.has("edges") && root.get("edges").isJsonArray()) {
            final List<Edge> edges = new ArrayList<>();
            for (final JsonElement el : root.getAsJsonArray("edges")) {
                final JsonObject eo = el.getAsJsonObject();
                final Edge e = new Edge(
                        UUID.fromString(eo.get("id").getAsString()),
                        UUID.fromString(eo.get("sourceNodeId").getAsString()),
                        UUID.fromString(eo.get("targetNodeId").getAsString()),
                        eo.get("sourceOutputIndex").getAsInt(),
                        eo.get("targetInputIndex").getAsInt());
                if (eo.has("waypoints")) e.waypoints = Waypoints.fromJson(eo.get("waypoints"));
                edges.add(e);
            }
            g.addEdgesLoaded(edges);
        }
        if (root.has("drawers") && root.get("drawers").isJsonArray()) {
            final List<Drawer> drawers = new ArrayList<>();
            for (final JsonElement el : root.getAsJsonArray("drawers")) {
                drawers.add(jsonToDrawer(el.getAsJsonObject()));
            }
            g.addDrawersLoaded(drawers);
        }
        if (root.has("notes") && root.get("notes").isJsonArray()) {
            for (final JsonElement el : root.getAsJsonArray("notes")) {
                final Note n = GSON.fromJson(el, Note.class);
                if (n != null && n.getId() != null) g.notes.put(n.getId(), n);
            }
        }
        if (root.has("boardGroups") && root.get("boardGroups").isJsonArray()) {
            for (final JsonElement el : root.getAsJsonArray("boardGroups")) {
                final BoardGroup bg = GSON.fromJson(el, BoardGroup.class);
                if (bg != null && bg.getId() != null) g.boardGroups.put(bg.getId(), bg);
            }
        }
        Groups.sanitize(g);
        return g;
    }

    private static Node jsonToNode(final JsonObject no) {
        final UUID id = UUID.fromString(no.get("id").getAsString());
        final int x = no.get("x").getAsInt();
        final int y = no.get("y").getAsInt();
        final Node n = new Node(id, x, y);
        if (no.has("group")) n.group = UUID.fromString(no.get("group").getAsString());
        if (no.has("machineName")) n.machineName = no.get("machineName").getAsString();
        if (no.has("recipeId")) n.recipeId = no.get("recipeId").getAsString();
        if (no.has("recipeTypeId")) n.recipeTypeId = no.get("recipeTypeId").getAsString();
        if (no.has("powerSource")) {
            n.powerSource = no.get("powerSource").getAsString();
            if (no.has("powerSettings")) {
                for (final var e : no.getAsJsonObject("powerSettings").entrySet()) {
                    n.powerSettings.put(e.getKey(), e.getValue().getAsString());
                }
            }
        }
        if (no.has("machineConfig")) {
            final JsonObject cfg = no.getAsJsonObject("machineConfig");
            if (cfg.has("profileId")) n.machineConfig.profileId = cfg.get("profileId").getAsString();
            final MachineProfile profile = MachineProfileRegistry.get(n.machineConfig.profileId);
            if (profile != null) {
                for (final SettingDef<?> def : profile.settings()) {
                    n.machineConfig.settings.putIfAbsent(def.key, def.defaultValue);
                }
            }
            if (cfg.has("settings")) {
                for (final var e : cfg.getAsJsonObject("settings").entrySet()) {
                    n.machineConfig.settings.put(e.getKey(), coerceSetting(profile, e.getKey(), e.getValue()));
                }
            }
        }
        n.setMachineCountFixed(no.has("machineCountFixed") && no.get("machineCountFixed").getAsBoolean());
        n.setMachineCountExact(no.has("machineCountExact") && no.get("machineCountExact").getAsBoolean());
        if (no.has("targetOutputRates")) {
            for (final var e : no.getAsJsonObject("targetOutputRates").entrySet()) {
                n.targetOutputRates.put(Integer.parseInt(e.getKey()), e.getValue().getAsDouble());
            }
        }
        if (no.has("targetInputRates")) {
            for (final var e : no.getAsJsonObject("targetInputRates").entrySet()) {
                n.targetInputRates.put(Integer.parseInt(e.getKey()), e.getValue().getAsDouble());
            }
        }
        if (no.has("inputPicks")) {
            for (final var e : no.getAsJsonObject("inputPicks").entrySet()) {
                n.inputPicks.put(Integer.parseInt(e.getKey()), e.getValue().getAsString());
            }
        }
        n.initExtractor();
        n.refresh();
        return n;
    }

    private static Object coerceSetting(
            @org.jetbrains.annotations.Nullable final MachineProfile profile,
            final String key,
            final JsonElement val) {
        if (profile != null) {
            for (final SettingDef<?> def : profile.settings()) {
                if (def.key.equals(key)) {
                    if (def.type == Integer.class) return val.getAsInt();
                    if (def.type == Boolean.class) return val.getAsBoolean();
                    if (def.type == String.class) return val.getAsString();
                }
            }
        }
        if (val.isJsonPrimitive()) {
            final var p = val.getAsJsonPrimitive();
            if (p.isBoolean()) return p.getAsBoolean();
            if (p.isNumber()) return p.getAsInt();
            return p.getAsString();
        }
        return val.toString();
    }

    private static Drawer jsonToDrawer(final JsonObject o) {
        final UUID id = UUID.fromString(o.get("id").getAsString());
        final Drawer.Kind kind = Drawer.Kind.valueOf(o.get("kind").getAsString());
        final String rk = o.has("resourceKey") ? o.get("resourceKey").getAsString() : "";
        final Drawer d = new Drawer(id, kind, rk);
        if (o.has("x")) d.setX(o.get("x").getAsInt());
        if (o.has("y")) d.setY(o.get("y").getAsInt());
        if (o.has("rule")) d.setRule(Drawer.Rule.valueOf(o.get("rule").getAsString()));
        if (o.has("rate")) d.setRate(o.get("rate").getAsDouble());
        if (o.has("label")) d.setLabel(o.get("label").getAsString());
        if (o.has("group")) d.setGroup(UUID.fromString(o.get("group").getAsString()));
        if (o.has("links") && o.get("links").isJsonArray()) {
            for (final JsonElement el : o.getAsJsonArray("links")) {
                d.addLink(jsonToLink(el.getAsJsonObject()));
            }
        }
        if (o.has("takers") && o.get("takers").isJsonArray()) {
            for (final JsonElement el : o.getAsJsonArray("takers")) {
                d.addPort(jsonToLink(el.getAsJsonObject()), true);
            }
        }
        d.sanitize();
        return d;
    }

    private static Drawer.Link jsonToLink(final JsonObject lo) {
        final Drawer.Link link = new Drawer.Link(
                UUID.fromString(lo.get("nodeId").getAsString()),
                lo.get("portIndex").getAsInt());
        if (lo.has("waypoints")) {
            return link.withWaypoints(Waypoints.fromJson(lo.get("waypoints")));
        }
        return link;
    }
}
