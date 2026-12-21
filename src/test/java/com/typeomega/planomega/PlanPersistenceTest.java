package com.typeomega.planomega;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.flowchart.Drawer;
import com.typeomega.planomega.data.flowchart.Edge;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.Note;
import com.typeomega.planomega.data.flowchart.Plan;
import com.typeomega.planomega.data.flowchart.PlanStorage;
import com.typeomega.planomega.data.flowchart.Serializer;
import com.typeomega.planomega.harness.GtnhFlowLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlanPersistenceTest {

    @BeforeAll
    static void initProfiles() {
        GtnhFlowLoader.ensureDefaultMachineProfile();
    }

    @Test
    void roundTripSaveAndLoadPreservesGraphsNodesEdgesDrawersNotesAndSlots(@TempDir final Path dir)
            throws IOException {
        final Plan plan = Plan.createForTest();
        final Graph g1 = plan.getGraphs().get(0);
        g1.setName("Steel Line");
        final Node a = new Node(UUID.randomUUID(), 10, 20);
        a.machineName = "Macerator";
        a.recipeId = "gtceu:macerator/iron";
        final Node b = new Node(UUID.randomUUID(), 400, 20);
        b.machineName = "Blast Furnace";
        b.recipeId = "gtceu:electric_blast_furnace/steel";
        g1.addNode(a);
        g1.addNode(b);
        g1.addEdge(new Edge(UUID.randomUUID(), a.id, b.id, 0, 0));

        final Drawer d = new Drawer(Drawer.Kind.PRODUCT, "item:gtceu:steel_ingot");
        d.setTarget(Drawer.Rule.AT_LEAST, 10.0);
        d.addLink(new Drawer.Link(b.id, 0));
        g1.addDrawer(d);

        final Note note = new Note();
        note.setHeader("Notes");
        note.setText(List.of("Phase 1"));
        g1.notes.put(note.getId(), note);

        final Graph g2 = new Graph("Power");
        plan.getGraphs().add(g2);
        plan.setActiveIndex(1);

        final Path saveFile = dir.resolve("plans.json");
        PlanStorage.saveTo(plan, saveFile);

        final Plan loaded = PlanStorage.loadFrom(saveFile, null);
        assertNotNull(loaded);
        assertNull(Plan.loaded(), "decodePlan must not mutate global Plan singleton");
        assertEquals(2, loaded.getGraphs().size());
        assertEquals(1, loaded.getActiveIndex());

        final Graph lg1 = loaded.getGraphs().get(0);
        assertEquals("Steel Line", lg1.getName());
        assertEquals(g1.slot(), lg1.slot());
        assertEquals(2, lg1.nodes.size());
        assertEquals(1, lg1.edges.size());
        assertEquals(1, lg1.drawers.size());
        assertEquals(1, lg1.notes.size());
        assertEquals(g2.slot(), loaded.getGraphs().get(1).slot());
    }

    @Test
    void olderV2SaveWithoutSlotOrNewerSettingsSanitizesCleanly() {
        final Graph g = new Graph("Old V2");
        final Node n = new Node(UUID.randomUUID(), 5, 10);
        n.machineName = "Wiremill";
        g.addNode(n);

        final JsonObject root = new JsonObject();
        root.addProperty("formatVersion", 1);
        root.addProperty("activeIndex", 99);
        final JsonArray arr = new JsonArray();
        final JsonObject slot = new JsonObject();
        slot.addProperty("name", "Old V2");
        slot.addProperty("open", false);
        slot.addProperty("data", Serializer.encode(g));
        arr.add(slot);
        root.add("graphs", arr);

        final Plan decoded = Serializer.decodePlan(Serializer.GSON.toJson(root));
        assertEquals(1, decoded.getGraphs().size());
        assertEquals(0, decoded.getActiveIndex());
        assertTrue(decoded.getGraphs().get(0).isOpen());
        assertEquals(1, decoded.getGraphs().get(0).nodes.size());
        final Node loadedNode = decoded.getGraphs().get(0).nodes.values().iterator().next();
        assertEquals(1, loadedNode.machineConfig.getInt(Settings.MACHINES.key()));
    }

    @Test
    void legacySchemaV1MigratesViaDecodeAndDirectoryScan(@TempDir final Path dir) throws IOException {
        final String legacyJson = """
                {
                  "schemaVersion": 1,
                  "name": "Sulfuric Acid Demo",
                  "nodes": [
                    {
                      "type": "recipe",
                      "id": "node_so2",
                      "x": -300.0,
                      "y": -90.0,
                      "recipeId": "gtceu:chemical_reactor/sulfur_dioxide",
                      "recipeTypeId": "gtceu:chemical_reactor",
                      "title": "Sulfur Dioxide",
                      "inputs": [{ "id": "in_s" }],
                      "outputs": [{ "id": "out_so2" }],
                      "eut": 7,
                      "durationTicks": 60,
                      "tier": 1,
                      "coilTemp": 1800,
                      "parallelLimit": 4,
                      "targetRate": 100.0,
                      "targetPortId": "out_so2"
                    },
                    {
                      "type": "recipe",
                      "id": "node_so3",
                      "x": -30.0,
                      "y": -90.0,
                      "recipeId": "gtceu:chemical_reactor/sulfur_trioxide",
                      "recipeTypeId": "gtceu:chemical_reactor",
                      "title": "Sulfur Trioxide",
                      "inputs": [{ "id": "in_so2" }],
                      "outputs": [{ "id": "out_so3" }],
                      "eut": 7,
                      "durationTicks": 200,
                      "tier": 0
                    },
                    {
                      "type": "sticky_note",
                      "id": "note_1",
                      "x": 200.0,
                      "y": 50.0,
                      "title": "Tip",
                      "text": "Line 1\\nLine 2"
                    }
                  ],
                  "edges": [
                    {
                      "id": "edge_1",
                      "fromNodeId": "node_so2",
                      "fromPortId": "out_so2",
                      "toNodeId": "node_so3",
                      "toPortId": "in_so2"
                    }
                  ]
                }
                """;

        final Path legacyDir = dir.resolve("plans");
        Files.createDirectories(legacyDir);
        Files.writeString(legacyDir.resolve("_autosave.planomega.json"), legacyJson, StandardCharsets.UTF_8);

        final Plan migrated = PlanStorage.loadFrom(dir.resolve("plans.json"), legacyDir);
        assertNotNull(migrated);
        assertEquals(1, migrated.getGraphs().size());
        final Graph g = migrated.getGraphs().get(0);
        assertEquals("Sulfuric Acid Demo", g.getName());
        assertEquals(2, g.nodes.size());
        assertEquals(1, g.edges.size());
        assertEquals(1, g.notes.size());

        final Node so2 = g.nodes.values().stream()
                .filter(n -> "Sulfur Dioxide".equals(n.machineName))
                .findFirst()
                .orElseThrow();
        assertEquals("LV", so2.machineConfig.getString(Settings.VOLTAGE.key()));
        assertEquals(1800, so2.machineConfig.getInt(Settings.MACHINE_HEAT.key()));
        assertEquals(4, so2.machineConfig.getInt(Settings.PARALLELS.key()));
        assertEquals(100.0, so2.targetOutputRates.get(0));
    }

    @Test
    void corruptSaveCreatesBackupFileInsteadOfSilentDiscard(@TempDir final Path dir) throws IOException {
        final Path saveFile = dir.resolve("plans.json");
        Files.writeString(saveFile, "{ not valid json", StandardCharsets.UTF_8);

        final Plan loaded = PlanStorage.loadFrom(saveFile, null);
        assertNotNull(loaded);
        assertTrue(loaded.isRecoveryView());

        try (final Stream<Path> files = Files.list(dir)) {
            final long backups = files
                    .filter(p -> p.getFileName().toString().startsWith("plans.json.corrupt."))
                    .count();
            assertEquals(1, backups);
        }
    }
}
