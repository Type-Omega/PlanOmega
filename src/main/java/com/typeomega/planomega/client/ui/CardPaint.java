/*
 * Portions of this file are ported/adapted from GTNH Planner (MIT License).
 * Copyright (c) 2026 Sbancuz — https://github.com/jackwrichards/gtnh-planner-mod
 */
package com.typeomega.planomega.client.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Low-level pixel-crisp drawing primitives for GTNH-Planner-style cards:
 * beveled tiles, sunken wells, striped free-end tiles, GT tier chips, and scaled pixel text.
 *
 * // EN: Pixel-crisp bevels, sunken wells, striped tiles, tier badges, and 1.5x/0.75x text helpers.
 * // PT: Primitivas nítidas de relevo, poço afundado, faixas diagonais, selos de tensão e texto escalado.
 * // ZH: 像素级清晰的倒角、凹槽、斜纹端口块、电压徽章及缩放字体绘制工具。
 */
public final class CardPaint {

    private CardPaint() {
    }

    public static void drawSurface(GuiGraphics gfx, int x, int y, int w, int h, int edgeColor) {
        // Multi-layer soft drop shadow
        gfx.fill(x + 4, y + 5, x + w + 4, y + h + 5, 0x24000000);
        gfx.fill(x + 2, y + 3, x + w + 2, y + h + 3, 0x38000000);
        gfx.fill(x, y, x + w, y + h, edgeColor != 0 ? edgeColor : Theme.CARD_EDGE);
        gfx.fill(x + 1, y + 1, x + w - 1, y + h - 1, Theme.CARD_SURFACE);
    }

    public static void drawBevelKey(GuiGraphics gfx, int x, int y, int w, int h, boolean hovered, boolean active) {
        int bg = active ? Theme.BTN_ACTIVE : (hovered ? Theme.KEY_HOVER : Theme.KEY_BG);
        gfx.fill(x, y, x + w, y + h, Theme.KEY_EDGE);
        gfx.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);
        gfx.fill(x + 1, y + 1, x + w - 1, y + 2, Theme.KEY_HI);
        gfx.fill(x + 1, y + 2, x + 2, y + h - 1, Theme.KEY_HI);
        gfx.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, Theme.KEY_LO);
        gfx.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, Theme.KEY_LO);
    }

    public static void drawTile(GuiGraphics gfx, int x, int y, int w, int h, int face, int edge, int hi, int lo) {
        gfx.fill(x + 1, y, x + w - 1, y + 1, edge);
        gfx.fill(x + 1, y + h - 1, x + w - 1, y + h, edge);
        gfx.fill(x, y + 1, x + 1, y + h - 1, edge);
        gfx.fill(x + w - 1, y + 1, x + w, y + h - 1, edge);
        gfx.fill(x + 1, y + 1, x + w - 1, y + h - 1, face);
        gfx.fill(x + 1, y + 1, x + w - 1, y + 2, hi);
        gfx.fill(x + 1, y + 2, x + 2, y + h - 1, hi);
        gfx.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, lo);
        gfx.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, lo);
    }

    public static void drawPortTile(GuiGraphics gfx, int x, int y, int w, int h, boolean hovered, boolean unwired, boolean output) {
        if (unwired) {
            int body = output ? Theme.OUT_BODY : Theme.IN_BODY;
            int stripe = output ? Theme.OUT_STRIPE : Theme.IN_STRIPE;
            int edge = output ? Theme.OUT_EDGE : Theme.IN_EDGE;
            int hi = output ? 0xFF4B3F39 : 0xFF3A4757;
            int lo = output ? 0xFF2A2425 : 0xFF22272E;
            drawTile(gfx, x, y, w, h, body, edge, hi, lo);
            drawDiagonalStripes(gfx, x + 2, y + 2, w - 4, h - 4, stripe, 8, 3);
        } else {
            drawTile(gfx, x, y, w, h, hovered ? Theme.TILE_HOVER : Theme.TILE_BG, Theme.TILE_EDGE, Theme.TILE_HI, Theme.TILE_LO);
        }
    }

    public static void drawDiagonalStripes(GuiGraphics gfx, int x, int y, int w, int h, int color, int period, int width) {
        if (w <= 0 || h <= 0) {
            return;
        }
        for (int j = 0; j < h; j++) {
            int offset = Math.floorMod(j + x + y, period);
            for (int sx = x - offset; sx < x + w; sx += period) {
                int a = Math.max(sx, x);
                int b = Math.min(sx + width, x + w);
                if (b > a) {
                    gfx.fill(a, y + j, b, y + j + 1, color);
                }
            }
        }
    }

    public static void drawWell(GuiGraphics gfx, int x, int y, int w, int h) {
        gfx.fill(x + 1, y, x + w - 1, y + 1, Theme.CARD_WELL_EDGE);
        gfx.fill(x + 1, y + h - 1, x + w - 1, y + h, Theme.CARD_WELL_EDGE);
        gfx.fill(x, y + 1, x + 1, y + h - 1, Theme.CARD_WELL_EDGE);
        gfx.fill(x + w - 1, y + 1, x + w, y + h - 1, Theme.CARD_WELL_EDGE);
        gfx.fill(x + 1, y + 1, x + w - 1, y + h - 1, Theme.CARD_WELL_BG);
        gfx.fill(x + 1, y + 1, x + w - 1, y + 2, Theme.CARD_WELL_LO);
        gfx.fill(x + 1, y + 2, x + 2, y + h - 1, Theme.CARD_WELL_LO);
        gfx.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, Theme.CARD_WELL_HI);
        gfx.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, Theme.CARD_WELL_HI);
    }

    public static void drawTierChip(GuiGraphics gfx, Font font, int x, int y, int w, int h, String label, int tierIndex, boolean checkUnderline) {
        int bg = Theme.gtTierBg(tierIndex);
        int border = Theme.gtTierBorder(tierIndex);
        int ink = Theme.gtTierText(tierIndex);
        boolean underline = checkUnderline && Theme.gtTierUnderline(tierIndex);

        gfx.fill(x, y, x + w, y + h, border);
        gfx.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);
        // Subtle bevel inside chip
        gfx.fill(x + 1, y + 1, x + w - 1, y + 2, 0x55FFFFFF);
        gfx.fill(x + 1, y + 2, x + 2, y + h - 1, 0x55FFFFFF);
        gfx.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, 0x44000000);
        gfx.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, 0x44000000);

        int tw = font.width(label);
        int tx = x + (w - tw) / 2;
        int ty = y + (h - 7) / 2;
        gfx.drawString(font, label, tx, ty, ink, false);
        if (underline) {
            gfx.fill(tx, ty + 8, tx + Math.max(1, tw - 1), ty + 9, ink);
        }
    }

    public static void drawScaledText(GuiGraphics gfx, Font font, String text, float x, float y, float scale, int color, boolean shadow) {
        if (Math.abs(scale - 1.0f) < 0.01f) {
            gfx.drawString(font, text, Math.round(x), Math.round(y), color, shadow);
            return;
        }
        PoseStack pose = gfx.pose();
        pose.pushPose();
        pose.translate(x, y, 0f);
        pose.scale(scale, scale, 1f);
        gfx.drawString(font, text, 0, 0, color, shadow);
        pose.popPose();
    }

    public static void drawLightningIcon(GuiGraphics gfx, int x, int y, int size) {
        int pad = Math.max(2, size / 6);
        gfx.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xFF1D1F23);
        drawOutline(gfx, x + 1, y + 1, size - 2, size - 2, 0xFF3B3E45);
        int cx = x + size / 2;
        int top = y + pad + 2;
        int bot = y + size - pad - 2;
        int mid = (top + bot) / 2;
        // Crisp pixel-art lightning bolt
        int bolt = Theme.GOLD;
        int rim = 0xFF8C5E00;
        gfx.fill(cx, top, cx + 4, mid, rim);
        gfx.fill(cx - 4, mid - 1, cx + 1, mid + 2, rim);
        gfx.fill(cx - 2, mid + 1, cx + 2, bot, rim);
        gfx.fill(cx + 1, top + 1, cx + 3, mid, bolt);
        gfx.fill(cx - 3, mid, cx + 2, mid + 1, bolt);
        gfx.fill(cx - 1, mid + 1, cx + 1, bot - 1, bolt);
    }

    public static void drawCircuitChip(GuiGraphics gfx, Font font, int x, int y, int size, int circuit) {
        gfx.fill(x, y, x + size, y + size, 0xFF111317);
        gfx.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xFF28323D);
        // Gold IC pins along top and bottom
        for (int px = x + 3; px < x + size - 3; px += 4) {
            gfx.fill(px, y, px + 2, y + 2, Theme.GOLD);
            gfx.fill(px, y + size - 2, px + 2, y + size, Theme.GOLD);
        }
        String num = String.valueOf(circuit);
        int nw = font.width(num);
        gfx.drawString(font, num, x + (size - nw) / 2, y + (size - 7) / 2, Theme.TEXT_PRIMARY, false);
    }

    public static void drawOutline(GuiGraphics gfx, int x, int y, int w, int h, int color) {
        gfx.fill(x, y, x + w, y + 1, color);
        gfx.fill(x, y + h - 1, x + w, y + h, color);
        gfx.fill(x, y, x + 1, y + h, color);
        gfx.fill(x + w - 1, y, x + w, y + h, color);
    }
}
