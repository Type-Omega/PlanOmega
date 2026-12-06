/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/power/FluidTank.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.power;

import com.typeomega.planomega.api.RecipePropertyAPI;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.Port;
import com.typeomega.planomega.ui.Resources;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

public final class FluidTank {

    public static final String ID = "fluid-tank";
    public static final String MODE = "mode", CELL = "cell";
    public static final String EMPTY = "empty", FILL = "fill";

    public static final PowerSetting.Select MODE_SETTING = new PowerSetting.Select(
            MODE,
            "Mode",
            List.of(new PowerSetting.Option(EMPTY, "Empty cells"), new PowerSetting.Option(FILL, "Fill cells")),
            EMPTY);

    public static final PowerSource SOURCE = new PowerSource(
            ID,
            "Fluid Tank",
            PowerGroup.OTHER,
            null,
            "Empties cells into their fluid, or fills them, free and instant.",
            List.of(MODE_SETTING),
            read -> new PowerModel(0, List.of(), List.of(), List.of()));

    private FluidTank() {}

    public static boolean is(@Nullable final Node node) {
        return node != null && ID.equals(node.powerSource);
    }

    @Nullable
    public static String cell(final Node node) {
        if (!is(node)) return null;
        final String key = node.powerSettings.get(CELL);
        return key == null || key.isEmpty() ? null : key;
    }

    public static boolean isEmptyMode(final Node node) {
        return !FILL.equals(MODE_SETTING.value(node.powerSettings.get(MODE)));
    }

    public static void set(final Node node, final String cellKey, final boolean empty) {
        node.powerSettings.put(CELL, cellKey);
        node.powerSettings.put(MODE, empty ? EMPTY : FILL);
        node.refresh();
    }

    public static void clear(final Node node) {
        node.powerSettings.remove(CELL);
        node.refresh();
    }

    @Nullable
    public static String take(@Nullable final String key, final boolean supply) {
        return key;
    }

    public static boolean hold(final Node node, final String cellKey, final boolean empty) {
        set(node, cellKey, empty);
        return true;
    }

    public static void release(final Node node) {
        clear(node);
    }

    public static boolean build(final Node node) {
        if (!is(node)) return false;
        node.machineName = SOURCE.name();
        node.inputs.clear();
        node.outputs.clear();
        node.properties.clear();
        node.powerModel = new PowerModel(0, List.of(), List.of(), List.of());

        final String key = cell(node);
        if (key == null) return true;
        final ItemStack filled = Resources.item(key);
        if (filled == null || filled.isEmpty()) return true;
        final var fluidOpt = FluidUtil.getFluidContained(filled);
        if (fluidOpt.isEmpty() || fluidOpt.get().isEmpty()) return true;
        final FluidStack fluid = fluidOpt.get().copy();

        if (isEmptyMode(node)) {
            node.inputs.add(new Port<>(RecipePropertyAPI.ITEM, filled.copy(), 1f));
            node.outputs.add(new Port<>(RecipePropertyAPI.FLUID, fluid, 1f));
        } else {
            node.inputs.add(new Port<>(RecipePropertyAPI.FLUID, fluid, 1f));
            node.outputs.add(new Port<>(RecipePropertyAPI.ITEM, filled.copy(), 1f));
        }
        return true;
    }
}
