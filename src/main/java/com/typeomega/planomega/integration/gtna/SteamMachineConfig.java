package com.typeomega.planomega.integration.gtna;

import com.typeomega.planomega.data.Settings;
import java.util.Map;

/** Writes a GTNA large steam machine level into a node's machine settings, and clears it. */
public final class SteamMachineConfig {

    private SteamMachineConfig() {}

    public static void apply(final Map<String, Object> settings, final GTNAIntegration.Level level, final int casing) {
        settings.put(Settings.GT_MULTIBLOCK.key(), true);
        settings.put(Settings.PARALLELS.key(), level.parallel());
        settings.put(Settings.SPEED.key(), 100);
        settings.put(Settings.STEAM_LEVEL.key(), casing);
        settings.put(Settings.STEAM_DURATION_BP.key(), (int) Math.max(1, Math.round(level.durationMultiplier() * 10_000)));
        settings.put(Settings.STEAM_EU_PCT.key(), (int) Math.max(1, Math.round(level.euMultiplier() * 100)));
        settings.put(Settings.STEAM_MAX_TIER.key(), level.maxRecipeTier());
    }

    public static void clear(final Map<String, Object> settings) {
        settings.put(Settings.STEAM_LEVEL.key(), 0);
        settings.put(Settings.STEAM_OC.key(), 0);
    }
}
