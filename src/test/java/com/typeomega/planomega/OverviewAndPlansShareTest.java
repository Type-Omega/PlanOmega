package com.typeomega.planomega;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.Serializer;
import com.typeomega.planomega.harness.GtnhFlowLoader;
import com.typeomega.planomega.ui.BoardMinimap;
import com.typeomega.planomega.ui.RailFilter;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class OverviewAndPlansShareTest {

    @BeforeAll
    static void initProfiles() {
        GtnhFlowLoader.ensureDefaultMachineProfile();
    }

    @Test
    void railFilterMatchesTokensCaseInsensitively() {
        assertTrue(RailFilter.matches("Molten Polyethylene (PE)", ""));
        assertTrue(RailFilter.matches("Molten Polyethylene (PE)", "poly pe"));
        assertFalse(RailFilter.matches("Molten Polyethylene (PE)", "steel"));
        assertFalse(RailFilter.matches(null, "poly"));
    }

    @Test
    void sharedCodeRoundTripPreservesGraphForShareModal() {
        final Graph g = new Graph("Polyethylene");
        final Node n = new Node(UUID.randomUUID(), 120, -40);
        n.machineName = "Large Chemical Reactor";
        n.recipeId = "gtceu:large_chemical_reactor/polyethylene";
        g.addNode(n);

        final String code = Serializer.encodeShared(g);
        final Graph decoded = Serializer.decode(code);
        assertEquals("Polyethylene", decoded.getName());
        assertEquals(1, decoded.nodes.size());
        assertEquals("Large Chemical Reactor", decoded.nodes.values().iterator().next().machineName);
    }

    @Test
    void minimapClickMapsLocalCoordinatesToWorldCenter() {
        final float[] world = BoardMinimap.worldCenterForMinimapClick(40.0, 20.0, -400f, -300f, 0.1f);
        assertEquals(0.0f, world[0], 1e-3f);
        assertEquals(-100.0f, world[1], 1e-3f);
    }
}
