package com.typeomega.planomega.integration.gtceu;

import com.typeomega.planomega.PlanOmega;
import com.typeomega.planomega.integration.gtceu.GTCeuMachineInspector.MachineSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;

import java.util.Optional;

/**
 * Safe bridge for inspecting GTCEu machines on the client without hard-requiring GTCEu at runtime.
 */
public final class HologramMachineBridge {

    private HologramMachineBridge() {
    }

    public static Optional<MachineSnapshot> inspect(Level level, BlockPos pos) {
        if (level == null || pos == null || !ModList.get().isLoaded("gtceu")) {
            return Optional.empty();
        }
        try {
            return GTCeuMachineInspector.inspect(level, pos);
        } catch (Throwable t) {
            PlanOmega.LOGGER.debug("GTCEu machine inspection failed at {}", pos, t);
            return Optional.empty();
        }
    }
}
