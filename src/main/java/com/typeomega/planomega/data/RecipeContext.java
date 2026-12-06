/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/RecipeContext.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data;

import com.typeomega.planomega.data.properties.RecipeProperty;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

public record RecipeContext(Map<RecipeProperty<?>, Object> properties) {

    @SuppressWarnings("unchecked")
    @Nullable
    public <T> T getOrDefault(final RecipeProperty<T> prop, @Nullable final T defaultValue) {
        return (T) properties.getOrDefault(prop, defaultValue);
    }
}
