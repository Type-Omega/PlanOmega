/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/Resources.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.flowchart.Port;
import com.typeomega.planomega.power.Energy;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

public final class Resources {

    private Resources() {}

    public static String key(final Port<?> port) {
        return port.key();
    }

    public static String keyOf(final ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        final var fluidOpt = FluidUtil.getFluidContained(stack);
        if (fluidOpt.isPresent() && !fluidOpt.get().isEmpty()) {
            final ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fluidOpt.get().getFluid());
            if (id != null) return "fluid:" + id;
        }
        final ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null ? "item:" + id : "";
    }

    public static boolean isPower(final String key) {
        return Energy.KEY.equals(key);
    }

    public static boolean isFluid(final String key) {
        return key.startsWith("fluid:");
    }

    @Nullable
    public static FluidStack fluid(final String key) {
        if (!isFluid(key)) return null;
        final ResourceLocation id = ResourceLocation.tryParse(key.substring("fluid:".length()));
        if (id == null) return null;
        final Fluid f = ForgeRegistries.FLUIDS.getValue(id);
        return f != null ? new FluidStack(f, 1000) : null;
    }

    @Nullable
    public static ItemStack item(final String key) {
        if (!key.startsWith("item:")) return null;
        final ResourceLocation id = ResourceLocation.tryParse(key.substring("item:".length()));
        if (id == null) return null;
        final Item item = ForgeRegistries.ITEMS.getValue(id);
        return item != null ? new ItemStack(item, 1) : null;
    }

    public static String name(final String key) {
        if (isPower(key)) return Energy.NAME;
        final FluidStack fluid = fluid(key);
        if (fluid != null && !fluid.isEmpty()) return fluid.getDisplayName().getString();
        final ItemStack item = item(key);
        if (item != null && !item.isEmpty()) {
            try {
                return item.getHoverName().getString();
            } catch (final RuntimeException e) {
                return key;
            }
        }
        return key;
    }
}
