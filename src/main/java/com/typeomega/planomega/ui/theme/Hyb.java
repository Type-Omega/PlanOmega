/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/theme/Hyb.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui.theme;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.typeomega.planomega.ui.PlannerSettings;
import com.typeomega.planomega.ui.mui.GuiDraw;
import com.typeomega.planomega.ui.sound.Sfx;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * The hybrid look: Factory Flow's card palette and bevels, NEI/EMI slots, GregTech's tier colours, and the game font.
 */
public final class Hyb {

    public static final float FIGURE = 1.5f;

    // Factory Flow card ramp (globals.css tokens).
    public static final int INK = 0xFFE8E9EE;
    public static final int MUTED = 0xFF9A9CA4;
    public static final int FRAME = 0xFF3C3E45;
    public static final int RING = 0xFF52545C;
    public static final int HIGHLIGHT = 0xFF5A5C65;
    public static final int SHADOW = 0xFF1D1F23;
    public static final int TILE = 0xFF36383F;
    public static final int TILE_EDGE = 0xFF25272C;
    public static final int TILE_HI = 0xFF4E5058;
    public static final int KEY = 0xFF26282D;
    public static final int KEY_HOVER = 0xFF2D2F35;
    public static final int KEY_EDGE = 0xFF111317;
    public static final int KEY_HI = 0xFF4A4C54;
    public static final int KEY_LO = 0xFF17191D;
    public static final int NAMEBAR = 0xFF2D2F35;
    public static final int WELL = 0xFF4A4C54;
    public static final int PICTURE = 0xFF1A1C20;
    public static final int CANVAS = 0xFF141414;
    public static final int CANVAS_DOT = 0xFF26282D;
    public static final int GOLD = 0xFFFFD257;
    public static final int SELECTION = 0xFF22D3EE;
    public static final int LIT = 0xFFFFD257;
    public static final int MENU = 0xFF3C3E45;
    public static final int MENU_HOVER = 0xFF4E5058;
    public static final int RED_INK = 0xFFE05252;
    public static final int AMBER_INK = 0xFFE0A63A;
    public static final int ENERGY = 0xFFFCD34D, ENERGY_TAIL = 0xFF8C7D4C, ENERGY_QUIET = 0xFFC9AE5A;
    public static final int SOURCE_INK = 0xFF78B6F4;
    public static final int PRODUCT_INK = 0xFFF59A5C;
    public static final int OK_INK = 0xFF5EE9B5;

    // Item & fluid slots.
    public static final int SLOT_ITEM = 0xFF8B8B8B;
    public static final int SLOT_ITEM_TL = 0xFF373737;
    public static final int SLOT_ITEM_BR = 0xFFFFFFFF;
    public static final int SLOT_FLUID = 0xFF2B2B2B;
    public static final int SLOT_FLUID_TL = 0xFF151515;
    public static final int SLOT_FLUID_BR = 0xFF5A5A5A;

    public record Tier(String name, int bg, int border, int text, boolean underline) {}

    private static final Tier[] TIERS = {
        new Tier("ULV", 0xFFFF5555, 0xFF8C2F2F, 0xFFFFFFFF, false),
        new Tier("LV", 0xFF00AA00, 0xFF005E00, 0xFFFFFFFF, false),
        new Tier("MV", 0xFFFFAA00, 0xFF8C5E00, 0xFF111111, false),
        new Tier("HV", 0xFFFFFF55, 0xFF8C8C2F, 0xFF111111, false),
        new Tier("EV", 0xFF555555, 0xFF2F2F2F, 0xFFFFFFFF, false),
        new Tier("IV", 0xFF5555FF, 0xFF2F2F8C, 0xFFFFFFFF, false),
        new Tier("LuV", 0xFFFF55FF, 0xFF8C2F8C, 0xFFFFFFFF, false),
        new Tier("ZPM", 0xFF55FFFF, 0xFF2F8C8C, 0xFF111111, false),
        new Tier("UV", 0xFF00AA00, 0xFF005E00, 0xFFFFFFFF, true),
        new Tier("UHV", 0xFFAA0000, 0xFF5E0000, 0xFFFFFFFF, true),
        new Tier("UEV", 0xFFAA00AA, 0xFF5E005E, 0xFFFFFFFF, true),
        new Tier("UIV", 0xFF0000AA, 0xFF00005E, 0xFFFFFFFF, true),
        new Tier("UXV", 0xFFAA0000, 0xFF5E0000, 0xFFFFFFFF, true),
        new Tier("OpV", 0xFF5555FF, 0xFF2F2F8C, 0xFFFFFFFF, true),
        new Tier("MAX", 0xFFFFFFFF, 0xFF8C8C8C, 0xFF111111, true)
    };
    private static final Tier NO_TIER = new Tier("OFF", 0xFF4A4C54, 0xFF1D1F23, 0xFFE8E9EE, false);

    private Hyb() {}

    public static int seeThrough(final int argb) {
        return seeThrough(argb, 0);
    }

    public static int seeThrough(final int argb, final float floor) {
        final float a = Math.max(floor, PlannerSettings.backgroundAlpha());
        return a >= 1f ? argb : (Math.round((argb >>> 24) * a) << 24) | (argb & 0xFFFFFF);
    }

    public static void click() {
        Sfx.CLICK.play();
    }

    public static int tierTag(
            final String tier, @Nullable final String extra, final float x, final float textY) {
        final Tier t = tier(tier);
        float cx = x;
        if (extra != null && !extra.isEmpty()) cx += smallChip(extra, t, false, cx, textY) + TAG_GAP;
        cx += smallChip(t.name(), t, t.underline(), cx, textY);
        return Math.round(cx - x);
    }

    public static int tierTagWidth(final String tier, @Nullable final String extra) {
        final int tierW = width(tier(tier).name()) + 6;
        return extra == null || extra.isEmpty() ? tierW : width(extra) + 6 + TAG_GAP + tierW;
    }

    private static final int TAG_GAP = 2;

    private static int smallChip(
            final String label, final Tier t, final boolean underline, final float x, final float textY) {
        final int w = width(label) + 6, h = 12;
        final float y = textY - 2;
        rect(x, y, w, h, t.border());
        rect(x + 1, y + 1, w - 2, h - 2, t.bg());
        final int ink = contrastInk(t.bg());
        text(label, x + 3, textY, 1f, ink, false);
        if (underline) rect(x + 3, textY + 7, width(label) - 1, 1, ink);
        return w;
    }

    public static int contrastInk(final int bg) {
        final float l = (0.2126f * ((bg >> 16) & 0xFF) + 0.7152f * ((bg >> 8) & 0xFF) + 0.0722f * (bg & 0xFF)) / 255f;
        return l > 0.5f ? 0xFF111111 : 0xFFFFFFFF;
    }

    public static Tier tier(final String name) {
        for (final Tier t : TIERS) if (t.name.equalsIgnoreCase(name)) return t;
        return NO_TIER;
    }

    public static Font font() {
        return Minecraft.getInstance().font;
    }

    public static int width(final String s) {
        return font().width(s);
    }

    public static float fadeOut;

    public static int faded(final int argb) {
        if (fadeOut <= 0) return argb;
        final int a = Math.round((argb >>> 24) * (1 - Math.min(1, fadeOut)));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    public static void rect(final float x, final float y, final float w, final float h, final int color) {
        final int argb = faded(color);
        if (fadeOut > 0 && (argb >>> 24) == 0) return;
        if (batching) {
            vertex(x, y, argb);
            vertex(x, y + h, argb);
            vertex(x + w, y + h, argb);
            vertex(x, y, argb);
            vertex(x + w, y + h, argb);
            vertex(x + w, y, argb);
            return;
        }
        GuiDraw.drawRect(x, y, w, h, argb);
    }

    private static boolean batching;
    private static float[] batchXY = new float[6144];
    private static int[] batchColor = new int[3072];
    private static int batchCount;

    public static void beginBatch() {
        batching = true;
        batchCount = 0;
    }

    public static boolean batching() {
        return batching;
    }

    public static void endBatch() {
        batching = false;
        final int n = batchCount;
        if (n == 0) return;
        final Matrix4f mat = GuiDraw.graphics().pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        final BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < n; i++) {
            final int c = batchColor[i];
            buf.vertex(mat, batchXY[2 * i], batchXY[2 * i + 1], 0)
                    .color((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, c >>> 24)
                    .endVertex();
        }
        Tesselator.getInstance().end();
    }

    private static void vertex(final float x, final float y, final int color) {
        final int argb = faded(color);
        if (batchCount == batchColor.length) {
            batchColor = Arrays.copyOf(batchColor, batchCount * 2);
            batchXY = Arrays.copyOf(batchXY, batchCount * 4);
        }
        batchXY[2 * batchCount] = x;
        batchXY[2 * batchCount + 1] = y;
        batchColor[batchCount++] = argb;
    }

    public static void bevel(
            final float x,
            final float y,
            final float w,
            final float h,
            final int fill,
            final int light,
            final int dark,
            final int edge,
            final int band) {
        final boolean own = !batching;
        if (own) beginBatch();
        if (edge != 0) rect(x - 1, y - 1, w + 2, h + 2, edge);
        rect(x, y, w, h, fill);
        rect(x, y, w, band, light);
        rect(x, y, band, h, light);
        rect(x, y + h - band, w, band, dark);
        rect(x + w - band, y, band, h, dark);
        if (own) endBatch();
    }

    public static void roundRect(
            final float x,
            final float y,
            final float w,
            final float h,
            final float r,
            final int argb,
            final boolean top,
            final boolean bottom) {
        final boolean own = !batching;
        if (own) beginBatch();
        final int rows = r <= 0 ? 0 : (int) Math.min(Math.ceil(r), Math.floor(h / 2));
        for (int i = 0; i < rows; i++) {
            final float dy = r - i - 0.5f;
            final float in = Math.round(r - (float) Math.sqrt(Math.max(0, r * r - dy * dy)));
            rect(x + (top ? in : 0), y + i, w - (top ? 2 * in : 0), 1, argb);
            rect(x + (bottom ? in : 0), y + h - 1 - i, w - (bottom ? 2 * in : 0), 1, argb);
        }
        rect(x, y + rows, w, h - 2 * rows, argb);
        if (own) endBatch();
    }

    public static void roundRect(final float x, final float y, final float w, final float h, final float r, final int argb) {
        roundRect(x, y, w, h, r, argb, true, true);
    }

    public static void well(
            final float x, final float y, final float w, final float h, final int fill, final int dark, final int light) {
        final boolean own = !batching;
        if (own) beginBatch();
        rect(x, y, w, h, fill);
        rect(x, y, w, 1, dark);
        rect(x, y, 1, h, dark);
        rect(x, y + h - 1, w, 1, light);
        rect(x + w - 1, y, 1, h, light);
        if (own) endBatch();
    }

    public static void cardFrame(final float x, final float y, final float w, final float h) {
        final boolean own = !batching;
        if (own) beginBatch();
        rect(x, y, w, h, RING);
        rect(x + 1, y + 1, w - 2, h - 2, FRAME);
        rect(x + 1, y + 1, w - 2, 1, HIGHLIGHT);
        rect(x + 1, y + 1, 1, h - 2, HIGHLIGHT);
        rect(x + 1, y + h - 2, w - 2, 1, SHADOW);
        rect(x + w - 2, y + 1, 1, h - 2, SHADOW);
        if (own) endBatch();
    }

    public static void tile(final float x, final float y, final float w, final float h) {
        final boolean own = !batching;
        if (own) beginBatch();
        rect(x, y, w, h, TILE_EDGE);
        rect(x + 1, y + 1, w - 2, h - 2, TILE);
        rect(x + 1, y + 1, w - 2, 1, TILE_HI);
        rect(x + 1, y + 1, 1, h - 2, TILE_HI);
        if (own) endBatch();
    }

    public static void texture(final ResourceLocation loc, final float x, final float y, final float w, final float h) {
        GuiDraw.graphics().blit(loc, Math.round(x), Math.round(y), 0, 0, Math.round(w), Math.round(h), Math.round(w), Math.round(h));
    }

    public static int mix(final int a, final int b, final float share) {
        final float s = Math.max(0, Math.min(1, share));
        final int r = Math.round(((a >> 16) & 0xFF) * s + ((b >> 16) & 0xFF) * (1 - s));
        final int g = Math.round(((a >> 8) & 0xFF) * s + ((b >> 8) & 0xFF) * (1 - s));
        final int bl = Math.round((a & 0xFF) * s + (b & 0xFF) * (1 - s));
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    public static void dropShadow(final float x, final float y, final float w, final float h) {
        final boolean own = !batching;
        if (own) beginBatch();
        for (int i = 3; i >= 0; i--) {
            final float grow = i * 2;
            rect(x + 6 - grow, y + 8 - grow, w + 2 * grow, h + 2 * grow, 0x18000000);
        }
        if (own) endBatch();
    }

    public static void triangle(
            final float x1,
            final float y1,
            final float x2,
            final float y2,
            final float x3,
            final float y3,
            final int argb) {
        if (batching) {
            vertex(x1, y1, argb);
            vertex(x2, y2, argb);
            vertex(x3, y3, argb);
            vertex(x1, y1, argb);
            vertex(x3, y3, argb);
            vertex(x2, y2, argb);
            return;
        }
        beginBatch();
        vertex(x1, y1, argb);
        vertex(x2, y2, argb);
        vertex(x3, y3, argb);
        vertex(x1, y1, argb);
        vertex(x3, y3, argb);
        vertex(x2, y2, argb);
        endBatch();
    }

    public static void ring(final float x, final float y, final float w, final float h, final float t, final int color) {
        final boolean own = !batching;
        if (own) beginBatch();
        rect(x - t, y - t, w + 2 * t, t, color);
        rect(x - t, y + h, w + 2 * t, t, color);
        rect(x - t, y, t, h, color);
        rect(x + w, y, t, h, color);
        if (own) endBatch();
    }

    public static void dashed(final float x, final float y, final float w, final float h, final int color) {
        dashed(x, y, w, h, color, 2, 2);
    }

    public static void dashed(
            final float x, final float y, final float w, final float h, final int color, final int on, final int off) {
        final boolean own = !batching;
        if (own) beginBatch();
        for (float d = 0; d < w; d += on + off) {
            rect(x + d, y, Math.min(on, w - d), 1, color);
            rect(x + d, y + h - 1, Math.min(on, w - d), 1, color);
        }
        for (float d = 0; d < h; d += on + off) {
            rect(x, y + d, 1, Math.min(on, h - d), color);
            rect(x + w - 1, y + d, 1, Math.min(on, h - d), color);
        }
        if (own) endBatch();
    }

    public static void slot(final float x, final float y, final boolean fluid) {
        if (fluid) well(x, y, 18, 18, SLOT_FLUID, SLOT_FLUID_TL, SLOT_FLUID_BR);
        else well(x, y, 18, 18, SLOT_ITEM, SLOT_ITEM_TL, SLOT_ITEM_BR);
    }

    public static void icon(
            @Nullable final ItemStack item,
            @Nullable final FluidStack fluid,
            final float x,
            final float y,
            final float size,
            final float z) {
        if (fluid != null && !fluid.isEmpty()) {
            final float inset = size / 12f, side = size - 2 * inset;
            iconShadow(null, fluid, x + inset, y + inset, side);
            fluid(fluid, x + inset, y + inset, side, z);
        } else if (item != null && !item.isEmpty()) {
            iconShadow(item, null, x, y, size);
            item(item, x, y, size, z);
        }
    }

    public static void iconShadow(
            @Nullable final ItemStack item,
            @Nullable final FluidStack fluid,
            final float x,
            final float y,
            final float size) {
        if (fadeOut >= FADE_ITEMS && !keepItems) return;
        final float dy = size / 8f;
        final float[] grow = { 2, 1, 0 };
        final int[] shade = { 0x15000000, 0x25000000, 0x3E000000 };
        for (int i = 0; i < 3; i++) {
            final float g = grow[i] * size / 24f;
            rect(x - g, y + dy - g, size + 2 * g, size + 2 * g, shade[i]);
        }
    }

    public static void item(@Nullable final ItemStack stack, final float x, final float y, final float size, final float z) {
        if (stack != null && !stack.isEmpty() && (fadeOut < FADE_ITEMS || keepItems)) {
            GuiDraw.drawItem(stack, Math.round(x), Math.round(y), size, size);
        }
    }

    public static void fluid(@Nullable final FluidStack stack, final float x, final float y, final float size, final float z) {
        if (stack != null && !stack.isEmpty() && (fadeOut < FADE_ITEMS || keepItems)) {
            GuiDraw.drawFluidTexture(stack, x, y, size, size);
        }
    }

    private static final float FADE_ITEMS = 0.35f;
    public static boolean keepItems;

    public static void text(final String s, final float x, final float y, final int color) {
        text(s, x, y, 1f, color, true);
    }

    public static void text(final String s, final float x, final float y, final float scale, final int color) {
        text(s, x, y, scale, color, true);
    }

    public static void text(
            final String s, final float x, final float y, final float scale, final int color, final boolean shadow) {
        final int c = faded(color);
        if (fadeOut > 0 && (c >>> 24) < 8) return;
        GuiDraw.drawText(s, x, y, scale, c, shadow);
    }

    public static void textRight(final String s, final float right, final float y, final int color) {
        text(s, right - width(s), y, 1f, color, true);
    }

    public static void textCentered(final String s, final float cx, final float y, final int color) {
        text(s, cx - width(s) / 2f, y, 1f, color, true);
    }

    public static String fit(final String s, final int maxWidth) {
        if (width(s) <= maxWidth) return s;
        final String dots = "...";
        final int room = maxWidth - width(dots);
        if (room <= 0) return "";
        return font().plainSubstrByWidth(s, room) + dots;
    }
}
