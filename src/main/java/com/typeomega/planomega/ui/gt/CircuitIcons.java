/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/gt/CircuitIcons.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui.gt;

import com.gregtechceu.gtceu.common.item.IntCircuitBehaviour;
import com.typeomega.planomega.ui.mui.GuiDraw;
import com.typeomega.planomega.ui.theme.Hyb;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Renders a GTCEu Modern programmed circuit badge in the machine well's top-left corner.
 */
public final class CircuitIcons {

    private CircuitIcons() {}

    public static ItemStack circuitStack(final int config) {
        try {
            final Item item = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse("gtceu:programmed_circuit"));
            if (item == null || item == Items.AIR) return ItemStack.EMPTY;
            final ItemStack stack = new ItemStack(item);
            IntCircuitBehaviour.setCircuitConfiguration(stack, Math.max(0, Math.min(32, config)));
            return stack;
        } catch (Throwable ignored) {
            return ItemStack.EMPTY;
        }
    }

    public static void draw(final int config, final float x, final float y, final float size) {
        if (config < 0) return;
        Hyb.well(x, y, size, size, Hyb.KEY_LO, Hyb.SHADOW, Hyb.HIGHLIGHT);
        final ItemStack stack = circuitStack(config);
        if (!stack.isEmpty()) {
            Hyb.item(stack, x + 2, y + 2, size - 4, 0);
        }
        final String num = String.valueOf(config);
        final int w = Hyb.width(num);
        final var pose = GuiDraw.graphics().pose();
        pose.pushPose();
        pose.translate(0, 0, 100);
        Hyb.text(num, x + size - w - 2, y + size - 9, 1f, Hyb.INK, true);
        pose.popPose();
    }
}
