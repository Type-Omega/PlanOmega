/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/effect/EffectResult.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.effect;

import org.jetbrains.annotations.Nullable;

public class EffectResult {

    private int durationTicks;
    private long costPerT;
    private int throughputFactor;
    private double exactDuration = Double.NaN, exactEnergy = Double.NaN;
    @Nullable
    private double[] inputMultipliers, outputMultipliers;
    @Nullable
    private String stall;
    @Nullable
    private Object detail;

    public EffectResult(final int durationTicks, final long costPerT, final int throughputFactor) {
        this.durationTicks = durationTicks;
        this.costPerT = costPerT;
        this.throughputFactor = throughputFactor;
    }

    public int durationTicks() {
        return durationTicks;
    }

    public long energyPerT() {
        return costPerT;
    }

    public int throughputFactor() {
        return throughputFactor;
    }

    public void durationTicks(final int value) {
        this.durationTicks = value;
        this.exactDuration = Double.NaN;
    }

    public void energyPerT(final long value) {
        this.costPerT = value;
        this.exactEnergy = Double.NaN;
    }

    public void throughputFactor(final int value) {
        this.throughputFactor = value;
    }

    public double duration() {
        return Double.isNaN(exactDuration) ? durationTicks : exactDuration;
    }

    public double energy() {
        return Double.isNaN(exactEnergy) ? costPerT : exactEnergy;
    }

    public EffectResult exact(final double duration, final double energy) {
        this.durationTicks = (int) Math.max(1, Math.round(duration));
        this.costPerT = Math.round(energy);
        this.exactDuration = duration;
        this.exactEnergy = energy;
        return this;
    }

    public double inputMultiplier(final int index) {
        return inputMultipliers != null && index < inputMultipliers.length ? inputMultipliers[index] : 1;
    }

    public double outputMultiplier(final int index) {
        return outputMultipliers != null && index < outputMultipliers.length ? outputMultipliers[index] : 1;
    }

    public EffectResult multipliers(@Nullable final double[] inputs, @Nullable final double[] outputs) {
        this.inputMultipliers = inputs;
        this.outputMultipliers = outputs;
        return this;
    }

    @Nullable
    public String stall() {
        return stall;
    }

    public EffectResult stall(@Nullable final String reason) {
        this.stall = reason;
        return this;
    }

    @Nullable
    public Object detail() {
        return detail;
    }

    public EffectResult detail(@Nullable final Object value) {
        this.detail = value;
        return this;
    }
}
