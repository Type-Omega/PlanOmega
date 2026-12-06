/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/effect/EffectFunction.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.effect;

import com.typeomega.planomega.data.RecipeContext;
import java.util.Map;

@FunctionalInterface
public interface EffectFunction<T> {
    T apply(EffectResult current, Map<String, Object> settings, RecipeContext ctx);
}
