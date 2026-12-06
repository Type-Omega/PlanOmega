/*
 * Portions of this file are ported/adapted from GTNH Planner (MIT License).
 * Copyright (c) 2026 Sbancuz — https://github.com/jackwrichards/gtnh-planner-mod
 */
package com.typeomega.planomega.client.ui;

import com.typeomega.planomega.audit.FrictionFlag;
import com.typeomega.planomega.client.ui.CanvasRenderer.RenderContext;
import com.typeomega.planomega.client.ui.RateFormatter.RateUnit;
import com.typeomega.planomega.model.PlanEdge;
import com.typeomega.planomega.model.PortDirection;
import com.typeomega.planomega.model.ProcessNode;
import com.typeomega.planomega.model.ProcessNode.CoilTier;
import com.typeomega.planomega.model.RecipeNode;
import com.typeomega.planomega.model.ResourceKind;
import com.typeomega.planomega.model.ResourcePort;
import com.typeomega.planomega.model.VoltageTier;
import com.typeomega.planomega.recipe.MachineCatalog;
import com.typeomega.planomega.solver.OverclockCalculator;
import com.typeomega.planomega.solver.OverclockCalculator.OverclockSpec;
import com.typeomega.planomega.solver.SolveResult.NodeSolveStats;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Renders GTNH-Planner-style 3-column machine cards:
 * - Header: [☰] [📍] [⚙] [Machine Name ▾] [1A] [HV]
 * - Left rail: input port tiles (32px icon, big rate + unit, name) + Power row
 * - Center well: 3D isometric machine model, programmed circuit chip, machine count (×N)
 * - Right rail: mirrored output port tiles
 * - Bottom strip: Coil & Parallel chips when configured
 *
 * // EN: GTNH-Planner 3-column machine card renderer using CardLayout & CardPaint.
 * // PT: Renderizador de cartões de máquina em 3 colunas estilo GTNH Planner.
 * // ZH: 采用 CardLayout 和 CardPaint 的 GTNH Planner 三栏式机器卡片渲染器。
 */
public final class CardRenderer {

    private CardRenderer() {
    }

    public static void drawProcessNode(
            GuiGraphics gfx,
            Font font,
            ProcessNode node,
            RenderContext ctx,
            CanvasGeometry.FlowHighlight flowHighlight
    ) {
        if (node.isExternalIo()) {
            boolean collapsed = ctx.collapsedDrawerIds().contains(node.id());
            DrawerCardRenderer.RateMode mode = ctx.drawerRateModes().getOrDefault(node.id(), DrawerCardRenderer.RateMode.EXACT);
            DrawerCardRenderer.draw(gfx, font, node, ctx, collapsed, mode);
            return;
        }

        CardLayout layout = CardLayout.compute(node);
        int x = (int) Math.round(node.x());
        int y = (int) Math.round(node.y());
        int w = CardLayout.W;
        int h = layout.height;

        boolean selected = ctx.selectedNodeIds().contains(node.id());
        boolean hovered = node.id().equals(ctx.hoveredNodeId());
        boolean inFlow = flowHighlight.isActive() && flowHighlight.nodeIds().contains(node.id());
        boolean activeSearch = node.id().equals(ctx.activeSearchNodeId());
        boolean searchMatch = ctx.searchMatchedNodeIds().contains(node.id());

        int edge = selected ? Theme.SELECTION
                : (activeSearch ? Theme.GOLD
                : (inFlow ? 0xFF93C5FD
                : (node.isVirtual() ? Theme.NODE_VIRTUAL_BORDER
                : (hovered ? 0xFF5A5C65 : Theme.CARD_EDGE))));

        CardPaint.drawSurface(gfx, x, y, w, h, edge);
        if (selected) {
            CardPaint.drawOutline(gfx, x - 1, y - 1, w + 2, h + 2, Theme.withAlpha(Theme.SELECTION, 0x88));
        } else if (searchMatch && !activeSearch) {
            CardPaint.drawOutline(gfx, x - 1, y - 1, w + 2, h + 2, 0x88F59E0B);
        }

        // Header hairline
        gfx.fill(x + 1, y + CardLayout.HEADER, x + w - 1, y + CardLayout.HEADER + 1, Theme.CARD_HAIR);

        OverclockSpec oc = OverclockCalculator.compute(node);
        NodeSolveStats stats = (ctx.solveResult() != null && ctx.solveResult().isSolved())
                ? ctx.solveResult().nodeStats().get(node.id())
                : null;

        boolean drawText = ctx.viewport().zoom() >= 0.42;
        if (drawText) {
            drawHeader(gfx, font, node, oc, stats, x, y, ctx);
        }

        // Center sunken well
        CardLayout.Rect well = layout.wellRect();
        CardPaint.drawWell(gfx, x + well.x(), y + well.y(), well.w(), well.h());

        // 3D Isometric machine model in center well
        CardLayout.Rect pic = layout.pictureRect();
        ItemFluidIconRenderer.renderIsometricMachine(gfx, node.machineId(), oc.machineTier(),
                x + pic.x(), y + pic.y(), pic.w());

        // Programmed circuit chip in top-left of well
        if (node.circuit() != null && drawText) {
            CardLayout.Rect circ = layout.circuitRect();
            CardPaint.drawCircuitChip(gfx, font, x + circ.x(), y + circ.y(), circ.w(), node.circuit());
        }

        // Machine count below model
        if (drawText) {
            drawMachineCount(gfx, font, node, stats, x, y, layout);
        }

        // Input & output port rails
        double craftsPerSec = stats != null ? stats.craftsPerSecond() : 0.0;
        for (int i = 0; i < node.inputs().size(); i++) {
            drawPortRow(gfx, font, node, node.inputs().get(i), i, false, oc.ocSteps(), craftsPerSec, x, y, drawText, ctx);
        }
        for (int i = 0; i < node.outputs().size(); i++) {
            drawPortRow(gfx, font, node, node.outputs().get(i), i, true, oc.ocSteps(), craftsPerSec, x, y, drawText, ctx);
        }

        // Power row (with lightning icon)
        if (layout.powerRowY >= 0) {
            drawPowerRow(gfx, font, oc, stats, x, y + layout.powerRowY, layout.powerOnRight, drawText, ctx.showEut());
        }

        // Optional settings strip (Coil / Parallel)
        if (layout.hasStrip && drawText) {
            drawSettingsStrip(gfx, font, (RecipeNode) node, x, y + layout.stripY);
        }

        // Audit flag badge on top-left corner
        if (ctx.auditReport() != null && drawText) {
            List<FrictionFlag> flags = ctx.auditReport().forNode(node.id());
            if (!flags.isEmpty()) {
                int flagColor = flags.stream().map(f -> f.severity().color()).findFirst().orElse(Theme.GOLD);
                String tag = "!" + flags.size();
                int tw = font.width(tag) + 14;
                int fx = x;
                int fy = y - 11;
                gfx.fill(fx, fy, fx + tw, fy + 10, 0xEE14161A);
                CardPaint.drawOutline(gfx, fx, fy, tw, 10, flagColor);
                gfx.blit(Theme.ICON_WARNING, fx + 2, fy + 1, 0, 0, 8, 8, 8, 8);
                gfx.drawString(font, tag, fx + 12, fy + 1, flagColor, false);
            }
        }
    }

    private static void drawHeader(
            GuiGraphics gfx,
            Font font,
            ProcessNode node,
            OverclockSpec oc,
            @Nullable NodeSolveStats stats,
            int x,
            int y,
            RenderContext ctx
    ) {
        // 3 square icon buttons on left: [☰] [📍] [⚙]
        CardLayout.Rect menuBtn = CardLayout.menuButton();
        CardPaint.drawBevelKey(gfx, x + menuBtn.x(), y + menuBtn.y(), menuBtn.w(), menuBtn.h(), false, false);
        for (int row = 0; row < 3; row++) {
            gfx.fill(x + menuBtn.x() + 5, y + menuBtn.y() + 6 + row * 3,
                    x + menuBtn.x() + 15, y + menuBtn.y() + 8 + row * 3, Theme.TEXT_PRIMARY);
        }

        boolean isPinned = (node instanceof RecipeNode r && r.lockedRate() != null)
                || ctx.hologramPinnedNodeIds().contains(node.id());
        CardLayout.Rect pinBtn = CardLayout.pinButton();
        CardPaint.drawBevelKey(gfx, x + pinBtn.x(), y + pinBtn.y(), pinBtn.w(), pinBtn.h(), false, isPinned);
        // Pin glyph
        int pinCol = isPinned ? Theme.GOLD : Theme.TEXT_SECONDARY;
        gfx.fill(x + pinBtn.x() + 7, y + pinBtn.y() + 4, x + pinBtn.x() + 13, y + pinBtn.y() + 9, pinCol);
        gfx.fill(x + pinBtn.x() + 9, y + pinBtn.y() + 9, x + pinBtn.x() + 11, y + pinBtn.y() + 15, pinCol);

        CardLayout.Rect gearBtn = CardLayout.gearButton();
        CardPaint.drawBevelKey(gfx, x + gearBtn.x(), y + gearBtn.y(), gearBtn.w(), gearBtn.h(), false, false);
        gfx.drawString(font, "⚙", x + gearBtn.x() + 6, y + gearBtn.y() + 6, Theme.TEXT_SECONDARY, false);

        // Right badges: [1A] [HV]
        int tierIdx = oc.machineTier();
        CardLayout.Rect tierR = CardLayout.tierBadge();
        CardPaint.drawTierChip(gfx, font, x + tierR.x(), y + tierR.y(), tierR.w(), tierR.h(),
                VoltageTier.byIndex(tierIdx).shortName(), tierIdx, true);

        double amps = stats != null && stats.amps() > 1e-4
                ? stats.amps()
                : (oc.effectiveEut() > 0 ? NodeSolveStats.computeAmps(oc.effectiveEut(), tierIdx) : 0.0);
        boolean hasAmps = amps > 0.01;
        if (hasAmps) {
            CardLayout.Rect ampsR = CardLayout.ampsBadge();
            String ampLabel = RateFormatter.compact(Math.max(1.0, Math.ceil(amps - 1e-6))) + "A";
            CardPaint.drawTierChip(gfx, font, x + ampsR.x(), y + ampsR.y(), ampsR.w(), ampsR.h(),
                    ampLabel, tierIdx, false);
        }

        // Machine name dropdown bar: [Machine Name ▾]
        CardLayout.Rect nameR = CardLayout.machineDropdown(hasAmps);
        int nx = x + nameR.x();
        int ny = y + nameR.y();
        int nw = nameR.w();
        int nh = nameR.h();
        gfx.fill(nx, ny, nx + nw, ny + nh, Theme.KEY_EDGE);
        gfx.fill(nx + 1, ny + 1, nx + nw - 1, ny + nh - 1, Theme.NAMEBAR_BG);
        gfx.fill(nx + 1, ny + 1, nx + nw - 1, ny + 2, Theme.KEY_HI);
        gfx.fill(nx + 1, ny + nh - 2, nx + nw - 1, ny + nh - 1, Theme.KEY_LO);

        String machineName = resolveMachineName(node);
        int nameColor = node.isVirtual() ? Theme.GOLD : Theme.TEXT_PRIMARY;
        String shown = font.plainSubstrByWidth(machineName, nw - 16);
        gfx.drawString(font, shown, nx + 5, ny + 6, nameColor, false);
        gfx.drawString(font, "▾", nx + nw - 10, ny + 6, Theme.TEXT_SECONDARY, false);
    }

    private static void drawMachineCount(
            GuiGraphics gfx,
            Font font,
            ProcessNode node,
            @Nullable NodeSolveStats stats,
            int x,
            int y,
            CardLayout layout
    ) {
        CardLayout.Rect cr = layout.countRect();
        double count = stats != null ? stats.machinesExact() : 0.0;
        boolean pinned = node instanceof RecipeNode r && r.lockedRate() != null;
        String countText = RateFormatter.formatCount(count);
        int countColor = count > 1e-6 ? (pinned ? Theme.GOLD : Theme.TEXT_PRIMARY) : Theme.TEXT_MUTED;

        float scale = 1.5f;
        float tw = font.width(countText) * scale;
        float cx = x + cr.x() + (cr.w() - tw) / 2f;
        CardPaint.drawScaledText(gfx, font, countText, cx, y + cr.y(), scale, countColor, false);

        if (pinned) {
            String pinLabel = "(pinned)";
            int pw = font.width(pinLabel);
            gfx.drawString(font, pinLabel, x + cr.x() + (cr.w() - pw) / 2, y + cr.y() + 14, Theme.GOLD, false);
        } else if (count <= 1e-6) {
            String hint = "(set count)";
            int hw = font.width(hint);
            gfx.drawString(font, hint, x + cr.x() + (cr.w() - hw) / 2, y + cr.y() + 14, Theme.TEXT_MUTED, false);
        }
    }

    private static void drawPortRow(
            GuiGraphics gfx,
            Font font,
            ProcessNode node,
            ResourcePort port,
            int index,
            boolean output,
            int ocSteps,
            double craftsPerSec,
            int cardX,
            int cardY,
            boolean drawText,
            RenderContext ctx
    ) {
        int ry = cardY + CardLayout.portRowY(index);
        int railX = cardX + CardLayout.railX(output);
        boolean isHoveredPort = ctx.hoveredPort() != null
                && ctx.hoveredPort().nodeId().equals(node.id())
                && ctx.hoveredPort().port().id().equals(port.id());
        boolean unwired = !isPortConnected(ctx, node.id(), port.id());

        CardPaint.drawPortTile(gfx, railX, ry + CardLayout.BOX_Y, CardLayout.RAIL_W, CardLayout.BOX_H,
                isHoveredPort, unwired, output);

        int iconX = cardX + CardLayout.iconX(output);
        int iconY = ry + CardLayout.ICON_Y;
        ItemFluidIconRenderer.render(gfx, port.resource(), iconX, iconY, CardLayout.ICON);

        if (!drawText) {
            return;
        }

        boolean isFluid = port.resource().kind() == ResourceKind.FLUID;
        double perCraft = OverclockCalculator.expectedAmountPerCraft(port, ocSteps);
        double perSec = craftsPerSec > 0 ? craftsPerSec * perCraft : perCraft;
        RateUnit unit = ctx.rateUnit();

        String num = port.catalyst() ? "Cat" : RateFormatter.compact(perSec * unit.multiplier);
        String suffix = port.catalyst() ? "" : RateFormatter.unitSuffix(isFluid, unit);
        String name = port.resource().shortName();

        drawPortWords(gfx, font, num, suffix, name,
                craftsPerSec > 0 ? Theme.TEXT_PRIMARY : 0xFFA8AFBB, output, cardX, ry);
    }

    private static void drawPowerRow(
            GuiGraphics gfx,
            Font font,
            OverclockSpec oc,
            @Nullable NodeSolveStats stats,
            int cardX,
            int rowY,
            boolean output,
            boolean drawText,
            boolean showEut
    ) {
        int railX = cardX + CardLayout.railX(output);
        CardPaint.drawPortTile(gfx, railX, rowY + CardLayout.BOX_Y, CardLayout.RAIL_W, CardLayout.BOX_H,
                false, false, output);

        int iconX = cardX + CardLayout.iconX(output);
        int iconY = rowY + CardLayout.ICON_Y;
        CardPaint.drawLightningIcon(gfx, iconX, iconY, CardLayout.ICON);

        if (!drawText) {
            return;
        }

        double eut = stats != null && stats.totalEut() > 0 ? stats.totalEut() : Math.abs(oc.effectiveEut());
        String num;
        String suffix;
        if (showEut) {
            num = RateFormatter.formatPower(eut);
            suffix = " EU/t";
        } else {
            double amps = stats != null && stats.amps() > 0 ? stats.amps()
                    : NodeSolveStats.computeAmps(Math.abs(oc.effectiveEut()), oc.machineTier());
            num = RateFormatter.compact(amps);
            suffix = "A " + VoltageTier.byIndex(oc.machineTier()).shortName();
        }
        drawPortWords(gfx, font, num, suffix, "Power", Theme.ACCENT_AMBER, output, cardX, rowY);
    }

    private static void drawPortWords(
            GuiGraphics gfx,
            Font font,
            String num,
            String suffix,
            String name,
            int numColor,
            boolean output,
            int cardX,
            int ry
    ) {
        int edge = cardX + CardLayout.textEdge(output);
        int room = CardLayout.TEXT_W;
        float numScale = 1.25f;
        float rateW = font.width(num) * numScale + 2 + font.width(suffix);
        boolean big = rateW <= room;
        int top = ry + 7;

        if (big) {
            float rx = output ? edge - rateW : edge;
            CardPaint.drawScaledText(gfx, font, num, rx, top, numScale, numColor, false);
            gfx.drawString(font, suffix, Math.round(rx + font.width(num) * numScale + 2), top + 2, Theme.TEXT_SECONDARY, false);
        } else {
            String both = font.plainSubstrByWidth(num + suffix, room);
            int bx = output ? edge - font.width(both) : edge;
            gfx.drawString(font, both, bx, top + 1, numColor, false);
        }

        String shownName = font.plainSubstrByWidth(name, room);
        int nx = output ? edge - font.width(shownName) : edge;
        gfx.drawString(font, shownName, nx, ry + 24, Theme.TEXT_SECONDARY, false);
    }

    private static void drawSettingsStrip(GuiGraphics gfx, Font font, RecipeNode node, int x, int y) {
        gfx.fill(x + 1, y - 3, x + CardLayout.W - 1, y - 2, Theme.CARD_HAIR);
        int cx = x + CardLayout.PAD;
        if (node.coilTier() != null) {
            CoilTier coil = CoilTier.fromId(node.coilTier());
            String label = "Coil: " + (coil != null ? coil.displayName() : node.coilTier());
            int cw = font.width(label) + 10;
            CardPaint.drawTile(gfx, cx, y, cw, CardLayout.CHIP_H, Theme.KEY_BG, Theme.KEY_EDGE, Theme.KEY_HI, Theme.KEY_LO);
            boolean cold = coil != null && coil.temperatureK() < node.coilTemp();
            gfx.drawString(font, label, cx + 5, y + 5, cold ? Theme.RED_INK : Theme.TEXT_PRIMARY, false);
            cx += cw + 4;
        }
        if (node.parallelCount() > 1) {
            String label = "Parallel: ×" + node.parallelCount();
            int cw = font.width(label) + 10;
            CardPaint.drawTile(gfx, cx, y, cw, CardLayout.CHIP_H, Theme.KEY_BG, Theme.KEY_EDGE, Theme.KEY_HI, Theme.KEY_LO);
            gfx.drawString(font, label, cx + 5, y + 5, Theme.GOLD, false);
        }
    }

    private static boolean isPortConnected(RenderContext ctx, String nodeId, String portId) {
        for (PlanEdge e : ctx.graph().edges().values()) {
            if ((e.fromNodeId().equals(nodeId) && e.fromPortId().equals(portId))
                    || (e.toNodeId().equals(nodeId) && e.toPortId().equals(portId))) {
                return true;
            }
        }
        return false;
    }

    public static String resolveMachineName(ProcessNode node) {
        if (node.machineId() != null && !node.machineId().isBlank()) {
            var opt = MachineCatalog.findById(node.machineId());
            if (opt.isPresent() && !opt.get().displayName().isBlank()) {
                return opt.get().displayName();
            }
        }
        return node.title();
    }

    public static String formatCompactEut(double eut) {
        return RateFormatter.formatPower(eut) + " EU/t";
    }

    public static int headerColorFor(ProcessNode node) {
        String key = node.recipeTypeId();
        double raw = (key.hashCode() * 0.618033988749895) % 1.0;
        float hue = (float) (raw < 0.0 ? raw + 1.0 : raw);
        int rgb = java.awt.Color.HSBtoRGB(hue, 0.45f, 0.34f);
        return 0xFF000000 | (rgb & 0x00FFFFFF);
    }
}
