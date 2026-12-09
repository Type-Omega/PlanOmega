package com.typeomega.planomega;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.flowchart.Edge;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.GraphActions;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.PinRule;
import com.typeomega.planomega.data.flowchart.UndoHistory;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CardAdjustAndWiringTest {

    @Test
    void pinCycleAndMachineCountWheelWork() {
        final Node n = new Node(UUID.randomUUID(), 0, 0);
        assertEquals(PinRule.ANY, PinRule.of(n));

        GraphActions.cyclePinRule(n, 2.3);
        assertEquals(PinRule.UP_TO, PinRule.of(n));
        assertEquals(3, n.machineConfig.getMachineCount());

        GraphActions.stepMachineCount(n, 2.3, 1);
        assertEquals(PinRule.UP_TO, PinRule.of(n));
        assertEquals(4, n.machineConfig.getMachineCount());

        GraphActions.cyclePinRule(n, 2.3);
        assertEquals(PinRule.EXACT, PinRule.of(n));

        GraphActions.cyclePinRule(n, 2.3);
        assertEquals(PinRule.ANY, PinRule.of(n));

        // Stepping down from 1 returns to ANY
        GraphActions.stepMachineCount(n, 1.0, 1);
        assertEquals(PinRule.UP_TO, PinRule.of(n));
        assertEquals(1, n.machineConfig.getMachineCount());
        GraphActions.stepMachineCount(n, 1.0, -1);
        assertEquals(PinRule.ANY, PinRule.of(n));
    }

    @Test
    void tierStepClearsSteamLevelAndAmpsCycle() {
        final Node n = new Node(UUID.randomUUID(), 0, 0);
        n.machineConfig.settings.put(Settings.STEAM_LEVEL.key(), 2);
        n.machineConfig.settings.put(Settings.STEAM_OC.key(), 3);

        GraphActions.stepTier(n, "LV", 1);
        assertEquals("MV", n.machineConfig.getString(Settings.VOLTAGE.key()));
        assertEquals(0, n.machineConfig.getInt(Settings.STEAM_LEVEL.key()));
        assertEquals(0, n.machineConfig.getInt(Settings.STEAM_OC.key()));

        GraphActions.stepAmps(n, 1);
        assertEquals(2, n.machineConfig.getInt(Settings.AMP.key()));
        GraphActions.stepAmps(n, 1);
        assertEquals(4, n.machineConfig.getInt(Settings.AMP.key()));
        GraphActions.stepAmps(n, -1);
        assertEquals(2, n.machineConfig.getInt(Settings.AMP.key()));
    }

    @Test
    void wiringDisconnectAndUndoDeleteWork() {
        final Graph g = new Graph("Wire Test");
        final Node a = new Node(UUID.randomUUID(), 0, 0);
        final Node b = new Node(UUID.randomUUID(), 400, 0);
        g.addNode(a);
        g.addNode(b);

        // Self-loop and out-of-range port indices are rejected
        assertFalse(GraphActions.connectPorts(g, a.id, 0, a.id, 0));
        assertFalse(GraphActions.connectPorts(g, a.id, 0, b.id, 0));

        // Edge disconnect & undo-safe deleteNode
        g.addEdge(new Edge(UUID.randomUUID(), a.id, b.id, 0, 0));
        assertEquals(1, g.edges.size());
        assertTrue(GraphActions.disconnectPort(g, a.id, 0, true));
        assertEquals(0, g.edges.size());

        g.addEdge(new Edge(UUID.randomUUID(), a.id, b.id, 0, 0));
        final UndoHistory hist = new UndoHistory();
        final String before = hist.beginEdit(g);
        GraphActions.deleteNode(g, b.id);
        assertTrue(hist.commitEdit(before, g));
        assertEquals(1, g.nodes.size());
        assertEquals(0, g.edges.size());

        final Graph restored = hist.undo(g);
        assertEquals(2, restored.nodes.size());
        assertEquals(1, restored.edges.size());
    }
}
