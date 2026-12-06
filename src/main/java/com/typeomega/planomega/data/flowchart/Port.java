/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/Port.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import com.typeomega.planomega.data.properties.ResourceProperty;
import com.typeomega.planomega.ui.mui.Color;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class Port<T> {

    private final ResourceProperty<T> type;
    private final T value;
    private float chance;
    private double exactAmount = Double.NaN;
    public boolean fromModel;
    private List<T> alternatives = List.of();

    public Port(final ResourceProperty<T> type, final T value, final float chance) {
        this.type = type;
        this.value = value;
        this.chance = chance;
    }

    public ResourceProperty<T> getType() {
        return type;
    }

    public T getValue() {
        return value;
    }

    public float getChance() {
        return chance;
    }

    public void setChance(final float chance) {
        this.chance = chance;
    }

    public double getExactAmount() {
        return exactAmount;
    }

    public void setExactAmount(final double exactAmount) {
        this.exactAmount = exactAmount;
    }

    public List<T> getAlternatives() {
        return alternatives;
    }

    public void setAlternatives(final List<T> alternatives) {
        this.alternatives = alternatives;
    }

    public boolean hasChoices() {
        return alternatives.size() > 1;
    }

    public String key() {
        return type.key(value);
    }

    @SuppressWarnings("unchecked")
    public String keyOf(final Object alternative) {
        return type.key((T) alternative);
    }

    public T own() {
        return alternatives.isEmpty() ? value : alternatives.get(0);
    }

    public int choiceIndex() {
        final String key = key();
        for (int i = 0; i < alternatives.size(); i++) {
            if (type.key(alternatives.get(i)).equals(key)) return i;
        }
        return -1;
    }

    @Nullable
    public T alternative(final String key) {
        for (final T alt : alternatives) {
            if (type.key(alt).equals(key)) return alt;
        }
        return null;
    }

    public Port<T> withValue(final T other) {
        final T copy = type.copy(other);
        type.setAmount(copy, getAmount());
        final Port<T> p = new Port<>(type, copy, chance);
        p.exactAmount = exactAmount;
        p.fromModel = fromModel;
        p.alternatives = alternatives;
        return p;
    }

    @SuppressWarnings("unchecked")
    public Port<?> withAlternative(final Object alternative) {
        return withValue((T) alternative);
    }

    public int getAmount() {
        return type.extractAmount(value);
    }

    public double amount() {
        return Double.isNaN(exactAmount) ? getAmount() : exactAmount;
    }

    public String getDisplayName() {
        return type.formatDisplayName(value);
    }

    @Nullable
    public ItemStack getDisplayStack() {
        return type.displayStack(value);
    }

    public int getPinColor(final boolean input) {
        return colorOr(input ? type.getPinInputColor() : type.getPinOutputColor());
    }

    public int getArrowColor() {
        return colorOr(type.getArrowColor());
    }

    private int colorOr(final int fallback) {
        final int rgb = type.color(value);
        if (rgb == -1) return fallback;
        return Color.withAlpha(rgb, Color.getAlpha(fallback));
    }

    @SuppressWarnings("unchecked")
    public boolean canConnect(final Port<?> other) {
        if (!type.equals(other.type)) return false;
        return ((ResourceProperty<Object>) type).canConnect(value, other.value);
    }

    @SuppressWarnings("unchecked")
    public boolean same(final Port<?> other) {
        if (!type.equals(other.type)) return false;
        return ((ResourceProperty<Object>) type).same(value, other.value);
    }

    public void merge(final Port<?> other) {
        final double exact = Double.isNaN(exactAmount) && Double.isNaN(other.exactAmount)
                ? Double.NaN
                : amount() + other.amount();
        final int newAmount = getAmount() + other.getAmount();
        // EN: Avoid 0/0 NaN chance when merging zero-amount ports, which would poison the LP matrix.
        // PT: Evita NaN 0/0 na chance ao mesclar portas de quantidade zero, o que envenenaria a matriz LP.
        // ZH: 合并零数量端口时避免 0/0 产生 NaN 概率，以免污染 LP 矩阵。
        if (newAmount != 0) {
            this.chance = (this.getAmount() * this.chance + other.getAmount() * other.chance) / newAmount;
        }
        type.setAmount(value, newAmount);
        this.exactAmount = exact;
    }

    @Override
    public int hashCode() {
        return type.hashValue(value);
    }
}
