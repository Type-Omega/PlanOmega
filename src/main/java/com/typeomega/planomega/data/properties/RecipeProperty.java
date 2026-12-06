/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/properties/RecipeProperty.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.properties;

import com.typeomega.planomega.util.Lang;
import java.util.Objects;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;

public class RecipeProperty<T> {

    private final String key;
    private final T defaultValue;
    private final boolean perSec;
    @Nullable
    private final Function<T, String> displayFormatter;

    protected RecipeProperty(
            final String key,
            final T defaultValue,
            final boolean perSec,
            @Nullable final Function<T, String> displayFormatter) {
        this.key = key;
        this.defaultValue = defaultValue;
        this.perSec = perSec;
        this.displayFormatter = displayFormatter;
    }

    public String getKey() {
        return key;
    }

    public T getDefaultValue() {
        return defaultValue;
    }

    public boolean isPerSec() {
        return perSec;
    }

    public String displayName() {
        return Lang.tr("planomega.properties." + key);
    }

    public String formatDisplayName(final T value) {
        if (displayFormatter == null) return displayName();
        return displayFormatter.apply(value);
    }

    public static <B> Builder<B> builder(final String key, final B defaultValue) {
        return new Builder<>(key, defaultValue);
    }

    public static class Builder<T> {
        protected final String key;
        protected final T defaultValue;
        protected boolean perSec = false;
        @Nullable
        protected Function<T, String> displayFormatter = null;

        protected Builder(final String key, final T defaultValue) {
            this.key = key;
            this.defaultValue = defaultValue;
        }

        public Builder<T> perSec(final boolean perSec) {
            this.perSec = perSec;
            return this;
        }

        public Builder<T> displayFormatter(@Nullable final Function<T, String> displayFormatter) {
            this.displayFormatter = displayFormatter;
            return this;
        }

        public RecipeProperty<T> build() {
            return new RecipeProperty<>(key, defaultValue, perSec, displayFormatter);
        }
    }

    @Override
    public boolean equals(final Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        final RecipeProperty<?> that = (RecipeProperty<?>) o;
        return Objects.equals(key, that.key);
    }

    @Override
    public int hashCode() {
        return Objects.hash(key);
    }
}
