package com.typeomega.planomega.integration.gtna;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.effect.EffectResult;
import com.typeomega.planomega.data.effect.steps.GTOverclockStep;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GTNAIntegrationTest {

    /** GTNA 0.6.4 shape: one duration multiplier, no per-tier methods. */
    public static final class OldSpecs {
        public static final int NOT_A_SPEC = 7;
        public static final Old CRUSHER = new Old(8, 128, 0.5);

        public record Old(int defaultParallel, int maxParallel, double durationMultiplier) {}
    }

    private static Map<String, GTNAIntegration.SteamSpec> real() throws Exception {
        return GTNAIntegration.readSpecs(
                Class.forName("com.raishxn.gtna.common.machine.multiblock.steam.LargeSteamSpecs"));
    }

    @Test
    void readsGtna065SpecsPerCasingTier() throws Exception {
        final var specs = real();
        assertFalse(specs.containsKey("BRONZE"), "int constants are not specs");
        final var crusher = specs.get("CRUSHER");
        assertEquals(128, crusher.bronze().parallel());
        assertEquals(256, crusher.steel().parallel());
        assertEquals(0.1, crusher.bronze().durationMultiplier(), 1e-9);
        assertEquals(0.05, crusher.steel().durationMultiplier(), 1e-9);
        assertEquals(0.8, crusher.bronze().euMultiplier(), 1e-9);
        assertEquals(1.6, crusher.steel().euMultiplier(), 1e-9);
        assertEquals(2, crusher.bronze().maxRecipeTier()); // MV
        assertEquals(3, crusher.steel().maxRecipeTier()); // HV
        assertTrue(crusher.overclock());
        assertTrue(specs.size() >= 20, "all large steam specs read: " + specs.keySet());
    }

    @Test
    void alloySmelterIsNotTheFurnace() throws Exception {
        final var specs = real();
        assertEquals("ALLOY_SMELTER", GTNAIntegration.findSteamSpec("gtceu:alloy_smelter", specs).name());
        assertEquals("FURNACE", GTNAIntegration.findSteamSpec("minecraft:smelting", specs).name());
        assertEquals("THERMAL_CENTRIFUGE", GTNAIntegration.findSteamSpec("gtceu:thermal_centrifuge", specs).name());
        assertNull(GTNAIntegration.findSteamSpec("gtceu:electric_blast_furnace", specs));
    }

    @Test
    void readsTheOldShape() {
        final var specs = GTNAIntegration.readSpecs(OldSpecs.class);
        final var c = specs.get("CRUSHER");
        assertEquals(8, c.bronze().parallel());
        assertEquals(128, c.steel().parallel());
        assertEquals(1, c.bronze().maxRecipeTier());
        assertFalse(c.overclock());
    }

    @Test
    void steamMathMatchesTheGame() throws Exception {
        final var crusher = real().get("CRUSHER");
        final Map<String, Object> s = new HashMap<>();
        SteamMachineConfig.apply(s, crusher.level(GTNAIntegration.BRONZE), GTNAIntegration.BRONZE);
        // 2 EU/t, 400 t macerator recipe, 128 parallel: 40 t, 2 x 0.8 x 128 EU/t.
        EffectResult r = GTOverclockStep.steam(400, 2, 128, s);
        assertEquals(40, r.durationTicks());
        assertEquals(Math.round(2 * 0.8 * 128), r.energyPerT());
        s.put(Settings.STEAM_OC.key(), 4);
        r = GTOverclockStep.steam(400, 2, 128, s);
        assertEquals(2, r.durationTicks());
        assertEquals(Math.round(2 * 0.8 * 256 * 128), r.energyPerT());
        // An HV recipe (512 EU/t) is above the bronze crusher's MV cap.
        s.put(Settings.STEAM_OC.key(), 0);
        assertEquals("TIER", GTOverclockStep.steam(400, 512, 128, s).stall());
    }
}
