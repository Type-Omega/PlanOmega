package com.typeomega.planomega.hologram;

import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Immutable client-side pin binding an in-world machine position to a PlanOmega node.
 */
public record HologramPin(
        String dimension,
        int x,
        int y,
        int z,
        String planId,
        String nodeId,
        @Nullable String cachedNodeTitle,
        @Nullable String cachedRecipeTypeId
) {

    public HologramPin {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(planId, "planId");
        Objects.requireNonNull(nodeId, "nodeId");
        if (dimension.isBlank()) {
            throw new IllegalArgumentException("dimension must not be blank");
        }
        if (nodeId.isBlank()) {
            throw new IllegalArgumentException("nodeId must not be blank");
        }
    }

    public String posKey() {
        return posKey(dimension, x, y, z);
    }

    public static String posKey(String dimension, int x, int y, int z) {
        return dimension + "@" + x + "," + y + "," + z;
    }
}
