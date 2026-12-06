/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/properties/PropertyProvider.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.properties;

import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.data.flowchart.Node;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Extracts inputs, outputs, and recipe properties into a {@link Node} from a 1.20.1 {@link RecipeRef}.
 */
public interface PropertyProvider {

    void register();

    Map<RecipeProperty<?>, Object> extract(Node node, RecipeRef ref);

    @Nullable
    default String getProfileId(final RecipeRef ref) {
        return null;
    }

    default boolean canCraft(final RecipeRef ref) {
        return true;
    }

    @NotNull
    default String getExtractorName() {
        return getClass().getSimpleName();
    }
}
