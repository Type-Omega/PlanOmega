/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/provider/GTKeys.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.provider;

import com.typeomega.planomega.data.properties.RecipeProperty;
import com.typeomega.planomega.data.properties.SummaryProperty;

public final class GTKeys {

    private GTKeys() {}

    public static final RecipeProperty<Long> TOTAL_EU = SummaryProperty.<Long>builder("gt.total_eu", 0L).build();
    public static final RecipeProperty<Long> EU_PER_TICK =
            SummaryProperty.<Long>builder("gt.eu_per_tick", 0L).perSec(true).build();
    public static final RecipeProperty<Long> GEN_EU_PER_TICK =
            SummaryProperty.<Long>builder("gt.gen_eu_per_tick", 0L).perSec(true).build();
    public static final RecipeProperty<Integer> COIL_HEAT =
            RecipeProperty.<Integer>builder("gt.coil_heat", 0).build();
    public static final RecipeProperty<String> RECIPE_MAP =
            RecipeProperty.<String>builder("gt.recipe_map", "").build();
    public static final RecipeProperty<Boolean> CLEANROOM =
            RecipeProperty.<Boolean>builder("gt.cleanroom", false).build();
    public static final RecipeProperty<Boolean> RESEARCH =
            RecipeProperty.<Boolean>builder("gt.research", false).build();
    public static final RecipeProperty<Integer> CIRCUIT =
            RecipeProperty.<Integer>builder("gt.circuit", -1).build();
    public static final RecipeProperty<Long> FUSION_THRESHOLD =
            RecipeProperty.<Long>builder("gt.fusion_threshold", 0L).build();
}
