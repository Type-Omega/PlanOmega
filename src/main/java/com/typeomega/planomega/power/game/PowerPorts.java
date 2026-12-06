/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/power/game/PowerPorts.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.power.game;

import com.typeomega.planomega.api.RecipePropertyAPI;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.Port;
import com.typeomega.planomega.power.CustomRate;
import com.typeomega.planomega.power.Energy;
import com.typeomega.planomega.power.FluidTank;
import com.typeomega.planomega.power.PowerModel;
import com.typeomega.planomega.power.PowerRegistry;
import com.typeomega.planomega.power.PowerResources;
import com.typeomega.planomega.power.PowerSource;
import com.typeomega.planomega.ui.theme.Fmt;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

public final class PowerPorts {

    public static final int DURATION_TICKS = 20;

    private PowerPorts() {}

    public static void build(final Node node) {
        if (CustomRate.is(node)) {
            CustomRate.build(node);
            return;
        }
        if (FluidTank.is(node)) {
            FluidTank.build(node);
            return;
        }
        node.inputs.clear();
        node.outputs.clear();
        node.properties.clear();
        final PowerSource source = PowerRegistry.get(node.powerSource);
        if (source == null) {
            node.powerModel = null;
            return;
        }
        final PowerModel model = source.compute(node.powerSettings);
        node.powerModel = model;
        node.machineName = source.name();
        node.properties.put(RecipePropertyAPI.DURATION_TICKS, DURATION_TICKS);
        if (model.euPerTick() > 0) {
            final double perSecond = model.euPerTick() * 20;
            final Port<Energy> eu = new Port<>(RecipePropertyAPI.POWER, new Energy(perSecond), 1f);
            eu.setExactAmount(perSecond);
            node.outputs.add(eu);
        }
        for (final PowerModel.Flow flow : model.inputs()) {
            final Port<?> port = port(flow);
            if (port != null) node.inputs.add(port);
        }
        for (final PowerModel.Flow flow : model.outputs()) {
            final Port<?> port = port(flow);
            if (port != null) node.outputs.add(port);
        }
    }

    public static List<PowerModel.Stat> unported(final PowerModel model) {
        final List<PowerModel.Stat> lines = new ArrayList<>();
        addUnported(model.inputs(), "in", lines);
        addUnported(model.outputs(), "out", lines);
        return lines;
    }

    private static void addUnported(
            final List<PowerModel.Flow> flows, final String dir, final List<PowerModel.Stat> lines) {
        for (final PowerModel.Flow flow : flows) {
            if (port(flow) == null) {
                final String unit = flow.unit() == PowerModel.Unit.L ? "L/s" : "/s";
                lines.add(new PowerModel.Stat(flow.name(), Fmt.compact(flow.perSecond()) + " " + unit + " " + dir));
            }
        }
    }

    @Nullable
    public static Port<?> port(final PowerModel.Flow flow) {
        final PowerResources.Ref ref = PowerResources.resolve(flow.name());
        if (ref == null) return null;
        if (flow.unit() == PowerModel.Unit.L && ref.fluid()) {
            final ResourceLocation id = ResourceLocation.tryParse(ref.id);
            final Fluid fluid = id != null ? ForgeRegistries.FLUIDS.getValue(id) : null;
            if (fluid == null) return null;
            final FluidStack fs = new FluidStack(fluid, Math.max(1, (int) Math.round(flow.perSecond())));
            final Port<FluidStack> p = new Port<>(RecipePropertyAPI.FLUID, fs, 1f);
            p.setExactAmount(flow.perSecond());
            return p;
        }
        if (flow.unit() == PowerModel.Unit.ITEM && !ref.fluid()) {
            final ResourceLocation id = ResourceLocation.tryParse(ref.id);
            final Item item = id != null ? ForgeRegistries.ITEMS.getValue(id) : null;
            if (item == null) return null;
            final ItemStack stack = new ItemStack(item, Math.max(1, (int) Math.round(flow.perSecond())));
            final Port<ItemStack> p = new Port<>(RecipePropertyAPI.ITEM, stack, 1f);
            p.setExactAmount(flow.perSecond());
            return p;
        }
        return null;
    }
}
