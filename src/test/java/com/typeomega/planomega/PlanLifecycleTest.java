package com.typeomega.planomega;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.Plan;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PlanLifecycleTest {

    private Plan plan;

    @BeforeEach
    void setup() {
        plan = Plan.createForTest();
    }

    @AfterEach
    void teardown() {
    }

    @Test
    void createRenameDuplicateAndDeleteSlotsWorkCleanly() {
        final Graph g2 = new Graph(plan.nextDefaultName());
        assertEquals("Plan 2", g2.getName());
        plan.getGraphs().add(g2);

        assertTrue(plan.renameSlot(1, "  Steel Line  "));
        assertEquals("Steel Line", plan.getGraphs().get(1).getName());
        assertFalse(plan.renameSlot(1, "   "));
        assertEquals("Steel Line", plan.getGraphs().get(1).getName());

        final Node origNode = new Node(UUID.randomUUID(), 100, 200);
        origNode.machineName = "Blast Furnace";
        g2.addNode(origNode);

        final int dupIdx = plan.duplicateSlot(1, "Copy");
        assertEquals(2, dupIdx);
        assertEquals("Steel Line (Copy)", plan.getGraphs().get(dupIdx).getName());
        final Graph copy = plan.getGraphs().get(dupIdx);
        assertNotSame(g2, copy);
        assertNotEquals(g2.slot(), copy.slot());
        assertEquals(1, copy.nodes.size());

        // Editing copy must not affect original
        copy.nodes.values().iterator().next().x = 999;
        assertEquals(100, origNode.x);

        // Deleting active slot switches to an open neighbor
        plan.setActiveIndex(dupIdx);
        assertTrue(plan.deleteSlot(dupIdx));
        assertEquals(2, plan.getGraphs().size());
        assertTrue(plan.getActiveIndex() >= 0 && plan.getActiveIndex() < 2);

        // Deleting down to the last slot resets cleanly to an empty "Plan 1"
        assertTrue(plan.deleteSlot(1));
        assertEquals(1, plan.getGraphs().size());
        assertTrue(plan.deleteSlot(0));
        assertEquals(1, plan.getGraphs().size());
        assertEquals("Plan 1", plan.getGraphs().get(0).getName());
        assertTrue(plan.getGraphs().get(0).nodes.isEmpty());
        assertEquals(0, plan.getActiveIndex());
    }

    @Test
    void nextDefaultNameSkipsExistingNames() {
        plan.getGraphs().add(new Graph("Plan 3"));
        assertEquals("Plan 2", plan.nextDefaultName());
        plan.getGraphs().add(new Graph("Plan 2"));
        assertEquals("Plan 4", plan.nextDefaultName());
    }
}
