package com.typeomega.planomega.client.ui;

import com.typeomega.planomega.audit.AuditReport;
import com.typeomega.planomega.audit.FrictionFlag;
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
import org.jetbrains.annotations.Nullable;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Collapsible right-hand summary drawer displaying LP-solved raw material imports,
 * final/surplus exports, total EU/t, machine counts, and clickable bottleneck nodes.
 */
public final class SummaryDrawer {

    public static final int WIDTH = 236;
    private static final DecimalFormat RATE_FMT = new DecimalFormat("#.##");

    private final List<ClickableRow> clickableNodes = new ArrayList<>();
    private int scrollY = 0;
    private int contentHeight = 0;
    private int lastViewportHeight = 0;

    public void render(
            GuiGraphics gfx,
            Font font,
            PlanGraph graph,
            SolveResult result,
            AuditReport audit,
            int x,
            int y,
            int height,
            int mouseX,
            int mouseY
    ) {
        clickableNodes.clear();
        lastViewportHeight = height;

        gfx.fill(x, y, x + WIDTH, y + height, Theme.BAR_BG);
        gfx.fill(x, y, x + 1, y + height, Theme.BAR_BORDER);

        int padX = x + 10;
        int innerW = WIDTH - 20;

        // Fixed header: Title + Solver Status badge
        int headerY = y + 8;
        gfx.drawString(font, Component.translatable("planomega.summary.title"), padX, headerY, Theme.TEXT_PRIMARY, false);
        String statusText = statusLabel(result.status());
        int statusColor = statusColor(result.status());
        int sw = font.width(statusText);
        gfx.drawString(font, statusText, x + WIDTH - sw - 10, headerY, statusColor, false);
        gfx.fill(padX, y + 24, x + WIDTH - 10, y + 25, Theme.BAR_BORDER);

        int bodyTop = y + 28;
        int bodyH = Math.max(20, height - 28);
        int maxScroll = Math.max(0, contentHeight - bodyH);
        scrollY = Math.max(0, Math.min(maxScroll, scrollY));

        gfx.enableScissor(x + 1, bodyTop, x + WIDTH, y + height);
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

        // Energy & Machines overview
        gfx.drawString(font, String.format("Consumed: %s EU/t", RATE_FMT.format(result.totalConsumptionEut())),
                padX, cy, Theme.ACCENT_AMBER, false);
        cy += 11;
        if (result.totalGenerationEut() > 0.01) {
            gfx.drawString(font, String.format("Generated: %s EU/t", RATE_FMT.format(result.totalGenerationEut())),
                    padX, cy, ResourceKind.ENERGY.color(), false);
            cy += 11;
        }
        gfx.drawString(font, String.format("Machines: %d  |  Net: %s EU/t",
                        result.totalMachinesCeil(), RATE_FMT.format(result.netEut())),
                padX, cy, Theme.TEXT_SECONDARY, false);
        cy += 13;

        // Per-tier Amperage & Energy Hatch breakdown
        if (!result.tierAmperage().isEmpty()) {
            gfx.drawString(font, Component.translatable("planomega.summary.amperage"), padX, cy, Theme.TEXT_PRIMARY, false);
            cy += 11;
            for (Map.Entry<VoltageTier, Double> entry : result.tierAmperage().entrySet()) {
                double amps = entry.getValue();
                int ampColor = amps > 16.0 + 1e-6 ? 0xFFEF4444
                        : (amps > 4.0 + 1e-6 ? Theme.ACCENT_AMBER : Theme.ACCENT_TEAL);
                String line = font.plainSubstrByWidth(
                        SolveResult.formatTierAmperage(entry.getKey(), amps), innerW);
                gfx.drawString(font, line, padX + 2, cy, ampColor, false);
                cy += 11;
            }
            cy += 4;
        }

        // Raw Material Imports
        cy = renderResourceSection(gfx, font, Component.translatable("planomega.summary.imports").getString(),
                result.netImports(), padX, cy, innerW, 0xFFFB923C);
        cy += 6;

        // Split netExports into Final Outputs (targeted / sink) vs By-products
        Map<ResourceKey, Double> finalOutputs = new java.util.LinkedHashMap<>();
        Map<ResourceKey, Double> byproducts = new java.util.LinkedHashMap<>();
        java.util.Set<ResourceKey> targetedKeys = collectTargetedKeys(graph);
        for (Map.Entry<ResourceKey, Double> entry : result.netExports().entrySet()) {
            if (targetedKeys.contains(entry.getKey())) {
                finalOutputs.put(entry.getKey(), entry.getValue());
            } else {
                byproducts.put(entry.getKey(), entry.getValue());
            }
        }

        cy = renderResourceSection(gfx, font, Component.translatable("planomega.summary.final_outputs").getString(),
                finalOutputs, padX, cy, innerW, Theme.ACCENT_TEAL);
        cy += 6;

        if (!byproducts.isEmpty()) {
            cy = renderResourceSection(gfx, font, Component.translatable("planomega.summary.byproducts").getString(),
                    byproducts, padX, cy, innerW, 0xFFFBBF24);
            cy += 6;
        }

        // Machine Bill (with machine item icons)
        if (!result.machineBom().isEmpty()) {
            gfx.drawString(font, Component.translatable("planomega.summary.bom"), padX, cy, Theme.TEXT_PRIMARY, false);
            cy += 12;

            for (MachineBomEntry bom : result.machineBom()) {
                ItemFluidIconRenderer.renderMachineIcon(gfx, bom.machineKey(), bom.tier(), padX, cy, 12);
                String tierName = VoltageTier.byIndex(bom.tier()).shortName();
                String right = bom.machineCount() + "x " + tierName;
                int rw = font.width(right);
                String name = font.plainSubstrByWidth(bom.displayName(), Math.max(24, innerW - rw - 20));
                gfx.drawString(font, name, padX + 15, cy + 2, Theme.TEXT_SECONDARY, false);
                gfx.drawString(font, right, padX + innerW - rw, cy + 2, VoltageTier.byIndex(bom.tier()).badgeColor(), false);
                cy += 14;
            }
            cy += 4;
        }

        // Bottlenecks (top machines/EU)
        List<NodeSolveStats> sorted = result.nodeStats().values().stream()
                .filter(s -> s.craftsPerSecond() > 1e-6)
                .sorted(Comparator.comparingDouble((NodeSolveStats s) -> Math.abs(s.totalEut())).reversed()
                        .thenComparing(Comparator.comparingDouble(NodeSolveStats::machinesExact).reversed()))
                .limit(5)
                .toList();
        if (!sorted.isEmpty()) {
            gfx.drawString(font, Component.translatable("planomega.summary.bottlenecks"), padX, cy, Theme.TEXT_PRIMARY, false);
            cy += 12;
            for (NodeSolveStats stat : sorted) {
                PlanNode node = graph.nodes().get(stat.nodeId());
                if (!(node instanceof ProcessNode proc)) {
                    continue;
                }
                boolean hovered = mouseY >= bodyTop && mouseX >= padX && mouseX <= padX + innerW
                        && mouseY >= cy && mouseY < cy + 14;
                if (hovered) {
                    gfx.fill(padX - 2, cy - 1, padX + innerW + 2, cy + 13, Theme.BTN_HOVER);
                }
                String label = font.plainSubstrByWidth(proc.title(), innerW - 72);
                String metric = String.format("%sx %.0fEU", RATE_FMT.format(stat.machinesExact()), stat.totalEut());
                int mw = font.width(metric);
                gfx.drawString(font, label, padX, cy + 2, Theme.TEXT_SECONDARY, false);
                gfx.drawString(font, metric, padX + innerW - mw, cy + 2, Theme.ACCENT_AMBER, false);
                if (cy + 14 > bodyTop && cy < y + height) {
                    clickableNodes.add(new ClickableRow(padX - 2, cy - 1, innerW + 4, 14, proc.id()));
                }
                cy += 15;
            }
            cy += 4;
        }

        // Audit / Friction Flags
        if (audit != null && !audit.flags().isEmpty()) {
            gfx.drawString(font, Component.translatable("planomega.summary.audit", audit.flags().size()),
                    padX, cy, Theme.ACCENT_AMBER, false);
            cy += 12;

            for (FrictionFlag flag : audit.flags()) {
                boolean hovered = mouseY >= bodyTop && flag.nodeId() != null
                        && mouseX >= padX && mouseX <= padX + innerW
                        && mouseY >= cy && mouseY < cy + 13;
                if (hovered) {
                    gfx.fill(padX - 2, cy - 1, padX + innerW + 2, cy + 12, Theme.BTN_HOVER);
                }
                String line = font.plainSubstrByWidth("\u2022 " + flag.title(), innerW);
                gfx.drawString(font, line, padX, cy + 1, flag.severity().color(), false);
                if (flag.nodeId() != null && cy + 13 > bodyTop && cy < y + height) {
                    clickableNodes.add(new ClickableRow(padX - 2, cy - 1, innerW + 4, 13, flag.nodeId()));
                }
                cy += 13;
            }
        }

        contentHeight = cy - startY + 10;
        gfx.disableScissor();
    }

    public boolean mouseScrolled(double delta) {
        int bodyH = Math.max(20, lastViewportHeight - 28);
        int maxScroll = Math.max(0, contentHeight - bodyH);
        if (maxScroll <= 0) {
            return false;
        }
        scrollY = Math.max(0, Math.min(maxScroll, scrollY - (int) Math.round(delta * 18.0)));
        return true;
    }

    private static java.util.Set<ResourceKey> collectTargetedKeys(PlanGraph graph) {
        java.util.Set<ResourceKey> keys = new java.util.HashSet<>();
        for (PlanNode node : graph.nodes().values()) {
            if (node instanceof ProcessNode proc) {
                if (proc.targetRate() != null && proc.targetRate() > 0.0) {
                    if (proc.targetPortId() != null) {
                        proc.findPort(proc.targetPortId()).ifPresent(p -> keys.add(p.resource()));
                    } else if (!proc.outputs().isEmpty()) {
                        keys.add(proc.outputs().get(0).resource());
                    }
                }
                if (proc.role() == ProcessNode.NodeRole.SINK) {
                    proc.inputs().forEach(p -> keys.add(p.resource()));
                }
            }
        }
        return keys;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button, Consumer<String> onFocusNode) {
        if (button != 0) {
            return false;
        }
        for (ClickableRow row : clickableNodes) {
            if (mouseX >= row.x && mouseX <= row.x + row.w && mouseY >= row.y && mouseY <= row.y + row.h) {
                onFocusNode.accept(row.nodeId);
                return true;
            }
        }
        return false;
    }

    private static int renderResourceSection(
            GuiGraphics gfx,
            Font font,
            String title,
            Map<ResourceKey, Double> map,
            int padX,
            int cy,
            int innerW,
            int accentColor
    ) {
        gfx.drawString(font, title, padX, cy, Theme.TEXT_PRIMARY, false);
        cy += 12;

        if (map.isEmpty()) {
            gfx.drawString(font, "-", padX + 4, cy, Theme.TEXT_MUTED, false);
            return cy + 12;
        }

        for (Map.Entry<ResourceKey, Double> entry : map.entrySet()) {
            ResourceKey key = entry.getKey();
            double rate = entry.getValue();
            ItemFluidIconRenderer.render(gfx, key, padX, cy, 12);

            String rateStr = formatRate(key, rate);
            int rw = font.width(rateStr);
            String name = font.plainSubstrByWidth(key.shortName(), Math.max(24, innerW - rw - 18));
            gfx.drawString(font, name, padX + 16, cy + 2, Theme.TEXT_SECONDARY, false);
            gfx.drawString(font, rateStr, padX + innerW - rw, cy + 2, accentColor, false);
            cy += 14;
        }
        return cy;
    }

    private static String formatRate(ResourceKey key, double perSec) {
        if (key.kind() == ResourceKind.FLUID) {
            return RATE_FMT.format(perSec) + " mB/s";
        }
        return RATE_FMT.format(perSec) + "/s";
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
            case OPTIMAL, FEASIBLE -> 0xFF4ADE80;
            case INFEASIBLE, ERROR -> 0xFFEF4444;
            case NO_TARGETS -> Theme.TEXT_MUTED;
        };
    }

    private record ClickableRow(int x, int y, int w, int h, String nodeId) {
    }
}
