package com.typeomega.planomega;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.typeomega.planomega.data.flowchart.GraphActions;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.PinRule;
import com.typeomega.planomega.data.flowchart.balancer.PortRef;
import com.typeomega.planomega.data.flowchart.balancer.UpToReadout;
import com.typeomega.planomega.data.flowchart.balancer.UpToReason;
import com.typeomega.planomega.ui.card.CardFace;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CardFaceAndInlineEditTest {

    @Test
    void inlineCountAndPortTargetEditsUpdateNodeCleanly() {
        final Node n = new Node(UUID.randomUUID(), 0, 0);
        GraphActions.setMachineCount(n, PinRule.UP_TO, 4.0);
        assertEquals(PinRule.UP_TO, PinRule.of(n));
        assertEquals(4, n.machineConfig.getMachineCount());

        GraphActions.togglePortTarget(n, 0, true, 18.0);
        assertEquals(18.0, n.targetOutputRates.get(0));
        GraphActions.togglePortTarget(n, 0, true, 18.0);
        assertFalse(n.targetOutputRates.containsKey(0));

        GraphActions.setPortTargetRate(n, 1, false, 12.5);
        assertEquals(12.5, n.targetInputRates.get(1));
        GraphActions.setPortTargetRate(n, 1, false, 0.0);
        assertFalse(n.targetInputRates.containsKey(1));

        assertEquals(12.5, GraphActions.parsePositiveDouble("12,5"));
        assertEquals(-1.0, GraphActions.parsePositiveDouble("abc"));
        assertEquals(-1.0, GraphActions.parsePositiveDouble("0"));
    }

    @Test
    void cardFaceFootProducesDiagnosticBarsForUpToAndForcedExact() {
        final UUID nodeId = UUID.randomUUID();

        final UpToReadout full = new UpToReadout(
                nodeId, List.of(), 1.0, 1.0, UpToReason.FULL, null, List.of(), null, List.of());
        final CardFace.Foot fullFoot = CardFace.foot(
                PinRule.UP_TO, 1.0, full, List.of(), p -> "Poly", id -> "Card", s -> s.length() * 6);
        assertNotNull(fullFoot);
        assertEquals(CardFace.Tone.FULL, fullFoot.tone());
        assertEquals("FULL", fullFoot.word());
        assertEquals("1 / 1", fullFoot.frac());

        final UpToReadout starved = new UpToReadout(
                nodeId, List.of(), 0.5, 2.0, UpToReason.STARVED, new PortRef(nodeId, 0, true), List.of(), null, List.of());
        final CardFace.Foot starvedFoot = CardFace.foot(
                PinRule.UP_TO, 2.0, starved, List.of(), p -> "Ethylene", id -> "Card", s -> s.length() * 6);
        assertNotNull(starvedFoot);
        assertEquals(CardFace.Tone.STARVED, starvedFoot.tone());
        assertTrue(starvedFoot.say().contains("Ethylene"));

        final UpToReadout bottleneck = new UpToReadout(
                nodeId, List.of(), 1.0, 1.0, UpToReason.BOTTLENECK, null, List.of(), 3.0, List.of());
        final CardFace.Foot botFoot = CardFace.foot(
                PinRule.UP_TO, 1.0, bottleneck, List.of(), p -> "", id -> "Card", s -> s.length() * 6);
        assertNotNull(botFoot);
        assertEquals(CardFace.Tone.BOTTLENECK, botFoot.tone());
        assertTrue(botFoot.ghost());

        final CardFace.Foot forcedFoot = CardFace.foot(
                PinRule.EXACT, 2.0, null, List.of(new CardFace.Forced("Oxygen", "125 L/s")),
                p -> "", id -> "Card", s -> s.length() * 6);
        assertNotNull(forcedFoot);
        assertEquals(CardFace.Tone.FORCED, forcedFoot.tone());
        assertEquals("FORCED IN", forcedFoot.word());
    }
}
