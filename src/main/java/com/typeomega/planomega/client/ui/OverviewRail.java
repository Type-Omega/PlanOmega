/*
 * Portions of this file are ported/adapted from GTNH Planner (MIT License).
 * Copyright (c) 2026 Sbancuz — https://github.com/jackwrichards/gtnh-planner-mod
 */
package com.typeomega.planomega.client.ui;

import com.typeomega.planomega.client.ui.RateFormatter.RateUnit;
import com.typeomega.planomega.model.PlanEdge;
import com.typeomega.planomega.model.PlanGraph;
import com.typeomega.planomega.model.PlanNode;
import com.typeomega.planomega.model.ProcessNode;
import com.typeomega.planomega.model.ResourceKey;
import com.typeomega.planomega.model.ResourceKind;
import com.typeomega.planomega.model.VoltageTier;
import com.typeomega.planomega.solver.SolveResult;
import com.typeomega.planomega.solver.SolveResult.MachineBomEntry;
import com.typeomega.planomega.solver.SolveResult.NodeSolveStats;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Left-hand GTNH-Planner-style Overview panel showing INPUTS, OUTPUTS, INTERNAL,
 * and MACHINES with EU/t, item/fluid icons, and clickable machine rows.
 *
 * // EN: Left-hand collapsible Overview panel with Inputs, Outputs, Internal, and Machines sections.
 * // PT: Painel esquerdo recolhível de Visão Geral com seções Entradas, Saídas, Interno e Máquinas.
 * // ZH: 左侧可折叠概览面板，包含输入、输出、内部产物和机器清单。
 */
public final class OverviewRail {

    public static final int WIDTH = 228;
    public static final int COLLAPSED_WIDTH = 18;

    private final List<ClickableRow> clickableNodes = new ArrayList<>();
    private int scrollY = 0;
    private int contentHeight = 0;
    private int lastViewportHeight = 0;
    private boolean collapseBtnHovered = false;

    public void render(
            GuiGraphics gfx,
            Font font,
            PlanGraph graph,
            SolveResult result,
            RateUnit unit,
            boolean open,
            int x,
            int y,
            int height,
            int mouseX,
            int mouseY
    ) {
        clickableNodes.clear();
        lastViewportHeight = height;

        if (!open) {
            gfx.fill(x, y, x + COLLAPSED_WIDTH, y + height, Theme.BAR_BG);
            gfx.fill(x + COLLAPSED_WIDTH - 1, y, x + COLLAPSED_WIDTH, y + height, Theme.BAR_BORDER);
            collapseBtnHovered = mouseX >= x && mouseX < x + COLLAPSED_WIDTH && mouseY >= y && mouseY < y + 24;
            CardPaint.drawBevelKey(gfx, x + 2, y + 4, COLLAPSED_WIDTH - 4, 18, collapseBtnHovered, false);
            gfx.drawString(font, "»", x + 6, y + 9, Theme.TEXT_PRIMARY, false);
            return;
        }

        gfx.fill(x, y, x + WIDTH, y + height, Theme.BAR_BG);
        gfx.fill(x + WIDTH - 1, y, x + WIDTH, y + height, Theme.BAR_BORDER);

        int padX = x + 8;
        int innerW = WIDTH - 16;

        // Header: OVERVIEW + status + collapse button «
        gfx.drawString(font, Component.translatable("planomega.overview.title"), padX, y + 8, Theme.TEXT_PRIMARY, false);
        int colX = x + WIDTH - 22;
        collapseBtnHovered = mouseX >= colX && mouseX < colX + 16 && mouseY >= y + 4 && mouseY < y + 20;
        CardPaint.drawBevelKey(gfx, colX, y + 4, 16, 16, collapseBtnHovered, false);
        gfx.drawString(font, "«", colX + 5, y + 8, Theme.TEXT_SECONDARY, false);

        String statusText = statusLabel(result.status());
        int sw = font.width(statusText);
        gfx.drawString(font, statusText, colX - sw - 6, y + 8, statusColor(result.status()), false);
        gfx.fill(padX, y + 23, x + WIDTH - 8, y + 24, Theme.BAR_BORDER);

        int bodyTop = y + 27;
        int bodyH = Math.max(20, height - 27);
        int maxScroll = Math.max(0, contentHeight - bodyH);
        scrollY = Math.max(0, Math.min(maxScroll, scrollY));

        gfx.enableScissor(x, bodyTop, x + WIDTH - 1, y + height);
        int startY = bodyTop - scrollY;
        int cy = startY;

        if (!result.isSolved()) {
            String msg = result.status() == SolveResult.Status.NO_TARGETS
                    ? Component.translatable("planomega.summary.no_targets").getString()
                    : (result.message() != null ? result.message() : "Infeasible");
            for (var line : font.split(Component.literal(msg), innerW)) {
                gfx.drawString(font, line, padX, cy, Theme.TEXT_MUTED, false);
                cy += 10;
            }
            contentHeight = cy - startY + 8;
            gfx.disableScissor();
            return;
        }

        // 1. INPUTS
        cy = renderResourceSection(gfx, font, Component.translatable("planomega.overview.inputs").getString(),
                result.netImports(), "-", Theme.SOURCE_INK, unit, padX, cy, innerW);
        cy += 6;

        // 2. OUTPUTS (including EU generation if any)
        cy = renderOutputsSection(gfx, font, result, unit, padX, cy, innerW);
        cy += 6;

        // 3. INTERNAL (resources flowing along internal edges)
        Map<ResourceKey, Double> internal = collectInternalFlows(graph, result);
        if (!internal.isEmpty()) {
            cy = renderResourceSection(gfx, font, Component.translatable("planomega.overview.internal").getString(),
                    internal, "", Theme.TEXT_PRIMARY, unit, padX, cy, innerW);
            cy += 6;
        }

        // 4. MACHINES with EU/t
        cy = renderMachinesSection(gfx, font, graph, result, padX, cy, innerW, mouseX, mouseY);

        contentHeight = cy - startY + 12;
        gfx.disableScissor();
    }

    private int renderResourceSection(
            GuiGraphics gfx,
            Font font,
            String title,
            Map<ResourceKey, Double> map,
            String sign,
            int headerColor,
            RateUnit unit,
            int padX,
            int cy,
            int innerW
    ) {
        String hdr = title + " · " + map.size();
        gfx.drawString(font, hdr, padX, cy, headerColor, false);
        cy += 12;
        if (map.isEmpty()) {
            gfx.drawString(font, "—", padX + 4, cy, Theme.TEXT_MUTED, false);
            return cy + 12;
        }
        for (Map.Entry<ResourceKey, Double> e : map.entrySet()) {
            ItemFluidIconRenderer.render(gfx, e.getKey(), padX + 2, cy, 12);
            boolean isFluid = e.getKey().kind() == ResourceKind.FLUID;
            String rate = sign + RateFormatter.compact(e.getValue() * unit.multiplier) + RateFormatter.unitSuffix(isFluid, unit);
            int rw = font.width(rate);
            String name = font.plainSubstrByWidth(e.getKey().shortName(), Math.max(24, innerW - rw - 20));
            gfx.drawString(font, name, padX + 17, cy + 2, Theme.TEXT_PRIMARY, false);
            gfx.drawString(font, rate, padX + innerW - rw, cy + 2, headerColor, false);
            cy += 15;
        }
        return cy;
    }

    private int renderOutputsSection(
            GuiGraphics gfx,
            Font font,
            SolveResult result,
            RateUnit unit,
            int padX,
            int cy,
            int innerW
    ) {
        int count = result.netExports().size() + (result.totalGenerationEut() > 0.01 ? 1 : 0);
        String hdr = Component.translatable("planomega.overview.outputs").getString() + " · " + count;
        gfx.drawString(font, hdr, padX, cy, Theme.PRODUCT_INK, false);
        cy += 12;

        if (result.totalGenerationEut() > 0.01) {
            CardPaint.drawLightningIcon(gfx, padX + 2, cy, 12);
            String euRate = "+" + RateFormatter.formatPower(result.totalGenerationEut()) + " EU/t";
            int rw = font.width(euRate);
            gfx.drawString(font, "EU", padX + 17, cy + 2, Theme.ACCENT_AMBER, false);
            gfx.drawString(font, euRate, padX + innerW - rw, cy + 2, Theme.OK_INK, false);
            cy += 15;
        }

        if (result.netExports().isEmpty() && result.totalGenerationEut() <= 0.01) {
            gfx.drawString(font, "—", padX + 4, cy, Theme.TEXT_MUTED, false);
            return cy + 12;
        }

        for (Map.Entry<ResourceKey, Double> e : result.netExports().entrySet()) {
            ItemFluidIconRenderer.render(gfx, e.getKey(), padX + 2, cy, 12);
            boolean isFluid = e.getKey().kind() == ResourceKind.FLUID;
            String rate = "+" + RateFormatter.compact(e.getValue() * unit.multiplier) + RateFormatter.unitSuffix(isFluid, unit);
            int rw = font.width(rate);
            String name = font.plainSubstrByWidth(e.getKey().shortName(), Math.max(24, innerW - rw - 20));
            gfx.drawString(font, name, padX + 17, cy + 2, Theme.TEXT_PRIMARY, false);
            gfx.drawString(font, rate, padX + innerW - rw, cy + 2, Theme.OK_INK, false);
            cy += 15;
        }
        return cy;
    }

    private int renderMachinesSection(
            GuiGraphics gfx,
            Font font,
            PlanGraph graph,
            SolveResult result,
            int padX,
            int cy,
            int innerW,
            int mouseX,
            int mouseY
    ) {
        String hdr = Component.translatable("planomega.overview.machines").getString()
                + " · " + result.totalMachinesCeil()
                + " · " + RateFormatter.formatPower(result.totalConsumptionEut()) + " EU/t";
        gfx.drawString(font, font.plainSubstrByWidth(hdr, innerW), padX, cy, Theme.TEXT_PRIMARY, false);
        cy += 12;

        if (result.totalGenerationEut() > 0.01) {
            String net = String.format("Net: %s%s EU/t",
                    result.netEut() >= 0 ? "+" : "", RateFormatter.formatPower(result.netEut()));
            gfx.drawString(font, net, padX + 2, cy, result.netEut() >= 0 ? Theme.OK_INK : Theme.ACCENT_AMBER, false);
            cy += 12;
        }

        // BOM summary rows
        for (MachineBomEntry bom : result.machineBom()) {
            ItemFluidIconRenderer.renderMachineIcon(gfx, bom.machineKey(), bom.tier(), padX + 2, cy, 12);
            String tierName = VoltageTier.byIndex(bom.tier()).shortName();
            int tierW = font.width(tierName) + 6;
            String countStr = "×" + bom.machineCount();
            int cw = font.width(countStr);
            CardPaint.drawTierChip(gfx, font, padX + innerW - tierW, cy, tierW, 12, tierName, bom.tier(), true);
            gfx.drawString(font, countStr, padX + innerW - tierW - cw - 4, cy + 2, Theme.TEXT_PRIMARY, false);
            String name = font.plainSubstrByWidth(bom.displayName(), Math.max(24, innerW - tierW - cw - 24));
            gfx.drawString(font, name, padX + 17, cy + 2, Theme.TEXT_SECONDARY, false);
            cy += 15;
        }

        cy += 4;
        // Clickable per-node breakdown with EU/t
        for (Map.Entry<String, NodeSolveStats> entry : result.nodeStats().entrySet()) {
            PlanNode pn = graph.nodes().get(entry.getKey());
            if (!(pn instanceof ProcessNode proc) || proc.isExternalIo()) {
                continue;
            }
            NodeSolveStats s = entry.getValue();
            if (s.machinesExact() <= 1e-6) {
                continue;
            }
            int rowY1 = cy;
            int rowY2 = cy + 14;
            boolean hovered = mouseX >= padX && mouseX <= padX + innerW && mouseY >= rowY1 && mouseY <= rowY2;
            if (hovered) {
                gfx.fill(padX - 2, rowY1, padX + innerW + 2, rowY2, 0x26FFD257);
            }
            String right = RateFormatter.formatCount(s.machinesExact())
                    + (s.totalEut() > 0 ? " · " + RateFormatter.formatPower(s.totalEut()) + " EU/t" : "");
            int rw = font.width(right);
            String title = font.plainSubstrByWidth(CardRenderer.resolveMachineName(proc), Math.max(24, innerW - rw - 8));
            gfx.drawString(font, title, padX + 2, cy + 3, hovered ? Theme.GOLD : Theme.TEXT_SECONDARY, false);
            gfx.drawString(font, right, padX + innerW - rw, cy + 3, Theme.TEXT_MUTED, false);
            clickableNodes.add(new ClickableRow(entry.getKey(), padX - 2, rowY1, padX + innerW + 2, rowY2));
            cy += 15;
        }
        return cy;
    }

    private static Map<ResourceKey, Double> collectInternalFlows(PlanGraph graph, SolveResult result) {
        Map<ResourceKey, Double> internal = new LinkedHashMap<>();
        for (PlanEdge e : graph.edges().values()) {
            Double flow = result.edgeFlows().get(e.id());
            if (flow != null && flow > 1e-6) {
                internal.merge(e.resource(), flow, Double::sum);
            }
        }
        return internal;
    }

    public boolean isCollapseButtonHovered() {
        return collapseBtnHovered;
    }

    public boolean mouseClicked(double mouseX, double mouseY, Consumer<String> onFocusNode) {
        for (ClickableRow row : clickableNodes) {
            if (mouseX >= row.x1() && mouseX <= row.x2() && mouseY >= row.y1() && mouseY <= row.y2()) {
                onFocusNode.accept(row.nodeId());
                return true;
            }
        }
        return false;
    }

    public boolean mouseScrolled(double delta) {
        int maxScroll = Math.max(0, contentHeight - Math.max(20, lastViewportHeight - 27));
        if (maxScroll <= 0) {
            return false;
        }
        scrollY = (int) Math.max(0, Math.min(maxScroll, scrollY - delta * 18.0));
        return true;
    }

    private static String statusLabel(SolveResult.Status status) {
        return switch (status) {
            case OPTIMAL -> "OPTIMAL";
            case FEASIBLE -> "FEASIBLE";
            case INFEASIBLE -> "INFEASIBLE";
            case NO_TARGETS -> "IDLE";
            case ERROR -> "ERROR";
        };
    }

    private static int statusColor(SolveResult.Status status) {
        return switch (status) {
            case OPTIMAL, FEASIBLE -> Theme.OK_INK;
            case INFEASIBLE, ERROR -> Theme.RED_INK;
            case NO_TARGETS -> Theme.TEXT_MUTED;
        };
    }

    private record ClickableRow(String nodeId, int x1, int y1, int x2, int y2) {
    }
}
