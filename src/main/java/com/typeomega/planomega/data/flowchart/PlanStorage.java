package com.typeomega.planomega.data.flowchart;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.jetbrains.annotations.Nullable;

/**
 * Pure-Java atomic save and corruption-safe load / legacy v1 discovery for {@link Plan}.
 */
public final class PlanStorage {

    private static final Logger LOG = Logger.getLogger(PlanStorage.class.getName());

    private PlanStorage() {}

    public static void saveTo(final Plan plan, final Path target) throws IOException {
        final Path parent = target.getParent();
        if (parent != null) Files.createDirectories(parent);
        final String encoded = Serializer.encodePlan(plan);
        final Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        Files.writeString(tmp, encoded, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (final AtomicMoveNotSupportedException ignored) {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    @Nullable
    public static Plan loadFrom(final Path saveFile, @Nullable final Path legacyPlansDir) {
        if (Files.isRegularFile(saveFile)) {
            try {
                final String data = Files.readString(saveFile, StandardCharsets.UTF_8);
                return Serializer.decodePlan(data);
            } catch (final Exception e) {
                backupCorrupt(saveFile, e);
                return null;
            }
        }
        if (legacyPlansDir != null && Files.isDirectory(legacyPlansDir)) {
            return migrateLegacyDir(legacyPlansDir);
        }
        return null;
    }

    private static void backupCorrupt(final Path saveFile, final Exception cause) {
        // EN: Preserve unreadable saves in a timestamped .bak before returning null so data is never lost.
        // PT: Preserva saves ilegíveis em um .bak com timestamp antes de retornar null para nunca perder dados.
        // ZH: 返回 null 前将无法读取的存档备份为带时间戳的 .bak 文件，避免玩家数据丢失。
        final Path backup = saveFile.resolveSibling(
                saveFile.getFileName() + ".corrupt." + System.currentTimeMillis() + ".bak");
        try {
            Files.copy(saveFile, backup, StandardCopyOption.REPLACE_EXISTING);
            LOG.log(Level.WARNING, "Failed to load '" + saveFile + "'; backed up to '" + backup + "'", cause);
        } catch (final IOException ioEx) {
            LOG.log(Level.WARNING, "Failed to load '" + saveFile + "' and could not write backup", cause);
        }
    }

    @Nullable
    private static Plan migrateLegacyDir(final Path legacyDir) {
        try (final Stream<Path> stream = Files.list(legacyDir)) {
            final List<Path> files = stream
                    .filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".json"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
            if (files.isEmpty()) return null;
            final Plan plan = Plan.createForTest();
            plan.getGraphs().clear();
            for (final Path file : files) {
                try {
                    final String raw = Files.readString(file, StandardCharsets.UTF_8);
                    final Plan decoded = Serializer.decodePlan(raw);
                    plan.getGraphs().addAll(decoded.getGraphs());
                } catch (final Exception e) {
                    LOG.log(Level.WARNING, "Skipping unreadable legacy plan '" + file + "'", e);
                }
            }
            if (plan.getGraphs().isEmpty()) return null;
            plan.setActiveIndex(0);
            return plan;
        } catch (final IOException e) {
            LOG.log(Level.WARNING, "Could not scan legacy plans directory '" + legacyDir + "'", e);
            return null;
        }
    }
}
