/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/properties/ResourceProperty.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.properties;

import com.typeomega.planomega.client.GuiHelper;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class ResourceProperty<T> extends SummaryProperty<T> {

    private final ToIntFunction<T> amountExtractor;
    private final BiConsumer<T, Integer> amountUpdater;
    private final BiPredicate<T, T> connectionChecker;
    @Nullable
    private final BiPredicate<T, T> sameChecker;
    private final ToIntFunction<T> hashCodeExtractor;
    private final Function<T, String> keyExtractor;
    private final UnaryOperator<T> copier;
    private final Function<T, ItemStack> displayStackProvider;
    private final ToIntFunction<T> colorProvider;
    private final int pinInputColor;
    private final int pinOutputColor;
    private final int arrowColor;

    private ResourceProperty(final Builder<T> b) {
        super(b.key, b.defaultValue, b.perSec, b.displayFormatter, b.amountFormatter);
        this.amountExtractor = b.amountExtractor;
        this.amountUpdater = b.amountUpdater;
        this.connectionChecker = b.connectionChecker;
        this.sameChecker = b.sameChecker;
        this.hashCodeExtractor = b.hashCodeExtractor;
        this.keyExtractor = b.keyExtractor;
        this.copier = b.copier;
        this.displayStackProvider = b.displayStackProvider;
        this.colorProvider = b.colorProvider;
        this.pinInputColor = b.pinInputColor;
        this.pinOutputColor = b.pinOutputColor;
        this.arrowColor = b.arrowColor;
    }

    @Override
    public String displayName() {
        return getKey();
    }

    public int extractAmount(final T value) {
        return amountExtractor.applyAsInt(value);
    }

    public void setAmount(final T value, final int newAmount) {
        amountUpdater.accept(value, newAmount);
    }

    public boolean canConnect(final T a, final T b) {
        return connectionChecker.test(a, b);
    }

    public boolean same(final T a, final T b) {
        return sameChecker != null ? sameChecker.test(a, b) : connectionChecker.test(a, b);
    }

    public int hashValue(final T value) {
        return hashCodeExtractor.applyAsInt(value);
    }

    public String key(final T value) {
        return keyExtractor.apply(value);
    }

    public T copy(final T value) {
        return copier.apply(value);
    }

    @Nullable
    public ItemStack displayStack(final T value) {
        return displayStackProvider.apply(value);
    }

    public int color(final T value) {
        return colorProvider.applyAsInt(value);
    }

    public int getPinInputColor() {
        return pinInputColor;
    }

    public int getPinOutputColor() {
        return pinOutputColor;
    }

    public int getArrowColor() {
        return arrowColor;
    }

    public static <B> Builder<B> builder(final String key, final B defaultValue) {
        return new Builder<>(key, defaultValue);
    }

    public static class Builder<T> extends SummaryProperty.Builder<T> {
        private ToIntFunction<T> amountExtractor = v -> 1;
        private BiConsumer<T, Integer> amountUpdater = (v, amount) -> {};
        private BiPredicate<T, T> connectionChecker = (a, b) -> true;
        @Nullable
        private BiPredicate<T, T> sameChecker = null;
        private ToIntFunction<T> hashCodeExtractor = Objects::hashCode;
        private Function<T, String> keyExtractor = String::valueOf;
        private UnaryOperator<T> copier = v -> v;
        private Function<T, ItemStack> displayStackProvider = v -> null;
        private ToIntFunction<T> colorProvider = v -> -1;
        private int pinInputColor = 0xFFFFFFFF;
        private int pinOutputColor = 0xFFFFFFFF;
        private int arrowColor = 0xFFFFFFFF;

        protected Builder(final String key, final T defaultValue) {
            super(key, defaultValue);
            this.amountFormatter = GuiHelper::formatRate;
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

        @Override
        public Builder<T> amountFormatter(final Function<Float, String> amountFormatter) {
            super.amountFormatter(amountFormatter);
            return this;
        }

        public Builder<T> amountExtractor(final ToIntFunction<T> fn) {
            this.amountExtractor = fn;
            return this;
        }

        public Builder<T> amountUpdater(final BiConsumer<T, Integer> fn) {
            this.amountUpdater = fn;
            return this;
        }

        public Builder<T> connectionChecker(final BiPredicate<T, T> fn) {
            this.connectionChecker = fn;
            return this;
        }

        public Builder<T> sameChecker(@Nullable final BiPredicate<T, T> fn) {
            this.sameChecker = fn;
            return this;
        }

        public Builder<T> hashCodeExtractor(final ToIntFunction<T> fn) {
            this.hashCodeExtractor = fn;
            return this;
        }

        public Builder<T> keyExtractor(final Function<T, String> fn) {
            this.keyExtractor = fn;
            return this;
        }

        public Builder<T> copier(final UnaryOperator<T> fn) {
            this.copier = fn;
            return this;
        }

        public Builder<T> displayStackProvider(final Function<T, ItemStack> fn) {
            this.displayStackProvider = fn;
            return this;
        }

        public Builder<T> colorProvider(final ToIntFunction<T> fn) {
            this.colorProvider = fn;
            return this;
        }

        public Builder<T> pinInputColor(final int c) {
            this.pinInputColor = c;
            return this;
        }

        public Builder<T> pinOutputColor(final int c) {
            this.pinOutputColor = c;
            return this;
        }

        public Builder<T> arrowColor(final int c) {
            this.arrowColor = c;
            return this;
        }

        @Override
        public ResourceProperty<T> build() {
            return new ResourceProperty<>(this);
        }
    }
}
