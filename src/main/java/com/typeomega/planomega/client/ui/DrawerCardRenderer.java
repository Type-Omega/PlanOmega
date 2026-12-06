/*
 * Portions of this file are ported/adapted from GTNH Planner (MIT License).
 * Copyright (c) 2026 Sbancuz — https://github.com/jackwrichards/gtnh-planner-mod
 */
package com.typeomega.planomega.client.ui;

import com.typeomega.planomega.client.ui.CanvasRenderer.RenderContext;
import com.typeomega.planomega.client.ui.RateFormatter.RateUnit;
import com.typeomega.planomega.model.ProcessNode;
import com.typeomega.planomega.model.ProcessNode.NodeRole;
import com.typeomega.planomega.model.ResourceKind;
import com.typeomega.planomega.model.ResourcePort;
import com.typeomega.planomega.solver.SolveResult.NodeSolveStats;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.Nullable;

/**
 * Renders compact GTNH-Planner-style Sink / Source resource drawer cards (~204x84 px):
 * header with item name, collapse (−) and swap (⇄) buttons; body with 32px icon,
 * signed net rate (+50 L/s), rate mode dropdown (~ ▾), and Set rate field.
 *
 * // EN: Compact Sink/Source card renderer with collapse, swap, rate mode, and Set rate controls.
 * // PT: Renderizador compacto de nós Sink/Source com recolher, trocar, modo de taxa e campo Set rate.
 * // ZH: 紧凑型输入源/输出汇节点渲染器，支持折叠、切换、速率模式和设定速率输入框。
 */
public final class DrawerCardRenderer {

    public enum RateMode {
        ANY("~"),
        EXACT("="),
        AT_LEAST("≥"),
        AT_MOST("≤");

        public final String symbol;

        RateMode(String symbol) {
            this.symbol = symbol;
        }

        public RateMode next() {
            RateMode[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    private DrawerCardRenderer() {
    }

    public static void draw(
            GuiGraphics gfx,
            Font font,
            ProcessNode node,
            RenderContext ctx,
            boolean collapsed,
            RateMode rateMode
    ) {
        int x = (int) Math.round(node.x());
        int y = (int) Math.round(node.y());
        int w = CardLayout.DRAWER_W;
        int h = collapsed ? CardLayout.DRAWER_COLLAPSED_H : CardLayout.DRAWER_H;

        boolean isSource = node.role() == NodeRole.SOURCE;
        int tint = isSource ? Theme.SOURCE_INK : Theme.OK_INK;
        int edge = Theme.mix(tint, Theme.CARD_EDGE, 0.55f);
        int barBg = Theme.mix(tint, Theme.CARD_SURFACE, 0.22f);
        int bodyBg = Theme.mix(tint, Theme.CARD_SURFACE, 0.08f);
        int stripe = Theme.mix(tint, Theme.CARD_SURFACE, 0.14f);

        boolean selected = ctx.selectedNodeIds().contains(node.id());
        boolean hovered = node.id().equals(ctx.hoveredNodeId());

        // Drop shadow
        gfx.fill(x + 4, y + 5, x + w + 4, y + h + 5, 0x24000000);
        gfx.fill(x + 2, y + 3, x + w + 2, y + h + 3, 0x38000000);

        // Outer border & background
        gfx.fill(x, y, x + w, y + h, selected ? Theme.SELECTION : (hovered ? tint : edge));
        gfx.fill(x + 1, y + 1, x + w - 1, y + CardLayout.DRAWER_HEAD_H, barBg);
        gfx.fill(x + 1, y + CardLayout.DRAWER_HEAD_H, x + w - 1, y + CardLayout.DRAWER_HEAD_H + 1, edge);

        if (!collapsed) {
            gfx.fill(x + 1, y + CardLayout.DRAWER_HEAD_H + 1, x + w - 1, y + h - 1, bodyBg);
            CardPaint.drawDiagonalStripes(gfx, x + 2, y + CardLayout.DRAWER_HEAD_H + 2, w - 4, h - CardLayout.DRAWER_HEAD_H - 3, stripe, 8, 3);
        }

        if (selected) {
            CardPaint.drawOutline(gfx, x - 1, y - 1, w + 2, h + 2, Theme.withAlpha(Theme.SELECTION, 0x88));
        }

        ResourcePort mainPort = resolvePrimaryPort(node);
        String itemName = mainPort != null ? mainPort.resource().shortName() : node.title();
        boolean isFluid = mainPort != null && mainPort.resource().kind() == ResourceKind.FLUID;

        // Header: title on left, collapse (−/+) and swap (⇄) on right
        int titleMaxW = w - 46;
        String shownTitle = font.plainSubstrByWidth(itemName, titleMaxW);
        gfx.drawString(font, shownTitle, x + 6, y + 5, Theme.TEXT_PRIMARY, false);

        CardLayout.Rect colBtn = CardLayout.drawerCollapseBtn();
        CardPaint.drawBevelKey(gfx, x + colBtn.x(), y + colBtn.y(), colBtn.w(), colBtn.h(), false, false);
        String colSym = collapsed ? "+" : "−";
        gfx.drawString(font, colSym, x + colBtn.x() + (colBtn.w() - font.width(colSym)) / 2, y + colBtn.y() + 3, Theme.TEXT_PRIMARY, false);

        CardLayout.Rect swapBtn = CardLayout.drawerSwapBtn();
        CardPaint.drawBevelKey(gfx, x + swapBtn.x(), y + swapBtn.y(), swapBtn.w(), swapBtn.h(), false, false);
        String swapSym = "⇄";
        gfx.drawString(font, swapSym, x + swapBtn.x() + (swapBtn.w() - font.width(swapSym)) / 2, y + swapBtn.y() + 3, tint, false);

        if (collapsed || ctx.viewport().zoom() < 0.42) {
            return;
        }

        // Body: 32px icon on left
        int iconX = x + 8;
        int iconY = y + CardLayout.DRAWER_HEAD_H + 12;
        if (mainPort != null) {
            ItemFluidIconRenderer.render(gfx, mainPort.resource(), iconX, iconY, 32);
        }

        // Net rate
        NodeSolveStats stats = (ctx.solveResult() != null && ctx.solveResult().isSolved())
                ? ctx.solveResult().nodeStats().get(node.id())
                : null;
        double perSec = 0.0;
        if (stats != null && mainPort != null) {
            perSec = stats.craftsPerSecond() * mainPort.amount();
        } else if (node.targetRate() != null) {
            perSec = node.targetRate();
        }

        RateUnit unit = ctx.rateUnit();
        String rateNum = RateFormatter.compact(perSec * unit.multiplier);
        String sign = perSec > 1e-6 ? (isSource ? "-" : "+") : "";
        String suffix = RateFormatter.unitSuffix(isFluid, unit);
        int rateColor = perSec > 1e-6 ? (isSource ? Theme.SOURCE_INK : Theme.OK_INK) : Theme.TEXT_MUTED;

        int textX = x + 46;
        int rateY = y + CardLayout.DRAWER_HEAD_H + 10;
        String fullNum = sign + rateNum;
        CardPaint.drawScaledText(gfx, font, fullNum, textX, rateY, 1.35f, rateColor, false);
        float numW = font.width(fullNum) * 1.35f;
        gfx.drawString(font, suffix, Math.round(textX + numW + 2), rateY + 3, Theme.TEXT_SECONDARY, false);

        // Rate mode dropdown (~ ▾) and Set rate field
        CardLayout.Rect modeBtn = CardLayout.drawerModeBtn();
        CardPaint.drawBevelKey(gfx, x + modeBtn.x(), y + modeBtn.y(), modeBtn.w(), modeBtn.h(), false, false);
        String modeText = rateMode.symbol + "▾";
        int modeColor = rateMode == RateMode.ANY ? Theme.TEXT_SECONDARY : Theme.GOLD;
        gfx.drawString(font, modeText, x + modeBtn.x() + 4, y + modeBtn.y() + 4, modeColor, false);

        CardLayout.Rect rateBox = CardLayout.drawerRateBox();
        int rx = x + rateBox.x();
        int ry = y + rateBox.y();
        int rw = rateBox.w();
        int rh = rateBox.h();
        boolean hasTarget = node.targetRate() != null && node.targetRate() > 0;
        gfx.fill(rx, ry, rx + rw, ry + rh, hasTarget ? Theme.GOLD : 0xFF5A5E68);
        gfx.fill(rx + 1, ry + 1, rx + rw - 1, ry + rh - 1, 0xFF0F1114);
        String boxText = hasTarget
                ? (RateFormatter.compact(node.targetRate() * unit.multiplier) + suffix)
                : "Set rate";
        int boxColor = hasTarget ? Theme.GOLD : Theme.TEXT_MUTED;
        String trimmedBox = font.plainSubstrByWidth(boxText, rw - 6);
        gfx.drawString(font, trimmedBox, rx + (rw - font.width(trimmedBox)) / 2, ry + 4, boxColor, false);
    }

    public static @Nullable ResourcePort resolvePrimaryPort(ProcessNode node) {
        if (node.role() == NodeRole.SOURCE && !node.outputs().isEmpty()) {
            return node.outputs().get(0);
        }
        if (node.role() == NodeRole.SINK && !node.inputs().isEmpty()) {
            return node.inputs().get(0);
        }
        if (!node.outputs().isEmpty()) {
            return node.outputs().get(0);
        }
        return node.inputs().isEmpty() ? null : node.inputs().get(0);
    }
}
