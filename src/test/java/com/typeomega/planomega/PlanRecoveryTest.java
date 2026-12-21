package com.typeomega.planomega;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.typeomega.planomega.data.flowchart.Plan;
import com.typeomega.planomega.data.flowchart.Serializer;
import com.typeomega.planomega.data.flowchart.PlanStorage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PlanRecoveryTest {
    @ParameterizedTest
    @ValueSource(strings = {
        "{\"formatVersion\":2}", "{\"formatVersion\":2,\"graphs\":{}}",
        "{\"formatVersion\":2,\"graphs\":null}", "{\"graphs\":[{\"name\":\"lost payload\"}]}",
        "{\"formatVersion\":2.5,\"graphs\":[]}", "{\"schemaVersion\":1.5,\"nodes\":[]}",
        "{\"schemaVersion\":1,\"nodes\":{}}", "{\"schemaVersion\":99,\"nodes\":[]}"
    })
    void editAndCloseCannotReplaceAnIncompatibleSave(String original, @TempDir Path dir) throws IOException {
        final Path file = Files.writeString(dir.resolve("plans.json"), original);
        final Plan loaded = PlanStorage.loadFrom(file, null);
        final Plan session = loaded == null ? Plan.createForTest() : loaded;
        session.renameSlot(0, "temporary edit");
        assertThrows(IOException.class, () -> PlanStorage.saveTo(session, file));
        assertEquals(original, Files.readString(file));
        try (var files = Files.list(dir)) {
            final Path backup = files.filter(p -> p.getFileName().toString().endsWith(".bak")).findFirst().orElseThrow();
            assertEquals(original, Files.readString(backup));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing closing brace {", "{\"formatVersion\":2,\"graphs\":[{\"data\":\"not a graph\"}]}"})
    void failedBackupDoesNotEnableOverwritingAfterDirectoryBecomesWritable(String original, @TempDir Path dir) throws IOException {
        assumeTrue(Files.getFileStore(dir).supportsFileAttributeView("posix"));
        final Path file = Files.writeString(dir.resolve("plans.json"), original);
        final var before = Files.getPosixFilePermissions(dir);
        final Plan loaded;
        try {
            Files.setPosixFilePermissions(dir, PosixFilePermissions.fromString("r-x------"));
            assumeFalse(Files.isWritable(dir));
            loaded = PlanStorage.loadFrom(file, null);
        } finally {
            Files.setPosixFilePermissions(dir, before);
        }
        final Plan session = loaded == null ? Plan.createForTest() : loaded;
        assertThrows(IOException.class, () -> PlanStorage.saveTo(session, file));
        assertEquals(original, Files.readString(file));
        try (var files = Files.list(dir)) {
            assertEquals(1, files.count());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"not a graph", "{\"formatVersion\":2,\"nodes\":{}}",
            "{\"formatVersion\":99,\"nodes\":[]}", "{\"formatVersion\":2,\"nodes\":[],\"edges\":{}}"})
    void survivingSlotsStayWritableOnlyWithBackupOfUnreadableSibling(String rawGraph, @TempDir Path dir) throws IOException {
        String payload = rawGraph;
        if (rawGraph.startsWith("{")) {
            final var bytes = new java.io.ByteArrayOutputStream();
            try (var gzip = new java.util.zip.GZIPOutputStream(bytes)) {
                gzip.write(rawGraph.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            payload = java.util.Base64.getEncoder().encodeToString(bytes.toByteArray());
        }
        final var json = Serializer.GSON.fromJson(
                Serializer.encodePlan(Plan.createForTest()), com.google.gson.JsonObject.class);
        final var slot = new com.google.gson.JsonObject();
        slot.addProperty("name", "Damaged");
        slot.addProperty("data", payload);
        json.getAsJsonArray("graphs").add(slot);
        final String original = json.toString();
        final Path file = Files.writeString(dir.resolve("plans.json"), original);
        final Plan plan = PlanStorage.loadFrom(file, null);
        assertNotNull(plan);
        assertEquals(payload, plan.getGraphs().get(1).getUnreadable());
        plan.renameSlot(0, "Survivor");
        plan.deleteSlot(1);
        PlanStorage.saveTo(plan, file);
        assertEquals("Survivor", PlanStorage.loadFrom(file, null).getGraphs().get(0).getName());
        try (var files = Files.list(dir)) {
            final Path backup = files.filter(p -> p.getFileName().toString().endsWith(".bak")).findFirst().orElseThrow();
            assertEquals(original, Files.readString(backup));
        }
    }

    @Test
    void failedWriteDoesNotDamageAValidOriginal(@TempDir Path dir) throws IOException {
        final String original = "{\"formatVersion\":2,\"graphs\":[]}";
        final Path file = Files.writeString(dir.resolve("plans.json"), original);
        final Plan plan = PlanStorage.loadFrom(file, null);
        assertNotNull(plan);
        Files.createDirectory(dir.resolve("plans.json.tmp"));
        assertThrows(IOException.class, () -> PlanStorage.saveTo(plan, file));
        assertEquals(original, Files.readString(file));
    }

    @Test
    void explicitlyEmptyListIsWritable(@TempDir Path dir) throws IOException {
        final Path file = Files.writeString(dir.resolve("plans.json"), "{\"formatVersion\":2,\"graphs\":[]}");
        final Plan plan = PlanStorage.loadFrom(file, null);
        assertNotNull(plan);
        assertTrue(plan.renameSlot(0, "First plan"));
        PlanStorage.saveTo(plan, file);
        assertEquals("First plan", PlanStorage.loadFrom(file, null).getGraphs().get(0).getName());
    }
}
