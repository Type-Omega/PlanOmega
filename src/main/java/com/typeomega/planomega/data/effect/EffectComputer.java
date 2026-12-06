/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/effect/EffectComputer.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.effect;

import com.typeomega.planomega.data.MachineProfile;
import com.typeomega.planomega.data.RecipeContext;
import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.properties.RecipeProperty;
import java.util.HashMap;
import java.util.Map;

@FunctionalInterface
public interface EffectComputer {

    EffectResult compute(Map<String, Object> settings, RecipeContext ctx);

    default EffectComputer andThen(final EffectStep step) {
        final EffectComputer first = this;
        return new EffectComputer() {
            @Override
            public EffectResult compute(final Map<String, Object> settings, final RecipeContext ctx) {
                return step.apply(first.compute(settings, ctx), settings, ctx);
            }

            @Override
            public Map<String, Object> routeDefaults(final RecipeContext ctx) {
                final Map<String, Object> merged = new HashMap<>(first.routeDefaults(ctx));
                if (step instanceof final EffectComputer ec) {
                    merged.putAll(ec.routeDefaults(ctx));
                }
                return merged;
            }
        };
    }

    default Map<String, Object> routeDefaults(final RecipeContext ctx) {
        return Map.of();
    }

    default EffectComputer withTotalCost(
            final RecipeProperty<? extends Number> costProperty,
            final EffectFunction<Long> costFn) {
        return (s, ctx) -> {
            final EffectResult res = this.compute(s, ctx);
            final long cost = costFn.apply(res, s, ctx);
            res.energyPerT(cost / res.durationTicks());
            ctx.properties().putIfAbsent(costProperty, cost);
            return res;
        };
    }

    default EffectComputer withAmortizedCost(
            final RecipeProperty<? extends Number> costProperty,
            final EffectFunction<Long> costFn) {
        return (s, ctx) -> {
            final EffectResult res = this.compute(s, ctx);
            final long cost = costFn.apply(res, s, ctx);
            res.energyPerT(cost / res.durationTicks());
            ctx.properties().putIfAbsent(costProperty, cost / res.durationTicks());
            return res;
        };
    }

    default EffectComputer withCostPerT(
            final RecipeProperty<? extends Number> costProperty,
            final EffectFunction<Long> costFn) {
        return (s, ctx) -> {
            final EffectResult res = this.compute(s, ctx);
            final long cost = costFn.apply(res, s, ctx);
            res.energyPerT(cost);
            ctx.properties().putIfAbsent(costProperty, cost);
            return res;
        };
    }

    default EffectComputer computeTotal(final RecipeProperty<? extends Number> costProperty) {
        return (s, ctx) -> {
            final EffectResult res = this.compute(s, ctx);
            ctx.properties().putIfAbsent(costProperty, res.energyPerT() * res.durationTicks() * res.throughputFactor());
            return res;
        };
    }

    default EffectComputer amortizeCost(final RecipeProperty<? extends Number> prop) {
        return (s, ctx) -> {
            final EffectResult res = this.compute(s, ctx);
            if (res.energyPerT() == 0 && res.durationTicks() > 0) {
                final Number total = ctx.getOrDefault(prop, null);
                if (total != null && total.longValue() > 0) {
                    res.energyPerT(total.longValue() / res.durationTicks());
                }
            }
            return res;
        };
    }

    default EffectComputer applyParallelism() {
        return (s, ctx) -> {
            final EffectResult res = this.compute(s, ctx);
            final int parallels = MachineProfile.getInt(s, Settings.PARALLELS.key(), 1);
            res.throughputFactor(res.throughputFactor() * parallels);
            return res;
        };
    }
}
