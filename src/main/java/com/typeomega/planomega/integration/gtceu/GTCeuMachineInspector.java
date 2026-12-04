package com.typeomega.planomega.integration.gtceu;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.typeomega.planomega.hologram.HologramStatus.LiveMachineState;
import com.typeomega.planomega.hologram.HologramStatus.MachinePhase;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Isolated GTCEu Modern client-side machine inspector. Only classloaded when {@code gtceu} is present.
 */
public final class GTCeuMachineInspector {

    private GTCeuMachineInspector() {
    }

    public record MachineSnapshot(
            String machineId,
            String displayNameKey,
            Set<String> recipeTypeIds,
            @Nullable LiveMachineState liveState
    ) {
    }

    public static Optional<MachineSnapshot> inspect(Level level, BlockPos pos) {
        MetaMachine machine = MetaMachine.getMachine(level, pos);
        if (machine == null) {
            return Optional.empty();
        }

        String machineId = machine.getDefinition().getId().toString();
        String displayNameKey = machine.getDefinition().getBlock() != null
                ? machine.getDefinition().getBlock().getDescriptionId()
                : machine.getDefinition().getName();

        Set<String> recipeTypes = new LinkedHashSet<>();
        LiveMachineState liveState = null;

        if (machine instanceof IRecipeLogicMachine rlm) {
            GTRecipeType[] types = rlm.getRecipeTypes();
            if (types != null) {
                for (GTRecipeType type : types) {
                    if (type != null && type.registryName != null) {
                        recipeTypes.add(type.registryName.toString());
                    }
                }
            }
            if (recipeTypes.isEmpty()) {
                GTRecipeType primary = rlm.getRecipeType();
                if (primary != null && primary.registryName != null) {
                    recipeTypes.add(primary.registryName.toString());
                }
            }

            RecipeLogic logic = rlm.getRecipeLogic();
            if (logic != null) {
                MachinePhase phase = mapStatus(logic.getStatus());
                GTRecipe lastRecipe = logic.getLastRecipe();
                String activeRecipeId = lastRecipe != null && lastRecipe.getId() != null
                        ? lastRecipe.getId().toString()
                        : null;
                int duration = logic.getDuration();
                int parallels = lastRecipe != null ? Math.max(1, lastRecipe.parallels) : 1;
                liveState = new LiveMachineState(phase, activeRecipeId, duration, parallels);
            }
        }

        return Optional.of(new MachineSnapshot(machineId, displayNameKey, recipeTypes, liveState));
    }

    private static MachinePhase mapStatus(RecipeLogic.Status status) {
        if (status == null) {
            return MachinePhase.UNKNOWN;
        }
        return switch (status) {
            case WORKING -> MachinePhase.WORKING;
            case IDLE -> MachinePhase.IDLE;
            case WAITING -> MachinePhase.WAITING;
            case SUSPEND -> MachinePhase.SUSPEND;
        };
    }
}
