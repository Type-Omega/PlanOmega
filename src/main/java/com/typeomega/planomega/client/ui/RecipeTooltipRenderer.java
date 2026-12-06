package com.typeomega.planomega.client.ui;

import com.typeomega.planomega.model.ProcessNode;
import com.typeomega.planomega.model.RecipeNode;
import com.typeomega.planomega.model.ResourceKind;
import com.typeomega.planomega.model.ResourcePort;
import com.typeomega.planomega.model.VoltageTier;
import com.typeomega.planomega.recipe.MachineCatalog;
import com.typeomega.planomega.solver.OverclockCalculator;
import com.typeomega.planomega.solver.OverclockCalculator.OverclockSpec;
import com.typeomega.planomega.solver.SolveResult.NodeSolveStats;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

/**
 * Renders EMI-style recipe hover tooltips (with recipe ID, machine/tier/OC details,
 * and icon-backed input/output lists) and port hover tooltips.
 */
public final class RecipeTooltipRenderer {

    private static final DecimalFormat FMT = new DecimalFormat("#.##");

    private RecipeTooltipRenderer() {
    }

    public static void renderCardTooltip(
            GuiGraphics gfx,
            Font font,
            ProcessNode node,
            @Nullable NodeSolveStats stats,
            int mouseX,
            int mouseY,
            int screenW,
            int screenH
    ) {
        OverclockSpec oc = OverclockCalculator.compute(node);
        VoltageTier tier = VoltageTier.byIndex(node.tier());
        String machineName = node.machineId() != null
                ? MachineCatalog.findById(node.machineId()).map(MachineCatalog.MachineChoice::displayName).orElse(node.title())
                : node.title();

        List<String> headerLines = new ArrayList<>();
        headerLines.add(machineName + " [" + tier.shortName() + "]");
        StringBuilder meta = new StringBuilder();
        meta.append(FMT.format(oc.effectiveEut())).append(" EU/t  |  ")
                .append(FMT.format(oc.effectiveTicks() / 20.0)).append("s");
        if (oc.ocSteps() > 0) {
            meta.append("  |  OCx").append(oc.ocSteps());
        }
        if (oc.parallelCount() > 1) {
            meta.append("  |  ").append(oc.parallelCount()).append("P");
        }
        if (node.circuit() != null) {
            meta.append("  |  C").append(node.circuit());
        }
        if (node.coilTemp() > 0) {
            meta.append("  |  ").append(node.coilTemp()).append("K");
        }
        headerLines.add(meta.toString());
        if (stats != null && stats.craftsPerSecond() > 1e-6) {
            headerLines.add(FMT.format(stats.machinesExact()) + " x (" + stats.machinesCeil() + ")  |  "
                    + FMT.format(stats.amps()) + "A  |  " + CardRenderer.formatCompactEut(stats.totalEut()));
        }

        String recipeIdLine = (node instanceof RecipeNode r) ? r.recipeId() : node.recipeTypeId();
        String hintLine = Component.translatable("planomega.tooltip.card_hint").getString();

        int maxRows = Math.max(node.inputs().size(), node.outputs().size());
        int colW = 112;
        int panelW = Math.max(236, font.width(headerLines.get(0)) + 16);
        panelW = Math.max(panelW, Math.min(340, font.width(recipeIdLine) + 16));
        panelW = Math.max(panelW, colW * 2 + 28);

        int headerH = headerLines.size() * 11 + 8;
        int bodyH = Math.max(1, maxRows) * 18 + 8;
        int footerH = 26;
        int panelH = headerH + bodyH + footerH;

        int tx = Math.min(screenW - panelW - 6, mouseX + 12);
        int ty = Math.min(screenH - panelH - 6, mouseY + 12);
        tx = Math.max(6, tx);
        ty = Math.max(6, ty);

        // Panel background + crisp border
        gfx.fill(tx + 2, ty + 2, tx + panelW + 2, ty + panelH + 2, 0x66000000);
        gfx.fill(tx, ty, tx + panelW, ty + panelH, 0xF4101620);
        drawOutline(gfx, tx, ty, panelW, panelH, Theme.ACCENT_TEAL);

        int cy = ty + 6;
        gfx.drawString(font, headerLines.get(0), tx + 8, cy, Theme.TEXT_PRIMARY, false);
        cy += 11;
        gfx.drawString(font, headerLines.get(1), tx + 8, cy, Theme.TEXT_SECONDARY, false);
        cy += 11;
        if (headerLines.size() > 2) {
            gfx.drawString(font, headerLines.get(2), tx + 8, cy, Theme.ACCENT_TEAL, false);
            cy += 11;
        }
        gfx.fill(tx + 6, cy, tx + panelW - 6, cy + 1, Theme.BAR_BORDER);
        cy += 5;

        double cps = stats != null ? stats.craftsPerSecond() : 0.0;
        int leftX = tx + 8;
        int rightX = tx + panelW / 2 + 10;
        for (int i = 0; i < maxRows; i++) {
            int ry = cy + i * 18;
            if (i < node.inputs().size()) {
                drawPortRow(gfx, font, node.inputs().get(i), oc.ocSteps(), cps, leftX, ry, colW);
            }
            if (i < node.outputs().size()) {
                drawPortRow(gfx, font, node.outputs().get(i), oc.ocSteps(), cps, rightX, ry, colW);
            }
        }
        if (maxRows > 0) {
            gfx.drawString(font, "\u2192", tx + panelW / 2 - 3, cy + (maxRows * 18) / 2 - 4, Theme.ACCENT_TEAL, false);
        }

        int fy = ty + headerH + bodyH;
        gfx.fill(tx + 6, fy, tx + panelW - 6, fy + 1, Theme.BAR_BORDER);
        gfx.drawString(font, font.plainSubstrByWidth(recipeIdLine, panelW - 16), tx + 8, fy + 4, Theme.TEXT_MUTED, false);
        gfx.drawString(font, font.plainSubstrByWidth(hintLine, panelW - 16), tx + 8, fy + 14, 0xFF64748B, false);
    }

    public static List<Component> buildPortTooltipLines(
            ResourcePort port,
            int ocSteps,
            double craftsPerSec
    ) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(port.displayLabel()).withStyle(ChatFormatting.WHITE));
        String unit = port.resource().kind() == ResourceKind.FLUID ? " mB" : "";
        StringBuilder amt = new StringBuilder(FMT.format(port.amount())).append(unit).append(" / craft");
        if (craftsPerSec > 1e-6 && !port.catalyst()) {
            double rate = OverclockCalculator.expectedAmountPerCraft(port, ocSteps) * craftsPerSec;
            amt.append("  (").append(FMT.format(rate)).append(unit).append("/s)");
        }
        lines.add(Component.literal(amt.toString()).withStyle(ChatFormatting.AQUA));
        if (port.chance() < 0.9999) {
            double eff = Math.min(1.0, Math.max(0.0, port.chance() + ocSteps * port.tierChanceBoost()));
            lines.add(Component.translatable("planomega.tooltip.chance", Math.round(eff * 100.0))
                    .withStyle(ChatFormatting.GOLD));
        }
        if (port.catalyst()) {
            lines.add(Component.translatable("planomega.tooltip.non_consumed")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        lines.add(Component.translatable("planomega.tooltip.port_hint").withStyle(ChatFormatting.GRAY));
        return lines;
    }

    private static void drawPortRow(
            GuiGraphics gfx,
            Font font,
            ResourcePort port,
            int ocSteps,
            double craftsPerSec,
            int x,
            int y,
            int maxW
    ) {
        ItemFluidIconRenderer.render(gfx, port.resource(), x, y, 14);
        String unit = port.resource().kind() == ResourceKind.FLUID ? "mB" : "x";
        StringBuilder text = new StringBuilder(FMT.format(port.amount())).append(unit);
        if (craftsPerSec > 1e-6 && !port.catalyst()) {
            double rate = OverclockCalculator.expectedAmountPerCraft(port, ocSteps) * craftsPerSec;
            text.append(" (").append(FMT.format(rate)).append("/s)");
        }
        if (port.catalyst()) {
            text.append(" [NC]");
        } else if (port.chance() < 0.9999) {
            double eff = Math.min(1.0, Math.max(0.0, port.chance() + ocSteps * port.tierChanceBoost()));
            text.append(" ").append(Math.round(eff * 100.0)).append("%");
        }
        int color = port.catalyst() ? 0xFFC4B5FD : Theme.TEXT_PRIMARY;
        gfx.drawString(font, font.plainSubstrByWidth(text.toString(), maxW - 18), x + 18, y + 3, color, false);
    }

    private static void drawOutline(GuiGraphics gfx, int x, int y, int w, int h, int color) {
        gfx.fill(x, y, x + w, y + 1, color);
        gfx.fill(x, y + h - 1, x + w, y + h, color);
        gfx.fill(x, y, x + 1, y + h, color);
        gfx.fill(x + w - 1, y, x + w, y + h, color);
    }
}
