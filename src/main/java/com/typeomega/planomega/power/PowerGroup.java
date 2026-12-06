/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/power/PowerGroup.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.power;

/** Generator and non-recipe card groups for GTCEu Modern. */
public enum PowerGroup {

    /** Planning cards (custom rate, fluid tank), listed in {@link PowerRegistry#others()}. */
    OTHER("other", "Other", "Planning cards and fluid tanks."),
    BURNERS("burners", "Generators", "Singleblocks: 1A of their tier from fuel."),
    ENGINES("engines", "Combustion Engines", "Large & Extreme Combustion Engines."),
    STEAM("steam", "Large Boilers", "Large Boilers producing steam."),
    TURBINES("turbines", "Large Turbines", "Steam, gas, and plasma turbines.");

    public final String id;
    public final String title;
    public final String blurb;

    PowerGroup(final String id, final String title, final String blurb) {
        this.id = id;
        this.title = title;
        this.blurb = blurb;
    }
}
