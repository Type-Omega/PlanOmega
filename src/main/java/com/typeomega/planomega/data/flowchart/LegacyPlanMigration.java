package com.typeomega.planomega.data.flowchart;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.typeomega.planomega.data.MachineProfile;
import com.typeomega.planomega.data.MachineProfileRegistry;
import com.typeomega.planomega.data.SettingDef;
import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.provider.GTKeys;
import com.typeomega.planomega.machines.web.Tiers;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Pure-Java migration of pre-rewrite {@code schemaVersion: 1} PlanOmega saves into v2 {@link Graph}s.
 */
public final class LegacyPlanMigration {

    private static final String GT_PROFILE_ID = "gregtech:unified";

    private LegacyPlanMigration() {}

    public static Graph migrateSchemaV1(final JsonObject root) {
        final String name = root.has("name") ? root.get("name").getAsString() : "Plan 1";
        final Graph g = new Graph(name);
        if (root.has("description")) {
            g.setDescription(root.get("description").getAsString());
        }

        final Map<String, UUID> nodeIds = new HashMap<>();
        final Map<String, Map<String, Integer>> outPortIdx = new HashMap<>();
        final Map<String, Map<String, Integer>> inPortIdx = new HashMap<>();

        if (root.has("nodes") && root.get("nodes").isJsonArray()) {
            for (final JsonElement el : root.getAsJsonArray("nodes")) {
                if (!el.isJsonObject()) continue;
                final JsonObject o = el.getAsJsonObject();
                final String type = o.has("type") ? o.get("type").getAsString() : "recipe";
                final String rawId = o.has("id") ? o.get("id").getAsString() : UUID.randomUUID().toString();
                final UUID uuid = uuidFor(rawId);

                if ("sticky_note".equals(type)) {
                    final Note note = new Note(uuid);
                    note.setX(o.has("x") ? (int) Math.round(o.get("x").getAsDouble()) : 0);
                    note.setY(o.has("y") ? (int) Math.round(o.get("y").getAsDouble()) : 0);
                    if (o.has("width")) note.setWidth(o.get("width").getAsInt());
                    if (o.has("height")) note.setHeight(o.get("height").getAsInt());
                    if (o.has("title")) note.setHeader(o.get("title").getAsString());
                    if (o.has("text")) {
                        note.setText(Arrays.asList(o.get("text").getAsString().split("\n")));
                    }
                    g.notes.put(uuid, note);
                    continue;
                }

                if ("group".equals(type)) {
                    final BoardGroup bg = new BoardGroup(uuid);
                    bg.setX(o.has("x") ? (int) Math.round(o.get("x").getAsDouble()) : 0);
                    bg.setY(o.has("y") ? (int) Math.round(o.get("y").getAsDouble()) : 0);
                    if (o.has("width")) bg.setWidth(o.get("width").getAsInt());
                    if (o.has("height")) bg.setHeight(o.get("height").getAsInt());
                    if (o.has("title")) bg.setName(o.get("title").getAsString());
                    if (o.has("collapsed")) bg.setCollapsed(o.get("collapsed").getAsBoolean());
                    g.boardGroups.put(uuid, bg);
                    continue;
                }

                final int nx = o.has("x") ? (int) Math.round(o.get("x").getAsDouble()) : 0;
                final int ny = o.has("y") ? (int) Math.round(o.get("y").getAsDouble()) : 0;
                final Node n = new Node(uuid, nx, ny);
                nodeIds.put(rawId, uuid);

                if (o.has("title")) n.machineName = o.get("title").getAsString();
                if (o.has("recipeId")) n.recipeId = o.get("recipeId").getAsString();
                else if (o.has("baseRecipeId")) n.recipeId = o.get("baseRecipeId").getAsString();
                if (o.has("recipeTypeId")) n.recipeTypeId = o.get("recipeTypeId").getAsString();
                if (o.has("groupId")) n.group = uuidFor(o.get("groupId").getAsString());

                final boolean isGt = (n.recipeTypeId != null && n.recipeTypeId.startsWith("gtceu:"))
                        || (o.has("eut") && o.get("eut").getAsLong() > 0);
                if (isGt) {
                    n.machineConfig.profileId = GT_PROFILE_ID;
                    final MachineProfile prof = MachineProfileRegistry.get(GT_PROFILE_ID);
                    if (prof != null) {
                        for (final SettingDef<?> def : prof.settings()) {
                            n.machineConfig.settings.putIfAbsent(def.key, def.defaultValue);
                        }
                    }
                }
                if (o.has("tier")) {
                    final int tierIdx = Math.max(0, Math.min(Tiers.NAMES.length - 1, o.get("tier").getAsInt()));
                    n.machineConfig.settings.put(Settings.VOLTAGE.key(), Tiers.NAMES[tierIdx]);
                }
                if (o.has("coilTemp") && o.get("coilTemp").getAsInt() > 0) {
                    n.machineConfig.settings.put(Settings.MACHINE_HEAT.key(), o.get("coilTemp").getAsInt());
                    n.machineConfig.settings.put(Settings.GT_MULTIBLOCK.key(), true);
                }
                if (o.has("parallelLimit") && o.get("parallelLimit").getAsInt() > 1) {
                    n.machineConfig.settings.put(Settings.PARALLELS.key(), o.get("parallelLimit").getAsInt());
                    n.machineConfig.settings.put(Settings.GT_MULTIBLOCK.key(), true);
                }
                if (o.has("perfectOverclock") && o.get("perfectOverclock").getAsBoolean()) {
                    n.machineConfig.settings.put(Settings.PERFECT_OC.key(), true);
                }
                if (o.has("eut")) {
                    n.properties.put(GTKeys.EU_PER_TICK, Math.max(0L, o.get("eut").getAsLong()));
                }
                if (o.has("durationTicks") && o.get("durationTicks").getAsInt() > 0) {
                    n.machineConfig.settings.put(Settings.DURATION_TICKS.key(), o.get("durationTicks").getAsInt());
                }
                if (o.has("circuit")) {
                    n.properties.put(GTKeys.CIRCUIT, o.get("circuit").getAsInt());
                }

                final Map<String, Integer> inMap = indexPorts(o, "inputs");
                final Map<String, Integer> outMap = indexPorts(o, "outputs");
                inPortIdx.put(rawId, inMap);
                outPortIdx.put(rawId, outMap);

                if (o.has("targetRate") && o.get("targetRate").getAsDouble() > 0) {
                    int outIdx = 0;
                    if (o.has("targetPortId")) {
                        outIdx = outMap.getOrDefault(o.get("targetPortId").getAsString(), 0);
                    }
                    n.targetOutputRates.put(outIdx, o.get("targetRate").getAsDouble());
                }

                n.initExtractor();
                n.refresh();
                g.nodes.put(uuid, n);
            }
        }

        if (root.has("edges") && root.get("edges").isJsonArray()) {
            for (final JsonElement el : root.getAsJsonArray("edges")) {
                if (!el.isJsonObject()) continue;
                final JsonObject eo = el.getAsJsonObject();
                final String fromRaw = eo.has("fromNodeId") ? eo.get("fromNodeId").getAsString() : null;
                final String toRaw = eo.has("toNodeId") ? eo.get("toNodeId").getAsString() : null;
                if (fromRaw == null || toRaw == null) continue;
                final UUID fromId = nodeIds.get(fromRaw);
                final UUID toId = nodeIds.get(toRaw);
                if (fromId == null || toId == null || fromId.equals(toId)) continue;

                final int fromPort = eo.has("fromPortId")
                        ? outPortIdx.getOrDefault(fromRaw, Map.of()).getOrDefault(eo.get("fromPortId").getAsString(), 0)
                        : 0;
                final int toPort = eo.has("toPortId")
                        ? inPortIdx.getOrDefault(toRaw, Map.of()).getOrDefault(eo.get("toPortId").getAsString(), 0)
                        : 0;
                final UUID edgeId = eo.has("id") ? uuidFor(eo.get("id").getAsString()) : UUID.randomUUID();
                g.addEdge(new Edge(edgeId, fromId, toId, fromPort, toPort));
            }
        }
        return g;
    }

    private static Map<String, Integer> indexPorts(final JsonObject nodeObj, final String arrayKey) {
        final Map<String, Integer> map = new HashMap<>();
        if (!nodeObj.has(arrayKey) || !nodeObj.get(arrayKey).isJsonArray()) return map;
        int idx = 0;
        for (final JsonElement el : nodeObj.getAsJsonArray(arrayKey)) {
            if (el.isJsonObject() && el.getAsJsonObject().has("id")) {
                map.put(el.getAsJsonObject().get("id").getAsString(), idx);
            }
            idx++;
        }
        return map;
    }

    public static UUID uuidFor(final String rawId) {
        try {
            return UUID.fromString(rawId);
        } catch (final IllegalArgumentException ignored) {
            return UUID.nameUUIDFromBytes(rawId.getBytes(StandardCharsets.UTF_8));
        }
    }
}
