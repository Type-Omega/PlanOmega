package com.typeomega.planomega.layout;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

/** A recipe sent from EMI lands beside the plan, never on a card. */
class NewNodeSpotTest {

    @Test
    void emptyBoardKeepsTheFirstSpot() {
        assertArrayEquals(new int[] { -160, -80 }, NewNodeSpot.of(List.of(), 0));
    }

    @Test
    void savedPlanGetsTheNewCardOnItsRight() {
        // Bench 2026-12-06: the Macerator from EMI fell on the Large Steam Crusher of a three-card plan.
        final var cards = List.of(new int[] { -160, -80 }, new int[] { -160, 120 }, new int[] { 300, 400 });
        assertArrayEquals(new int[] { 660, -80 }, NewNodeSpot.of(cards, 0));
        assertArrayEquals(new int[] { 1020, -80 }, NewNodeSpot.of(cards, 1));
    }
}
