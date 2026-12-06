/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/power/CustomRate.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.power;

import com.typeomega.planomega.api.RecipePropertyAPI;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.Port;
import com.typeomega.planomega.ui.Resources;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

public final class CustomRate {

    public static final String ID = "custom-rate";
    public static final String MODE = "mode", RATE = "rate", RESOURCE = "resource";
    public static final String SUPPLY = "supply", REQUEST = "request";
    public static final double DEFAULT_RATE = 1;

    public static final PowerSetting.Select MODE_SETTING = new PowerSetting.Select(
            MODE,
            "Mode",
            List.of(new PowerSetting.Option(SUPPLY, "Supply"), new PowerSetting.Option(REQUEST, "Request")),
            SUPPLY);
    public static final PowerSetting.Number RATE_SETTING =
            new PowerSetting.Number(RATE, "Rate", 0, 1e12, 1, DEFAULT_RATE);

    public static final PowerSource SOURCE = new PowerSource(
            ID,
            "Custom Rate",
            PowerGroup.OTHER,
            null,
            "Supplies or drains any resource at a rate you set.",
            List.of(MODE_SETTING, RATE_SETTING),
            read -> new PowerModel(0, List.of(), List.of(), List.of()));

    private CustomRate() {}

    public static boolean is(@Nullable final Node node) {
        return node != null && ID.equals(node.powerSource);
    }

    @Nullable
    public static String resource(final Node node) {
        if (!is(node)) return null;
        final String key = node.powerSettings.get(RESOURCE);
        return key == null || key.isEmpty() ? null : key;
    }

    public static boolean isSupply(final Node node) {
        return !REQUEST.equals(MODE_SETTING.value(node.powerSettings.get(MODE)));
    }

    public static double rate(final Node node) {
        return RATE_SETTING.value(node.powerSettings.get(RATE));
    }

    public static void set(final Node node, final String resourceKey, final boolean supply) {
        node.powerSettings.put(RESOURCE, resourceKey);
        node.powerSettings.put(MODE, supply ? SUPPLY : REQUEST);
        node.refresh();
    }

    public static void clear(final Node node) {
        node.powerSettings.remove(RESOURCE);
        node.refresh();
    }

    public static void hold(final Node node, final String resourceKey, final boolean supply) {
        set(node, resourceKey, supply);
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

        final String key = resource(node);
        if (key == null) return true;
        final double rate = rate(node);
        final Port<?> port = portFor(key, rate);
        if (port == null) return true;
        (isSupply(node) ? node.outputs : node.inputs).add(port);
        return true;
    }

    @Nullable
    private static Port<?> portFor(final String key, final double rate) {
        if (Resources.isPower(key)) {
            final Port<Energy> p = new Port<>(RecipePropertyAPI.POWER, new Energy(rate * 20.0), 1f);
            p.setExactAmount(rate * 20.0);
            return p;
        }
        if (Resources.isFluid(key)) {
            final FluidStack fs = Resources.fluid(key);
            if (fs == null || fs.isEmpty()) return null;
            fs.setAmount(Math.max(1, (int) Math.round(rate)));
            final Port<FluidStack> p = new Port<>(RecipePropertyAPI.FLUID, fs, 1f);
            p.setExactAmount(rate);
            return p;
        }
        final ItemStack is = Resources.item(key);
        if (is == null || is.isEmpty()) return null;
        is.setCount(Math.max(1, (int) Math.round(rate)));
        final Port<ItemStack> p = new Port<>(RecipePropertyAPI.ITEM, is, 1f);
        p.setExactAmount(rate);
        return p;
    }

    public static void seedDefaults(final Node node) {
        node.powerSettings.putIfAbsent(MODE, SUPPLY);
        node.powerSettings.putIfAbsent(RATE, String.valueOf((int) DEFAULT_RATE));
        node.setMachineCountFixed(true);
        node.setMachineCountExact(true);
        node.machineConfig.setMachineCount(1);
    }

    public static Map<String, String> defaultSettings(final boolean supply, final double rate) {
        return Map.of(MODE, supply ? SUPPLY : REQUEST, RATE, String.valueOf(rate));
    }
}
