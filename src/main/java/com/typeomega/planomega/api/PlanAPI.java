/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/api/PlanAPI.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.api;

import com.typeomega.planomega.PlanOmega;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Plan;
import com.typeomega.planomega.data.flowchart.Serializer;
import com.typeomega.planomega.data.flowchart.UndoHistory;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class PlanAPI {

    private PlanAPI() {}

    @NotNull
    public static Graph getActiveGraph() {
        return Plan.getActiveGraph();
    }

    public static UndoHistory undoHistory() {
        return undoHistory(getActiveGraph());
    }

    public static UndoHistory undoHistory(final Graph graph) {
        return Plan.getInstance().history(graph);
    }

    public static void recordEdit(final Graph graph, final Runnable edit) {
        final UndoHistory history = undoHistory(graph);
        final String before = history.beginEdit(graph);
        edit.run();
        if (history.commitEdit(before, graph)) graph.touchLayout();
    }

    public static void copyToClipboard(final Graph graph) {
        Minecraft.getInstance().keyboardHandler.setClipboard(Serializer.encodeShared(graph));
    }

    @Nullable
    public static Graph importFromClipboard() {
        final String data = Minecraft.getInstance().keyboardHandler.getClipboard();
        if (data == null || data.isEmpty()) return null;
        try {
            return Serializer.decode(data);
        } catch (final Exception e) {
            return null;
        }
    }

    public static File getSaveFile() {
        final File gameDir = Minecraft.getInstance().gameDirectory;
        final File dir = new File(gameDir, "planomega");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return new File(dir, "plans.json");
    }

    public static void save() {
        if (Plan.sandboxed()) return;
        final Plan plan = Plan.loaded();
        if (plan == null) return;
        try {
            final File saveFile = getSaveFile();
            final String encoded = Serializer.encodePlan(plan);
            Files.writeString(saveFile.toPath(), encoded, StandardCharsets.UTF_8);
        } catch (final Exception e) {
            PlanOmega.LOGGER.error("Failed to save PlanOmega plans", e);
        }
    }
}
