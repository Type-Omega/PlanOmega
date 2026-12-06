package com.typeomega.planomega;

import com.typeomega.planomega.client.ui.CanvasGeometry.Vec2;
import com.typeomega.planomega.client.ui.CardLayout;
import com.typeomega.planomega.client.ui.CardRenderer;
import com.typeomega.planomega.client.ui.RateFormatter;
import com.typeomega.planomega.model.VoltageTier;
import com.typeomega.planomega.client.ui.OrthogonalWireRouter;
import com.typeomega.planomega.client.ui.OrthogonalWireRouter.Rect;
import com.typeomega.planomega.client.ui.OrthogonalWireRouter.Segment;
import com.typeomega.planomega.model.PlanEdge;
import com.typeomega.planomega.model.PlanGraph;
import com.typeomega.planomega.model.PortDirection;
import com.typeomega.planomega.model.RecipeNode;
import com.typeomega.planomega.model.ResourceKey;
import com.typeomega.planomega.model.ResourceKind;
import com.typeomega.planomega.model.ResourcePort;
import com.typeomega.planomega.recipe.MachineCatalog;
import com.typeomega.planomega.recipe.MachineCatalog.MachineChoice;
import com.typeomega.planomega.solver.ProductionSolver;
import com.typeomega.planomega.solver.SolveResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PlannerCardsTest {

    @Test
    void orthogonalRouterAvoidsCardObstacle() {
        Vec2 start = new Vec2(100, 100);
        Vec2 end = new Vec2(500, 100);
        Rect blocker = new Rect(220, 60, 360, 160);

        List<Vec2> path = OrthogonalWireRouter.route(start, end, List.of(blocker));
        assertTrue(path.size() >= 4);
        for (int i = 1; i < path.size() - 2; i++) {
            assertFalse(blocker.intersectsSegment(path.get(i), path.get(i + 1)),
                    "Routed wire segment should avoid obstacle: " + path.get(i) + " -> " + path.get(i + 1));
        }
    }

    @Test
    void wireHopsInsertsJumperOverVerticalCrossing() {
        List<Vec2> horizontal = List.of(new Vec2(0, 100), new Vec2(200, 100));
        List<Segment> prior = List.of(new Segment(100, 20, 100, 180));

        List<Vec2> hopped = OrthogonalWireRouter.applyHops(horizontal, prior);
        assertTrue(hopped.size() > 2, "Expected jumper arc points at crossing");
        boolean hasLiftedPoint = hopped.stream().anyMatch(p -> p.y() < 99.0);
        assertTrue(hasLiftedPoint, "Expected hop arc to lift above y=100");
    }

    @Test
    void edgeDeficitDetectsInsufficientSourceSupply() {
        ResourceKey iron = new ResourceKey(ResourceKind.ITEM, "minecraft:iron_ingot", "Iron Ingot");
        ResourceKey plate = new ResourceKey(ResourceKind.ITEM, "gtceu:iron_plate", "Iron Plate");

        RecipeNode src = new RecipeNode(
                "src", 0, 0, 0, 0, null,
                "test:smelt_iron", "minecraft:smelting", "gtceu:lv_electric_furnace", "Iron Ingot",
                List.of(),
                List.of(new ResourcePort("out_0", PortDirection.OUTPUT, iron, 1.0, 1.0, 0.0, false, null)),
                16, 20, 1, null, 0, false, false, 1,
                null, null, 0.5 // locked at 0.5/s!
        );
        RecipeNode dst = new RecipeNode(
                "dst", 320, 0, 0, 0, null,
                "test:bend_plate", "gtceu:bender", "gtceu:lv_bender", "Iron Plate",
                List.of(new ResourcePort("in_0", PortDirection.INPUT, iron, 1.0, 1.0, 0.0, false, null)),
                List.of(new ResourcePort("out_0", PortDirection.OUTPUT, plate, 1.0, 1.0, 0.0, false, null)),
                24, 20, 1, null, 0, false, false, 1,
                2.0, "out_0", null // asks for 2.0/s, source only supplies 0.5/s!
        );
        PlanEdge edge = new PlanEdge("e1", "src", "out_0", "dst", "in_0", iron, true);
        PlanGraph graph = PlanGraph.empty("test").withNode(src).withNode(dst).withEdge(edge);

        SolveResult result = ProductionSolver.solve(graph);
        assertTrue(OrthogonalWireRouter.isEdgeDeficit(graph, edge, result));
    }

    @Test
    void balancedEdgeIsNotDeficit() {
        ResourceKey iron = new ResourceKey(ResourceKind.ITEM, "minecraft:iron_ingot", "Iron Ingot");
        ResourceKey plate = new ResourceKey(ResourceKind.ITEM, "gtceu:iron_plate", "Iron Plate");

        RecipeNode src = new RecipeNode(
                "src", 0, 0, 0, 0, null,
                "test:smelt_iron", "minecraft:smelting", "gtceu:lv_electric_furnace", "Iron Ingot",
                List.of(),
                List.of(new ResourcePort("out_0", PortDirection.OUTPUT, iron, 1.0, 1.0, 0.0, false, null)),
                16, 20, 1, null, 0, false, false, 1,
                null, null, null
        );
        RecipeNode dst = new RecipeNode(
                "dst", 320, 0, 0, 0, null,
                "test:bend_plate", "gtceu:bender", "gtceu:lv_bender", "Iron Plate",
                List.of(new ResourcePort("in_0", PortDirection.INPUT, iron, 1.0, 1.0, 0.0, false, null)),
                List.of(new ResourcePort("out_0", PortDirection.OUTPUT, plate, 1.0, 1.0, 0.0, false, null)),
                24, 20, 1, null, 0, false, false, 1,
                2.0, "out_0", null
        );
        PlanEdge edge = new PlanEdge("e1", "src", "out_0", "dst", "in_0", iron, true);
        PlanGraph graph = PlanGraph.empty("test").withNode(src).withNode(dst).withEdge(edge);

        SolveResult result = ProductionSolver.solve(graph);
        assertTrue(result.isSolved());
        assertFalse(OrthogonalWireRouter.isEdgeDeficit(graph, edge, result));
    }

    @Test
    void machineCatalogAndChooserApplyChoice() {
        MachineChoice lv = new MachineChoice("gtceu:lv_wiremill", "Basic Wiremill", 1, false, 1, false);
        MachineChoice hv = new MachineChoice("gtceu:hv_wiremill", "Advanced Wiremill II", 3, false, 1, false);
        MachineCatalog.seedForTest(Map.of("gtceu:wiremill", List.of(hv, lv)));

        List<MachineChoice> choices = MachineCatalog.machinesForRecipeType("gtceu:wiremill");
        assertEquals(2, choices.size());
        assertEquals("gtceu:lv_wiremill", choices.get(0).machineId());
        assertEquals("gtceu:hv_wiremill", MachineCatalog.resolveDefaultMachineId("gtceu:wiremill", 2));

        RecipeNode base = new RecipeNode(
                "n1", 0, 0, 0, 0, null,
                "gtceu:wiremill/copper", "gtceu:wiremill", "gtceu:lv_wiremill", "Copper Wire",
                List.of(), List.of(), 8, 40, 1, null, 0, false, false, 1,
                null, null, null
        );
        RecipeNode upgraded = MachineCatalog.applyMachineChoice(base, hv);
        assertEquals("gtceu:hv_wiremill", upgraded.machineId());
        assertEquals(3, upgraded.tier());
        MachineCatalog.invalidate();
    }

    @Test
    void cardHeaderCategoryColorsAndEutFormatting() {
        RecipeNode ebf = new RecipeNode(
                "n1", 0, 0, 0, 0, null,
                "gtceu:ebf/steel", "gtceu:electric_blast_furnace", null, "Steel",
                List.of(), List.of(), 120, 200, 2, null, 1000, false, false, 1,
                null, null, null
        );
        RecipeNode chem = new RecipeNode(
                "n2", 0, 0, 0, 0, null,
                "gtceu:chem/acid", "gtceu:chemical_reactor", null, "Acid",
                List.of(), List.of(), 30, 100, 1, null, 0, false, false, 1,
                null, null, null
        );
        assertNotEquals(CardRenderer.headerColorFor(ebf), CardRenderer.headerColorFor(chem));
        assertEquals("1.5M EU/t", CardRenderer.formatCompactEut(1_500_000.0));
        assertEquals("120 EU/t", CardRenderer.formatCompactEut(120.0));
    }

    @Test
    void gtnhPlannerCardLayoutAndGtTierPalette() {
        RecipeNode dt = new RecipeNode(
                "dt", 0, 0, 0, 0, null,
                "gtceu:distillation_tower/wood_tar", "gtceu:distillation_tower", "gtceu:distillation_tower", "Distillation Tower",
                List.of(), List.of(), 240, 100, 3, 2, 0, false, false, 1,
                null, null, null
        );
        CardLayout layout = CardLayout.compute(dt);
        assertEquals(CardLayout.W, CardLayout.visualWidth(dt));
        assertTrue(layout.height >= 170);
        assertTrue(layout.powerRowY >= CardLayout.RAILS_Y);
        assertEquals("HV", VoltageTier.byIndex(3).shortName());
        assertEquals("UV", VoltageTier.byIndex(8).shortName());
        assertEquals("×5.93", RateFormatter.formatCount(5.93));
        assertEquals("500", RateFormatter.compact(500.0));
    }
}
