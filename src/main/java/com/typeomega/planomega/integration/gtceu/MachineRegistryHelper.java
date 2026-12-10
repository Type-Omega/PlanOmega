package com.typeomega.planomega.integration.gtceu;

import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.typeomega.planomega.machines.web.Tiers;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Queries live GTCEu Modern / GTNA / KubeJS {@link GTRegistries#MACHINES} for machines
 * supporting a given {@code recipeTypeId}.
 */
public final class MachineRegistryHelper {

    public record MachineChoice(
            String id,
            String displayName,
            String category,
            ItemStack icon,
            boolean multiblock,
            boolean perfectOc,
            int defaultParallels) {}

    private MachineRegistryHelper() {}

    public static List<MachineChoice> choicesFor(final String recipeTypeId, final String currentTier) {
        final List<MachineChoice> out = new ArrayList<>();
        if (recipeTypeId == null || recipeTypeId.isEmpty()) return out;

        final int targetTier = Math.max(1, Tiers.index(currentTier));
        MachineDefinition electricBest = null;
        int electricTierDist = Integer.MAX_VALUE;
        final Map<String, MachineChoice> steam = new LinkedHashMap<>();
        final List<MachineChoice> multis = new ArrayList<>();

        try {
            for (final MachineDefinition def : GTRegistries.MACHINES.values()) {
                if (!supportsRecipeType(def, recipeTypeId)) continue;
                final String id = def.getId().toString();
                final String path = def.getId().getPath();
                if (def instanceof MultiblockMachineDefinition) {
                    final boolean perfect = path.contains("large_chemical_reactor")
                            || path.contains("mega_chemical_reactor");
                    final int par = path.contains("mega_") ? 64 : 1;
                    multis.add(new MachineChoice(
                            id, displayName(def), "Multiblock", def.asStack(), true, perfect, par));
                } else if (path.contains("steam")) {
                    steam.putIfAbsent(id, new MachineChoice(
                            id, displayName(def), "Steam", def.asStack(), false, false, 1));
                } else {
                    final int dist = Math.abs(def.getTier() - targetTier);
                    if (electricBest == null || dist < electricTierDist) {
                        electricBest = def;
                        electricTierDist = dist;
                    }
                }
            }
        } catch (final Throwable ignored) {}

        if (electricBest != null) {
            final String eName = electricBest.getRecipeTypes().length > 0
                    ? titleCase(electricBest.getRecipeTypes()[0].registryName.getPath().replace('_', ' '))
                    : displayName(electricBest);
            out.add(new MachineChoice(
                    electricBest.getId().toString(), eName, "Electric", electricBest.asStack(), false, false, 1));
        }
        out.addAll(steam.values());
        multis.sort((a, b) -> a.displayName().compareToIgnoreCase(b.displayName()));
        out.addAll(multis);
        return out;
    }

    public static ItemStack resolveStack(@Nullable final String machineId) {
        if (machineId == null || machineId.isEmpty()) return ItemStack.EMPTY;
        try {
            final ResourceLocation rl = ResourceLocation.tryParse(machineId);
            if (rl != null) {
                final MachineDefinition def = GTRegistries.MACHINES.get(rl);
                if (def != null) return def.asStack();
                final Item item = ForgeRegistries.ITEMS.getValue(rl);
                if (item != null && item != Items.AIR) return new ItemStack(item);
            }
        } catch (final Throwable ignored) {}
        return ItemStack.EMPTY;
    }

    private static boolean supportsRecipeType(final MachineDefinition def, final String recipeTypeId) {
        final GTRecipeType[] types = def.getRecipeTypes();
        if (types == null) return false;
        for (final GTRecipeType rt : types) {
            if (rt != null && rt.registryName != null && recipeTypeId.equals(rt.registryName.toString())) {
                return true;
            }
        }
        return false;
    }

    private static String displayName(final MachineDefinition def) {
        try {
            final String key = def.getBlock().getDescriptionId();
            final String tr = Component.translatable(key).getString();
            if (!tr.equals(key)) return tr;
        } catch (final Throwable ignored) {}
        return titleCase(def.getName().replace('_', ' '));
    }

    private static String titleCase(final String s) {
        final String[] parts = s.split("\\s+");
        final StringBuilder sb = new StringBuilder();
        for (final String p : parts) {
            if (p.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0)));
            if (p.length() > 1) sb.append(p.substring(1));
        }
        return sb.toString();
    }
}
