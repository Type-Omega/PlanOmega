/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/power/Energy.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.power;

/**
 * EU as a resource: what a generator's output port holds. Per craft, and a generator's craft is one second, so the
 * amount is EU per second (twenty times EU/t), as every flow is; only the display turns it into EU/t. Nothing
 * consumes it through a port (machines draw power through their EU/t), so its wires only ever end on drawers.
 */
public final class Energy {

    public static final String KEY = "power:eu";
    public static final String NAME = "EU";
    // EN: Amber #FBBF24 matches the POWER button and EU wires in the reference planner.
    // PT: Âmbar #FBBF24 corresponde ao botão POWER e fios de EU no planner de referência.
    // ZH: 琥珀色 #FBBF24 与参考规划器中的 POWER 按钮和 EU 线缆一致。
    public static final int AMBER = 0xFBBF24;

    public double perCraft;

    public Energy(final double perCraft) {
        this.perCraft = perCraft;
    }
}
