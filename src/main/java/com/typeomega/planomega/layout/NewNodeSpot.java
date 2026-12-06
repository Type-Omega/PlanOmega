package com.typeomega.planomega.layout;

import java.util.List;

/** Where a recipe sent from EMI or JEI lands on a board that already has cards. */
public final class NewNodeSpot {

    /** Free space between the last card's left edge and the new one (a card is about 320 wide). */
    public static final int STEP = 360;

    private NewNodeSpot() {}

    /**
     * Right of the rightmost card, level with the topmost one, so it never lands on a card (it did at
     * {@code -160 + 40 × count}, on top of the first cards of a saved plan). An empty board keeps the old spot.
     *
     * @param positions {x, y} of each card
     * @param index     how many recipes of the same batch were placed before this one
     */
    public static int[] of(final List<int[]> positions, final int index) {
        if (positions.isEmpty()) return new int[] { -160 + index * STEP, -80 };
        int maxX = Integer.MIN_VALUE, minY = Integer.MAX_VALUE;
        for (final int[] p : positions) {
            maxX = Math.max(maxX, p[0]);
            minY = Math.min(minY, p[1]);
        }
        return new int[] { maxX + STEP * (index + 1), minY };
    }
}
