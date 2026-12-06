package com.typeomega.planomega.client.hologram;

import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.balancer.BalanceResult;
import com.typeomega.planomega.hologram.HologramPin;
import com.typeomega.planomega.hologram.PlanHologramMatcher;
import com.typeomega.planomega.hologram.PlanHologramMatcher.PlannedNodeRates;
import com.typeomega.planomega.integration.gtceu.GTCeuMachineInspector.MachineSnapshot;
import com.typeomega.planomega.ui.mui.GuiDraw;
import com.typeomega.planomega.ui.theme.Hyb;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Compact modal screen allowing the player to pin a matching PlanOmega node to a GTCEu machine.
 */
public final class HologramPinPickerScreen extends Screen {

    private static final int PANEL_WIDTH = 340;
    private static final int ROW_HEIGHT = 28;
    private static final int VISIBLE_ROWS = 7;

    private final String dimension;
    private final BlockPos machinePos;
    private final MachineSnapshot snapshot;
    private final Graph graph;
    private final List<Node> candidates;
    private final @Nullable HologramPin existingPin;

    private int scrollOffset = 0;
    private int panelLeft;
    private int panelTop;
    private int panelHeight;

    public HologramPinPickerScreen(
            String dimension,
            BlockPos machinePos,
            MachineSnapshot snapshot,
            Graph graph,
            List<Node> candidates,
            @Nullable HologramPin existingPin
    ) {
        super(Component.translatable("planomega.hologram.picker.title"));
        this.dimension = dimension;
        this.machinePos = machinePos;
        this.snapshot = snapshot;
        this.graph = graph;
        this.candidates = candidates;
        this.existingPin = existingPin;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        int listHeight = Math.max(1, Math.min(VISIBLE_ROWS, candidates.size())) * ROW_HEIGHT;
        this.panelHeight = 76 + listHeight + 34;
        this.panelLeft = (this.width - PANEL_WIDTH) / 2;
        this.panelTop = (this.height - panelHeight) / 2;

        int btnY = panelTop + panelHeight - 28;
        if (existingPin != null) {
            addRenderableWidget(Button.builder(Component.translatable("planomega.hologram.picker.unpin"), btn -> {
                HologramClientManager.unpinMachine(dimension, machinePos);
                onClose();
            }).bounds(panelLeft + 12, btnY, 96, 20).build());
        }

        addRenderableWidget(Button.builder(Component.translatable("planomega.ui.cancel"), btn -> onClose())
                .bounds(panelLeft + PANEL_WIDTH - 92, btnY, 80, 20)
                .build());
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        renderBackground(gfx);

        // Panel background and border
        gfx.fill(panelLeft, panelTop, panelLeft + PANEL_WIDTH, panelTop + panelHeight, 0xEE141820);
        gfx.renderOutline(panelLeft, panelTop, PANEL_WIDTH, panelHeight, 0xFF3A4458);

        gfx.drawString(font, title, panelLeft + 12, panelTop + 10, 0xFFE6EDF3, false);
        Component machineLabel = Component.translatable(snapshot.displayNameKey());
        gfx.drawString(font, machineLabel, panelLeft + 12, panelTop + 24, 0xFF9FB0C4, false);
        gfx.drawString(font, Component.translatable("planomega.hologram.picker.plan_label", graph.getName()),
                panelLeft + 12, panelTop + 36, 0xFF7D8590, false);

        int listTop = panelTop + 54;
        if (candidates.isEmpty()) {
            gfx.drawString(font, Component.translatable("planomega.hologram.picker.empty"),
                    panelLeft + 14, listTop + 8, 0xFFD29922, false);
        } else {
            BalanceResult solveResult = ActivePlanSession.getSolveResult();
            int maxRows = Math.min(VISIBLE_ROWS, candidates.size() - scrollOffset);
            GuiDraw.begin(gfx);
            for (int i = 0; i < maxRows; i++) {
                Node node = candidates.get(scrollOffset + i);
                int rowY = listTop + i * ROW_HEIGHT;
                int rowX = panelLeft + 10;
                int rowW = PANEL_WIDTH - 20;
                boolean hovered = mouseX >= rowX && mouseX <= rowX + rowW && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT - 2;
                boolean pinned = existingPin != null && existingPin.nodeId().equals(node.id.toString());

                int bg = pinned ? 0xFF1C3828 : (hovered ? 0xFF232B3A : 0xFF1A202C);
                int border = pinned ? 0xFF3FB950 : (hovered ? 0xFF58A6FF : 0xFF2D3648);
                gfx.fill(rowX, rowY, rowX + rowW, rowY + ROW_HEIGHT - 2, bg);
                gfx.renderOutline(rowX, rowY, rowW, ROW_HEIGHT - 2, border);

                if (!node.outputs.isEmpty()) {
                    final var p = node.outputs.get(0);
                    Hyb.icon(p.getDisplayStack(), p.getValue() instanceof net.minecraftforge.fluids.FluidStack fs ? fs : null, rowX + 5, rowY + 5, 16, 0);
                } else if (!node.inputs.isEmpty()) {
                    final var p = node.inputs.get(0);
                    Hyb.icon(p.getDisplayStack(), p.getValue() instanceof net.minecraftforge.fluids.FluidStack fs ? fs : null, rowX + 5, rowY + 5, 16, 0);
                }

                PlannedNodeRates rates = PlanHologramMatcher.computePlannedRates(graph, solveResult, node);
                String titleText = font.plainSubstrByWidth(node.machineName, rowW - 95);
                gfx.drawString(font, titleText, rowX + 26, rowY + 4, 0xFFE6EDF3, false);
                String meta = (rates != null ? rates.machinesCeil() : 0) + "x \u2022 " + node.recipeTypeId;
                gfx.drawString(font, font.plainSubstrByWidth(meta, rowW - 34), rowX + 26, rowY + 15, 0xFF8B949E, false);
            }
            GuiDraw.end();
        }

        super.render(gfx, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && !candidates.isEmpty()) {
            int listTop = panelTop + 54;
            int maxRows = Math.min(VISIBLE_ROWS, candidates.size() - scrollOffset);
            int rowX = panelLeft + 10;
            int rowW = PANEL_WIDTH - 20;
            for (int i = 0; i < maxRows; i++) {
                int rowY = listTop + i * ROW_HEIGHT;
                if (mouseX >= rowX && mouseX <= rowX + rowW && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT - 2) {
                    Node selected = candidates.get(scrollOffset + i);
                    HologramClientManager.pinMachine(dimension, machinePos, graph, selected);
                    onClose();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (candidates.size() > VISIBLE_ROWS) {
            int maxOffset = candidates.size() - VISIBLE_ROWS;
            scrollOffset = Math.max(0, Math.min(maxOffset, scrollOffset - (int) Math.signum(delta)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }
}
