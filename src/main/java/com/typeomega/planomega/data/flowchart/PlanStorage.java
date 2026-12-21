package com.typeomega.planomega.data.flowchart;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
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
        if (plan.isRecoveryView()) throw new IOException("Recovery view cannot replace the original plan");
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
                final Plan decoded = Serializer.decodePlan(data);
                if (decoded.getGraphs().stream().anyMatch(slot -> slot.getUnreadable() != null)
                        && !backupCorrupt(saveFile, new IOException("Unreadable slot in otherwise recognizable plan"))) {
                    decoded.protectOriginal();
                }
                return decoded;
            } catch (final Exception e) {
                backupCorrupt(saveFile, e);
                return Plan.recoveryView();
            }
        }
        if (!Files.notExists(saveFile, LinkOption.NOFOLLOW_LINKS)) {
            return Plan.recoveryView();
        }
        if (legacyPlansDir != null && Files.isDirectory(legacyPlansDir)) {
            return migrateLegacyDir(legacyPlansDir);
        }
        return null;
    }

    private static boolean backupCorrupt(final Path saveFile, final Exception cause) {
        // EN: The original stays protected even if the independent recovery copy fails.
        // PT: O original continua protegido mesmo quando a cópia de recuperação falha.
        // ZH: 即使无法创建恢复副本，原文件也不会被覆盖。
        final Path backup = saveFile.resolveSibling(
                saveFile.getFileName() + ".corrupt." + UUID.randomUUID() + ".bak");
        try {
            final Path first = saveFile.resolveSibling(saveFile.getFileName() + ".corrupt.bak");
            if (Files.isRegularFile(first, LinkOption.NOFOLLOW_LINKS) && Files.mismatch(saveFile, first) == -1) return true;
            final Path copy = Files.notExists(first) ? first : backup;
            Files.copy(saveFile, copy);
            LOG.log(Level.WARNING, "Failed to load '" + saveFile + "'; backed up to '" + copy + "'", cause);
            return true;
        } catch (final IOException ioEx) {
            ioEx.addSuppressed(cause);
            LOG.log(Level.WARNING, "Original left in place; could not back up '" + saveFile + "'", ioEx);
            return false;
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
