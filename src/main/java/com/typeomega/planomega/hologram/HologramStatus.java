package com.typeomega.planomega.hologram;

import com.typeomega.planomega.data.flowchart.Node;
import org.jetbrains.annotations.Nullable;

/**
 * Evaluates live GTCEu machine state against a planned {@link Node} for hologram coloring and rate display.
 */
public final class HologramStatus {

    private HologramStatus() {}

    public enum State {
        MATCHED(0xFF3FB950),
        IDLE_OR_BLOCKED(0xFFD29922),
        MISMATCHED(0xFFF85149);

        private final int argbColor;

        State(final int argbColor) {
            this.argbColor = argbColor;
        }

        public int argbColor() {
            return argbColor;
        }
    }

    public enum MachinePhase {
        WORKING,
        IDLE,
        WAITING,
        SUSPEND,
        UNKNOWN
    }

    public record LiveMachineState(
            MachinePhase phase,
            @Nullable String activeRecipeId,
            int durationTicks,
            int parallels) {}

    public record LiveComparison(
            State state,
            @Nullable Double liveCraftsPerSecond,
            boolean rateSynced) {}

    public static LiveComparison evaluate(final Node plannedNode, @Nullable final LiveMachineState live) {
        if (live == null || live.phase() == MachinePhase.UNKNOWN) {
            return new LiveComparison(State.IDLE_OR_BLOCKED, null, false);
        }
        if (live.phase() != MachinePhase.WORKING || live.activeRecipeId() == null) {
            return new LiveComparison(State.IDLE_OR_BLOCKED, null, false);
        }
        final boolean matched = plannedNode.recipeId != null && plannedNode.recipeId.equals(live.activeRecipeId());
        final int dur = Math.max(1, live.durationTicks());
        final double liveCps = (20.0 / dur) * Math.max(1, live.parallels());
        return new LiveComparison(matched ? State.MATCHED : State.MISMATCHED, liveCps, matched);
    }
}
