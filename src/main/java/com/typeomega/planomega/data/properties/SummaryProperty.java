/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/properties/SummaryProperty.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.properties;

import com.typeomega.planomega.client.GuiHelper;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;

public class SummaryProperty<T> extends RecipeProperty<T> {

    private final Function<Float, String> amountFormatter;

    protected SummaryProperty(
            final String key,
            final T defaultValue,
            final boolean perSec,
            @Nullable final Function<T, String> displayFormatter,
            final Function<Float, String> amountFormatter) {
        super(key, defaultValue, perSec, displayFormatter);
        this.amountFormatter = amountFormatter;
    }

    public String formatAmount(final float value) {
        return amountFormatter.apply(value);
    }

    public static <B> Builder<B> builder(final String key, final B defaultValue) {
        return new Builder<>(key, defaultValue);
    }

    public static class Builder<T> extends RecipeProperty.Builder<T> {
        protected Function<Float, String> amountFormatter = GuiHelper::formatRate;

        protected Builder(final String key, final T defaultValue) {
            super(key, defaultValue);
        }

        @Override
        public Builder<T> perSec(final boolean perSec) {
            super.perSec(perSec);
            return this;
        }

        @Override
        public Builder<T> displayFormatter(@Nullable final Function<T, String> displayFormatter) {
            super.displayFormatter(displayFormatter);
            return this;
        }

        public Builder<T> amountFormatter(final Function<Float, String> amountFormatter) {
            this.amountFormatter = amountFormatter;
            return this;
        }

        @Override
        public SummaryProperty<T> build() {
            return new SummaryProperty<>(key, defaultValue, perSec, displayFormatter, amountFormatter);
        }
    }
}
