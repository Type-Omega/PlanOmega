package com.typeomega.planomega.client.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.typeomega.planomega.audit.FrictionFlag;
import com.typeomega.planomega.client.ui.CanvasGeometry.Vec2;
import com.typeomega.planomega.client.ui.CanvasRenderer.RenderContext;
import com.typeomega.planomega.model.ProcessNode;
import com.typeomega.planomega.model.ProcessNode.CoilTier;
import com.typeomega.planomega.model.RecipeNode;
import com.typeomega.planomega.model.ResourceKind;
import com.typeomega.planomega.model.ResourcePort;
import com.typeomega.planomega.model.VirtualRecipeNode;
import com.typeomega.planomega.model.VoltageTier;
import com.typeomega.planomega.recipe.MachineCatalog;
import com.typeomega.planomega.solver.OverclockCalculator;
import com.typeomega.planomega.solver.OverclockCalculator.OverclockSpec;
import com.typeomega.planomega.solver.SolveResult.NodeSolveStats;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.awt.Color;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

/**
 * Renders rich GTNH-Planner-inspired recipe cards with machine item icons, category-tinted headers,
 * voltage tier and amperage badges, coil/parallel/overclock strip, item/fluid texture ports with
 * per-craft and /s rates, and solver machine count / EU/t footers.
 */
public final class CardRenderer {

    private static final DecimalFormat AMT_FMT = new DecimalFormat("#.##", DecimalFormatSymbols.getInstance(Locale.ROOT));
    private static final DecimalFormat RATE_FMT = new DecimalFormat("#.##", DecimalFormatSymbols.getInstance(Locale.ROOT));

    private CardRenderer() {
    }

    public static void drawProcessNode(
            GuiGraphics gfx,
            Font font,
            ProcessNode node,
            RenderContext ctx,
            CanvasGeometry.FlowHighlight flowHighlight
    ) {
        int x = (int) Math.round(node.x());
        int y = (int) Math.round(node.y());
        int w = (int) Math.round(CanvasGeometry.visualWidth(node));
        int h = (int) Math.round(CanvasGeometry.visualHeight(node));

        boolean selected = ctx.selectedNodeIds().contains(node.id());
        boolean hovered = node.id().equals(ctx.hoveredNodeId());
        boolean inFlow = flowHighlight.isActive() && flowHighlight.nodeIds().contains(node.id());
        boolean activeSearch = node.id().equals(ctx.activeSearchNodeId());
        boolean searchMatch = ctx.searchMatchedNodeIds().contains(node.id());
        boolean virtual = node.isVirtual();
        ProcessNode.NodeRole role = node.role();
        boolean isSource = role == ProcessNode.NodeRole.SOURCE;
        boolean isSink = role == ProcessNode.NodeRole.SINK;

        int headerBg = headerColorFor(node);
        int defaultBorder = isSource ? Theme.ACCENT_TEAL
                : (isSink ? 0xFFA855F7
                : (virtual ? Theme.NODE_VIRTUAL_BORDER
                : (hovered ? 0xFF64748B : Theme.NODE_BORDER)));
        int border = selected ? Theme.NODE_SELECTED_BORDER
                : (activeSearch ? 0xFFFBBF24
                : (inFlow ? 0xFF93C5FD : defaultBorder));

        // Soft multi-layer shadow
        gfx.fill(x + 3, y + 4, x + w + 3, y + h + 4, 0x26000000);
        gfx.fill(x + 1, y + 2, x + w + 1, y + h + 2, 0x44000000);

        // Card body & header
        gfx.fill(x, y, x + w, y + h, Theme.NODE_BG);
        int headerH = (int) ProcessNode.HEADER_HEIGHT;
        int metaH = (int) ProcessNode.META_HEIGHT;
        gfx.fill(x, y, x + w, y + headerH, headerBg);
        gfx.fill(x, y + headerH - 1, x + w, y + headerH, 0x44FFFFFF);
        gfx.fill(x, y + headerH, x + w, y + headerH + metaH, 0x880B1017);
        gfx.fill(x, y + headerH + metaH - 1, x + w, y + headerH + metaH, 0x22FFFFFF);

        // Footer bar background
        int footerH = (int) ProcessNode.FOOTER_PADDING;
        int footerY = y + h - footerH;
        gfx.fill(x, footerY, x + w, y + h, 0xAA0B1017);
        gfx.fill(x, footerY, x + w, footerY + 1, 0x22FFFFFF);

        // Crisp 1-px border & selection/highlight ring
        if (virtual) {
            drawDashedOutline(gfx, x, y, w, h, border);
        } else {
            drawOutline(gfx, x, y, w, h, border);
        }
        if (selected) {
            drawOutline(gfx, x - 1, y - 1, w + 2, h + 2, Theme.withAlpha(Theme.NODE_SELECTED_BORDER, 0x88));
        } else if (activeSearch) {
            drawOutline(gfx, x - 2, y - 2, w + 4, h + 4, 0xCCFBBF24);
        } else if (searchMatch) {
            drawOutline(gfx, x - 1, y - 1, w + 2, h + 2, 0x88F59E0B);
        } else if (inFlow) {
            drawOutline(gfx, x - 1, y - 1, w + 2, h + 2, 0x6693C5FD);
        }

        OverclockSpec oc = OverclockCalculator.compute(node);
        NodeSolveStats stats = (ctx.solveResult() != null && ctx.solveResult().isSolved())
                ? ctx.solveResult().nodeStats().get(node.id())
                : null;
        double craftsPerSec = stats != null ? stats.craftsPerSecond() : 0.0;

        boolean drawText = ctx.viewport().zoom() >= 0.42;
        if (drawText) {
            drawHeader(gfx, font, node, oc, stats, x, y, w, headerH);
            drawMetaStrip(gfx, font, node, oc, x, y + headerH, w, metaH);
            drawFooter(gfx, font, node, stats, x, footerY, w, footerH);
        }

        // Center divider between inputs and outputs
        int portTopY = y + headerH + metaH;
        gfx.fill(x + w / 2, portTopY + 3, x + w / 2 + 1, footerY - 3, 0x1EFFFFFF);

        // Ports (inputs on left, outputs on right)
        int halfW = (w / 2) - 8;
        for (ResourcePort port : node.inputs()) {
            drawPort(gfx, font, node, port, true, halfW, drawText, oc.ocSteps(), craftsPerSec, ctx);
        }
        for (ResourcePort port : node.outputs()) {
            drawPort(gfx, font, node, port, false, halfW, drawText, oc.ocSteps(), craftsPerSec, ctx);
        }

        // Audit / Friction flag indicator badge on top-left corner
        if (ctx.auditReport() != null) {
            List<FrictionFlag> nodeFlags = ctx.auditReport().forNode(node.id());
            if (!nodeFlags.isEmpty()) {
                int flagColor = nodeFlags.stream()
                        .map(f -> f.severity().color())
                        .findFirst()
                        .orElse(Theme.ACCENT_AMBER);
                String tag = "!" + nodeFlags.size();
                int tw = font.width(tag) + 15;
                int fx = x - 2;
                int fy = y - 11;
                gfx.fill(fx, fy, fx + tw, fy + 10, 0xEE0D1117);
                drawOutline(gfx, fx, fy, tw, 10, flagColor);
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
            int w,
            int headerH
    ) {
        // Machine item icon on left
        ItemFluidIconRenderer.renderMachineIcon(gfx, node.machineId(), node.tier(), x + 5, y + 5, 16);

        // Voltage tier badge on right
        VoltageTier tier = VoltageTier.byIndex(node.tier());
        String tierName = tier.shortName();
        int tierW = font.width(tierName) + 8;
        int tx = x + w - tierW - 5;
        int by = y + 6;
        gfx.fill(tx, by, tx + tierW, by + 14, Theme.withAlpha(tier.badgeColor(), 0x38));
        drawOutline(gfx, tx, by, tierW, 14, tier.badgeColor());
        gfx.drawString(font, tierName, tx + 4, by + 3, tier.badgeColor(), false);

        // Amps badge beside tier badge when drawing/producing EU
        int rightEdge = tx - 4;
        double amps = stats != null && stats.amps() > 1e-4
                ? stats.amps()
                : (oc.effectiveEut() > 0 ? NodeSolveStats.computeAmps(oc.effectiveEut(), oc.machineTier()) : 0.0);
        if (amps > 0.01 && !node.isExternalIo()) {
            String ampText = AMT_FMT.format(amps) + "A";
            int aw = font.width(ampText) + 6;
            int ax = rightEdge - aw;
            gfx.fill(ax, by, ax + aw, by + 14, 0xAA0F172A);
            drawOutline(gfx, ax, by, aw, 14, 0xFF475569);
            gfx.drawString(font, ampText, ax + 3, by + 3, Theme.TEXT_SECONDARY, false);
            rightEdge = ax - 4;
        }

        // Machine name (prefer concrete machine name if resolved, otherwise node title)
        String headerName = resolveHeaderName(node);
        String prefix = node.role() == ProcessNode.NodeRole.SOURCE ? "[SRC] "
                : (node.role() == ProcessNode.NodeRole.SINK ? "[SINK] "
                : (node.isVirtual() ? "[SIM] " : ""));
        int titleColor = node.role() == ProcessNode.NodeRole.SOURCE ? 0xFF5EEAD4
                : (node.role() == ProcessNode.NodeRole.SINK ? 0xFFD8B4FE
                : (node.isVirtual() ? 0xFFFDE68A : Theme.TEXT_PRIMARY));
        int titleX = x + 25;
        int maxTitleW = Math.max(20, rightEdge - titleX);
        String clipped = font.plainSubstrByWidth(prefix + headerName, maxTitleW);
        gfx.drawString(font, clipped, titleX, y + (headerH - 8) / 2, titleColor, false);
    }

    private static String resolveHeaderName(ProcessNode node) {
        if (node.machineId() != null) {
            var choice = MachineCatalog.findById(node.machineId());
            if (choice.isPresent()) {
                return choice.get().displayName();
            }
        }
        return node.title();
    }

    private static void drawMetaStrip(
            GuiGraphics gfx,
            Font font,
            ProcessNode node,
            OverclockSpec oc,
            int x,
            int y,
            int w,
            int metaH
    ) {
        int cx = x + 6;
        int cy = y + 4;
        int maxX = x + w - 6;

        // Effective duration + OC/Parallel chips
        String durText = AMT_FMT.format(oc.effectiveTicks() / 20.0) + "s";
        cx = drawMiniChip(gfx, font, durText, Theme.TEXT_SECONDARY, 0xFF1A2332, cx, cy, maxX);

        if (oc.ocSteps() > 0) {
            String ocText = node.perfectOverclock() ? ("POCx" + oc.ocSteps()) : ("OCx" + oc.ocSteps());
            cx = drawMiniChip(gfx, font, ocText, 0xFF38BDF8, 0xFF102A3A, cx, cy, maxX);
        }
        if (oc.subtickParallels() > 1) {
            cx = drawMiniChip(gfx, font, "STx" + oc.subtickParallels(), 0xFF4ADE80, 0xFF102E20, cx, cy, maxX);
        }
        if (oc.parallelCount() > 1) {
            cx = drawMiniChip(gfx, font, oc.parallelCount() + "P", 0xFFC084FC, 0xFF28193D, cx, cy, maxX);
        }
        if (node.circuit() != null) {
            cx = drawMiniChip(gfx, font, "C" + node.circuit(), Theme.ACCENT_TEAL, 0xFF0F2D2B, cx, cy, maxX);
        }

        // Coil chip (red if selected coil is colder than recipe requirement)
        CoilTier coil = CoilTier.fromId(node.coilTier());
        if (coil != null || node.coilTemp() > 0) {
            boolean tooCold = coil != null && node.coilTemp() > 0 && coil.temperatureK() < node.coilTemp();
            String coilText = coil != null ? coil.displayName() : (node.coilTemp() + "K");
            int textCol = tooCold ? 0xFFEF4444 : 0xFFFBBF24;
            int bgCol = tooCold ? 0xFF3A1418 : 0xFF33230E;
            cx = drawMiniChip(gfx, font, coilText, textCol, bgCol, cx, cy, maxX);
        }
        if (node.cleanroom()) {
            drawMiniChip(gfx, font, "CR", 0xFF93C5FD, 0xFF162742, cx, cy, maxX);
        }
    }

    private static int drawMiniChip(
            GuiGraphics gfx,
            Font font,
            String text,
            int textColor,
            int bgColor,
            int x,
            int y,
            int maxX
    ) {
        int cw = font.width(text) + 6;
        if (x + cw > maxX) {
            return x;
        }
        gfx.fill(x, y - 1, x + cw, y + 10, bgColor);
        drawOutline(gfx, x, y - 1, cw, 11, Theme.withAlpha(textColor, 0x66));
        gfx.drawString(font, text, x + 3, y + 1, textColor, false);
        return x + cw + 3;
    }

    private static void drawFooter(
            GuiGraphics gfx,
            Font font,
            ProcessNode node,
            @Nullable NodeSolveStats stats,
            int x,
            int y,
            int w,
            int footerH
    ) {
        boolean pinned = node instanceof RecipeNode r && r.lockedRate() != null;
        int ty = y + (footerH - 8) / 2;

        if (stats != null && stats.craftsPerSecond() > 1e-6) {
            String countText = AMT_FMT.format(stats.machinesExact()) + " \u00D7 (" + stats.machinesCeil() + ")";
            if (pinned) {
                countText = "[PIN] " + countText;
            }
            int countColor = pinned ? Theme.ACCENT_AMBER : Theme.ACCENT_TEAL;
            gfx.drawString(font, countText, x + 7, ty, countColor, false);

            String eutText = formatCompactEut(stats.totalEut());
            int ew = font.width(eutText);
            int eutColor = stats.totalEut() < 0 ? ResourceKind.ENERGY.color() : 0xFFFBBF24;
            gfx.drawString(font, eutText, x + w - ew - 7, ty, eutColor, false);
        } else {
            String idle = pinned
                    ? "[PIN] 0 \u00D7"
                    : Component.translatable("planomega.card.idle").getString();
            gfx.drawString(font, font.plainSubstrByWidth(idle, w / 2), x + 7, ty, Theme.TEXT_MUTED, false);

            if (node.eut() != 0) {
                String eutText = formatCompactEut(node.eut());
                int ew = font.width(eutText);
                gfx.drawString(font, eutText, x + w - ew - 7, ty, Theme.TEXT_SECONDARY, false);
            }
        }
    }

    private static void drawPort(
            GuiGraphics gfx,
            Font font,
            ProcessNode node,
            ResourcePort port,
            boolean isInput,
            int maxWidth,
            boolean drawText,
            int ocSteps,
            double craftsPerSec,
            RenderContext ctx
    ) {
        Vec2 pos = CanvasGeometry.portWorldPos(node, port);
        int px = (int) Math.round(pos.x());
        int py = (int) Math.round(pos.y());

        boolean hovered = ctx.hoveredPort() != null
                && ctx.hoveredPort().nodeId().equals(node.id())
                && ctx.hoveredPort().port().id().equals(port.id());
        boolean wiringSource = ctx.wiringSourcePort() != null
                && ctx.wiringSourcePort().nodeId().equals(node.id())
                && ctx.wiringSourcePort().port().id().equals(port.id());

        int portColor = ItemFluidIconRenderer.resolveResourceColor(port.resource());
        int radius = (hovered || wiringSource) ? 5 : 4;
        gfx.fill(px - radius, py - radius, px + radius, py + radius, (hovered || wiringSource) ? 0xFFFFFFFF : portColor);
        gfx.fill(px - radius + 1, py - radius + 1, px + radius - 1, py + radius - 1,
                port.catalyst() ? 0xFF0F172A : portColor);

        if (!drawText) {
            return;
        }

        boolean drawIcon = ctx.viewport().zoom() >= 0.50;
        int iconSize = 16;

        String perCraft = formatPortAmount(port);
        String rateText = buildRateBadge(port, ocSteps, craftsPerSec);
        String subText = buildSubText(port, ocSteps, rateText);

        PoseStack pose = gfx.pose();
        int topColor = port.catalyst() ? 0xFFC4B5FD : Theme.TEXT_PRIMARY;
        int subColor = port.catalyst() ? 0xFFA78BFA
                : (port.chance() < 0.9999 ? Theme.ACCENT_AMBER : Theme.ACCENT_TEAL);

        if (isInput) {
            int iconX = px + 6;
            int textX = iconX + (drawIcon ? iconSize + 4 : 0);
            if (drawIcon) {
                if (port.catalyst()) {
                    drawOutline(gfx, iconX - 1, py - 9, iconSize + 2, iconSize + 2, 0xFF8B5CF6);
                }
                ItemFluidIconRenderer.render(gfx, port.resource(), iconX, py - 8, iconSize);
            }
            int availW = Math.max(16, maxWidth - (textX - px));
            drawScaledString(gfx, font, pose, font.plainSubstrByWidth(perCraft, availW), textX, py - 7, topColor, 0.90f);
            if (!subText.isEmpty()) {
                drawScaledString(gfx, font, pose, subText, textX, py + 2, subColor, 0.78f);
            }
        } else {
            int iconX = px - 6 - iconSize;
            int rightTextX = px - 6 - (drawIcon ? iconSize + 4 : 0);
            if (drawIcon) {
                if (port.catalyst()) {
                    drawOutline(gfx, iconX - 1, py - 9, iconSize + 2, iconSize + 2, 0xFF8B5CF6);
                }
                ItemFluidIconRenderer.render(gfx, port.resource(), iconX, py - 8, iconSize);
            }
            int topW = Math.round(font.width(perCraft) * 0.90f);
            drawScaledString(gfx, font, pose, perCraft, rightTextX - topW, py - 7, topColor, 0.90f);
            if (!subText.isEmpty()) {
                int subW = Math.round(font.width(subText) * 0.78f);
                drawScaledString(gfx, font, pose, subText, rightTextX - subW, py + 2, subColor, 0.78f);
            }
        }
    }

    private static String buildRateBadge(ResourcePort port, int ocSteps, double craftsPerSec) {
        if (craftsPerSec <= 1e-6 || port.catalyst()) {
            return "";
        }
        double perCraft = OverclockCalculator.expectedAmountPerCraft(port, ocSteps);
        double rate = perCraft * craftsPerSec;
        if (rate <= 1e-6) {
            return "";
        }
        return port.resource().kind() == ResourceKind.FLUID
                ? RATE_FMT.format(rate) + "mB/s"
                : RATE_FMT.format(rate) + "/s";
    }

    private static String buildSubText(ResourcePort port, int ocSteps, String rateText) {
        StringBuilder sb = new StringBuilder();
        if (port.catalyst()) {
            sb.append("NC");
        } else if (!rateText.isEmpty()) {
            sb.append(rateText);
        }
        if (port.chance() < 0.9999) {
            double eff = Math.min(1.0, Math.max(0.0, port.chance() + ocSteps * port.tierChanceBoost()));
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append((int) Math.round(eff * 100.0)).append('%');
        }
        return sb.toString();
    }

    private static void drawScaledString(
            GuiGraphics gfx,
            Font font,
            PoseStack pose,
            String text,
            int x,
            int y,
            int color,
            float scale
    ) {
        pose.pushPose();
        pose.translate(x, y, 0f);
        pose.scale(scale, scale, 1.0f);
        gfx.drawString(font, text, 0, 0, color, false);
        pose.popPose();
    }

    public static int headerColorFor(ProcessNode node) {
        if (node.role() == ProcessNode.NodeRole.SOURCE) {
            return 0xFF103830;
        }
        if (node.role() == ProcessNode.NodeRole.SINK) {
            return 0xFF2E1A42;
        }
        if (node.isVirtual()) {
            return Theme.NODE_VIRTUAL_HEADER_BG;
        }
        String t = node.recipeTypeId() == null ? "" : node.recipeTypeId().toLowerCase(Locale.ROOT);
        if (t.contains("blast") || t.contains("smelt") || t.contains("alloy") || t.contains("coke") || t.contains("pyrolyse")) {
            return 0xFF472419;
        }
        if (t.contains("chem") || t.contains("mixer") || t.contains("crack") || t.contains("distill") || t.contains("electrolyz")) {
            return 0xFF143647;
        }
        if (t.contains("wire") || t.contains("bend") || t.contains("extrud") || t.contains("lathe") || t.contains("assembl") || t.contains("form")) {
            return 0xFF1D314A;
        }
        if (t.contains("macerat") || t.contains("centrifug") || t.contains("sift") || t.contains("wash") || t.contains("ore")) {
            return 0xFF3A3416;
        }
        if (t.contains("circuit") || t.contains("laser") || t.contains("engrav") || t.contains("fusion") || t.contains("research")) {
            return 0xFF2B2047;
        }
        if (t.contains("generat") || t.contains("turbine") || t.contains("boiler")) {
            return 0xFF143A26;
        }
        float hue = ((t.hashCode() * 0.618033988749895f) % 1.0f + 1.0f) % 1.0f;
        int rgb = Color.HSBtoRGB(hue, 0.42f, 0.28f);
        return 0xFF000000 | (rgb & 0x00FFFFFF);
    }

    public static String formatCompactEut(double eut) {
        double abs = Math.abs(eut);
        String sign = eut < 0 ? "-" : "";
        if (abs >= 1_000_000.0) {
            return sign + AMT_FMT.format(abs / 1_000_000.0) + "M EU/t";
        }
        if (abs >= 10_000.0) {
            return sign + AMT_FMT.format(abs / 1_000.0) + "k EU/t";
        }
        return sign + AMT_FMT.format(abs) + " EU/t";
    }

    private static String formatPortAmount(ResourcePort port) {
        String base = AMT_FMT.format(port.amount());
        if (port.resource().kind() == ResourceKind.FLUID) {
            return base + "mB";
        }
        if (port.resource().kind() == ResourceKind.ENERGY) {
            return base + "EU";
        }
        return base + "x";
    }

    private static void drawOutline(GuiGraphics gfx, int x, int y, int w, int h, int color) {
        gfx.fill(x, y, x + w, y + 1, color);
        gfx.fill(x, y + h - 1, x + w, y + h, color);
        gfx.fill(x, y, x + 1, y + h, color);
        gfx.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static void drawDashedOutline(GuiGraphics gfx, int x, int y, int w, int h, int color) {
        int dash = 6;
        int gap = 4;
        for (int dx = 0; dx < w; dx += dash + gap) {
            int segEnd = Math.min(w, dx + dash);
            gfx.fill(x + dx, y, x + segEnd, y + 1, color);
            gfx.fill(x + dx, y + h - 1, x + segEnd, y + h, color);
        }
        for (int dy = 0; dy < h; dy += dash + gap) {
            int segEnd = Math.min(h, dy + dash);
            gfx.fill(x, y + dy, x + 1, y + segEnd, color);
            gfx.fill(x + w - 1, y + dy, x + w, y + segEnd, color);
        }
    }
}
