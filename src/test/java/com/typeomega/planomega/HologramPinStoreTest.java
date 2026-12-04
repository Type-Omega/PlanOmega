package com.typeomega.planomega;

import com.typeomega.planomega.hologram.HologramPin;
import com.typeomega.planomega.hologram.HologramPinStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HologramPinStoreTest {

    @Test
    void worldKeysAreSanitizedAndSeparatedByMode() {
        String spKey = HologramPinStore.buildWorldKey(true, "My Omega World!");
        String mpKey = HologramPinStore.buildWorldKey(false, "play.type-omega.org:25565");

        assertEquals("sp_my_omega_world", spKey);
        assertEquals("mp_play_type-omega_org_25565", mpKey);
        assertEquals("default", HologramPinStore.sanitizeWorldKey("   "));
    }

    @Test
    void saveAndLoadRoundTripPreservesPinsPerWorld(@TempDir Path tempDir) throws IOException {
        String worldA = HologramPinStore.buildWorldKey(true, "World A");
        String worldB = HologramPinStore.buildWorldKey(false, "127.0.0.1:25565");

        HologramPinStore storeA = new HologramPinStore(tempDir, worldA);
        HologramPin pin1 = new HologramPin("minecraft:overworld", 10, 64, -20, "plan_1", "node_a", "Macerate Iron", "gtceu:macerator");
        HologramPin pin2 = new HologramPin("minecraft:the_nether", -5, 70, 12, "plan_1", "node_b", "Smelt Iron", "gtceu:electric_blast_furnace");
        storeA.pin(pin1);
        storeA.pin(pin2);
        storeA.save();

        HologramPinStore reloadedA = new HologramPinStore(tempDir, worldA);
        reloadedA.load();
        assertEquals(2, reloadedA.size());
        assertTrue(reloadedA.getPin("minecraft:overworld", 10, 64, -20).isPresent());
        assertEquals("node_a", reloadedA.getPin("minecraft:overworld", 10, 64, -20).get().nodeId());

        List<HologramPin> overworldPins = reloadedA.pinsInDimension("minecraft:overworld");
        assertEquals(1, overworldPins.size());
        assertEquals("node_a", overworldPins.get(0).nodeId());

        HologramPinStore storeB = new HologramPinStore(tempDir, worldB);
        storeB.load();
        assertEquals(0, storeB.size());

        assertTrue(reloadedA.unpin("minecraft:overworld", 10, 64, -20));
        assertFalse(reloadedA.unpin("minecraft:overworld", 10, 64, -20));
        reloadedA.save();

        HologramPinStore afterUnpin = new HologramPinStore(tempDir, worldA);
        afterUnpin.load();
        assertEquals(1, afterUnpin.size());
        assertTrue(afterUnpin.getPin("minecraft:the_nether", -5, 70, 12).isPresent());
    }
}
