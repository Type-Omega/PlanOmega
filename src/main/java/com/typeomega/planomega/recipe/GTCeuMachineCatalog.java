package com.typeomega.planomega.recipe;

import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.typeomega.planomega.recipe.MachineCatalog.MachineChoice;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Isolated GTCEu Modern machine definition extractor. Only classloaded when {@code gtceu} is present.
 * Collects single-block machines by tier and multiblock controllers (including GTNA multis) per recipe type.
 */
public final class GTCeuMachineCatalog {

    private GTCeuMachineCatalog() {
    }

    public static Map<String, List<MachineChoice>> extract() {
        Map<String, List<MachineChoice>> byType = new LinkedHashMap<>();
        for (MachineDefinition def : GTRegistries.MACHINES.values()) {
            if (def == null || def.getId() == null) {
                continue;
            }
            Set<String> typeIds = collectRecipeTypes(def);
            if (typeIds.isEmpty()) {
                continue;
            }
            String machineId = def.getId().toString();
            String displayName = resolveDisplayName(def, machineId);
            int tier = Math.max(0, def.getTier());
            boolean multiblock = def instanceof MultiblockMachineDefinition;
            int parallelLimit = multiblock ? 16 : 1;
            boolean perfectOc = machineId.contains("large_chemical_reactor");
            MachineChoice choice = new MachineChoice(machineId, displayName, tier, multiblock, parallelLimit, perfectOc);
            for (String typeId : typeIds) {
                byType.computeIfAbsent(typeId, k -> new ArrayList<>()).add(choice);
            }
        }
        return byType;
    }

    private static Set<String> collectRecipeTypes(MachineDefinition def) {
        Set<String> typeIds = new LinkedHashSet<>();
        GTRecipeType[] types = def.getRecipeTypes();
        if (types != null) {
            for (GTRecipeType type : types) {
                if (type != null && type.registryName != null) {
                    typeIds.add(type.registryName.toString());
                }
            }
        }
        return typeIds;
    }

    private static String resolveDisplayName(MachineDefinition def, String fallbackId) {
        try {
            if (def.getBlock() != null) {
                return Component.translatable(def.getBlock().getDescriptionId()).getString();
            }
        } catch (Throwable ignored) {
        }
        return GTCeuRecipeParsingHelpers.prettyMachineName(fallbackId);
    }
}
