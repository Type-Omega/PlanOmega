package com.typeomega.planomega.recipe;

import com.typeomega.planomega.PlanOmega;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Index of concrete machine definitions grouped by GTCEu/GTNA recipe type id,
 * used by the Machine Chooser modal and card machine icon/metadata resolution.
 */
public final class MachineCatalog {

    public record MachineChoice(
            String machineId,
            String displayName,
            int tier,
            boolean multiblock,
            int parallelLimit,
            boolean perfectOverclock
    ) {
    }

    private static volatile @Nullable Map<String, List<MachineChoice>> byRecipeType;
    private static volatile @Nullable Map<String, MachineChoice> byMachineId;

    private MachineCatalog() {
    }

    public static void invalidate() {
        byRecipeType = null;
        byMachineId = null;
    }

    /**
     * Allows unit tests or custom loaders to seed machine definitions without GTCEu runtime.
     */
    public static void seedForTest(Map<String, List<MachineChoice>> seeded) {
        Map<String, List<MachineChoice>> typeMap = new LinkedHashMap<>();
        Map<String, MachineChoice> idMap = new LinkedHashMap<>();
        for (Map.Entry<String, List<MachineChoice>> e : seeded.entrySet()) {
            List<MachineChoice> sorted = sortChoices(e.getValue());
            typeMap.put(e.getKey(), sorted);
            for (MachineChoice choice : sorted) {
                idMap.putIfAbsent(choice.machineId(), choice);
            }
        }
        byRecipeType = Collections.unmodifiableMap(typeMap);
        byMachineId = Collections.unmodifiableMap(idMap);
    }

    public static List<MachineChoice> machinesForRecipeType(@Nullable String recipeTypeId) {
        if (recipeTypeId == null || recipeTypeId.isBlank()) {
            return List.of();
        }
        ensureLoaded();
        Map<String, List<MachineChoice>> map = byRecipeType;
        return map == null ? List.of() : map.getOrDefault(recipeTypeId, List.of());
    }

    public static Optional<MachineChoice> findById(@Nullable String machineId) {
        if (machineId == null || machineId.isBlank()) {
            return Optional.empty();
        }
        ensureLoaded();
        Map<String, MachineChoice> map = byMachineId;
        return map == null ? Optional.empty() : Optional.ofNullable(map.get(machineId));
    }

    /**
     * Applies a {@link MachineChoice} to a {@link com.typeomega.planomega.model.RecipeNode},
     * updating its machineId, tier, parallelLimit, and perfectOverclock flag.
     */
    public static com.typeomega.planomega.model.RecipeNode applyMachineChoice(
            com.typeomega.planomega.model.RecipeNode node,
            MachineChoice choice
    ) {
        int newTier = Math.max(node.tier(), choice.tier());
        int newParallelLimit = Math.max(node.parallelLimit(), choice.parallelLimit());
        boolean newPerfectOc = node.perfectOverclock() || choice.perfectOverclock();
        return new com.typeomega.planomega.model.RecipeNode(
                node.id(), node.x(), node.y(), node.width(), node.height(), node.groupId(),
                node.recipeId(), node.recipeTypeId(), choice.machineId(), node.title(),
                node.inputs(), node.outputs(), node.eut(), node.durationTicks(),
                newTier, node.circuit(), node.coilTemp(), node.cleanroom(),
                newPerfectOc, newParallelLimit, node.targetRate(), node.targetPortId(),
                node.lockedRate(), node.coilTier(), node.parallelCount()
        );
    }

    /**
     * Resolves the best default machine id for a recipe type and minimum recipe tier.
     */
    public static @Nullable String resolveDefaultMachineId(String recipeTypeId, int minTier) {
        List<MachineChoice> choices = machinesForRecipeType(recipeTypeId);
        if (choices.isEmpty()) {
            return null;
        }
        for (MachineChoice choice : choices) {
            if (choice.tier() >= minTier) {
                return choice.machineId();
            }
        }
        return choices.get(choices.size() - 1).machineId();
    }

    private static void ensureLoaded() {
        if (byRecipeType != null) {
            return;
        }
        synchronized (MachineCatalog.class) {
            if (byRecipeType != null) {
                return;
            }
            Map<String, List<MachineChoice>> typeMap = new LinkedHashMap<>();
            Map<String, MachineChoice> idMap = new LinkedHashMap<>();
            boolean gtLoaded = false;
            try {
                gtLoaded = ModList.get() != null && ModList.get().isLoaded("gtceu");
            } catch (Throwable ignored) {
                // Headless unit test environment without Forge ModList
            }
            if (gtLoaded) {
                try {
                    Map<String, List<MachineChoice>> extracted = GTCeuMachineCatalog.extract();
                    for (Map.Entry<String, List<MachineChoice>> e : extracted.entrySet()) {
                        List<MachineChoice> sorted = sortChoices(e.getValue());
                        typeMap.put(e.getKey(), sorted);
                        for (MachineChoice c : sorted) {
                            idMap.putIfAbsent(c.machineId(), c);
                        }
                    }
                } catch (Throwable t) {
                    PlanOmega.LOGGER.warn("Failed to extract GTCEu machine definitions", t);
                }
            }
            byRecipeType = Collections.unmodifiableMap(typeMap);
            byMachineId = Collections.unmodifiableMap(idMap);
        }
    }

    private static List<MachineChoice> sortChoices(List<MachineChoice> raw) {
        List<MachineChoice> copy = new ArrayList<>(raw);
        copy.sort(Comparator.comparingInt(MachineChoice::tier)
                .thenComparing(MachineChoice::multiblock)
                .thenComparing(MachineChoice::displayName));
        return Collections.unmodifiableList(copy);
    }
}
