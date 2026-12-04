package com.typeomega.planomega.hologram;

import com.typeomega.planomega.model.ProcessNode;
import com.typeomega.planomega.model.RecipeNode;
import org.jetbrains.annotations.Nullable;

/**
 * Evaluates live GTCEu machine state against a planned node for hologram coloring and rate display.
 */
public final class HologramStatus {

    private HologramStatus() {
    }

    public enum State {
        /** Machine is actively running the planned recipe. */
        MATCHED(0xFF3FB950),
        /** Machine is idle, waiting, suspended, or recipe sync is unavailable. */
        IDLE_OR_BLOCKED(0xFFD29922),
        /** Machine is running a different recipe than planned. */
        MISMATCHED(0xFFF85149);

        private final int argbColor;

        State(int argbColor) {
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
            int parallels
    ) {
    }

    public record LiveComparison(
            State state,
            @Nullable Double liveCraftsPerSecond,
            boolean rateSynced
    ) {
    }

    public static LiveComparison evaluate(ProcessNode plannedNode, @Nullable LiveMachineState live) {
        if (live == null || live.phase() == MachinePhase.UNKNOWN) {
            return new LiveComparison(State.IDLE_OR_BLOCKED, null, false);
        }

        // EN: Check recipe mismatch first so a machine running the wrong recipe is always flagged red.
        // PT: Verifica primeiro se a receita difere para sempre sinalizar vermelho quando a receita estiver errada.
        // ZH: 优先检查配方是否不匹配，确保运行错误配方的机器始终标红。
        if (plannedNode instanceof RecipeNode recipeNode
                && live.activeRecipeId() != null
                && !live.activeRecipeId().isBlank()
                && !recipeNode.recipeId().equals(live.activeRecipeId())) {
            Double liveRate = computeLiveCraftsPerSecond(live);
            return new LiveComparison(State.MISMATCHED, liveRate, liveRate != null);
        }

        if (live.phase() == MachinePhase.IDLE
                || live.phase() == MachinePhase.WAITING
                || live.phase() == MachinePhase.SUSPEND) {
            return new LiveComparison(State.IDLE_OR_BLOCKED, 0.0, true);
        }

        if (live.activeRecipeId() == null || live.activeRecipeId().isBlank() || live.durationTicks() <= 0) {
            return new LiveComparison(State.IDLE_OR_BLOCKED, null, false);
        }

        Double liveRate = computeLiveCraftsPerSecond(live);
        if (liveRate == null) {
            return new LiveComparison(State.IDLE_OR_BLOCKED, null, false);
        }
        return new LiveComparison(State.MATCHED, liveRate, true);
    }

    private static @Nullable Double computeLiveCraftsPerSecond(LiveMachineState live) {
        if (live.durationTicks() <= 0) {
            return null;
        }
        if (live.phase() != MachinePhase.WORKING) {
            return 0.0;
        }
        int parallels = Math.max(1, live.parallels());
        return (20.0 / live.durationTicks()) * parallels;
    }
}
