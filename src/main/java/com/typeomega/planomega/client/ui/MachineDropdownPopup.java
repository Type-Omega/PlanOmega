/*
 * Portions of this file are ported/adapted from GTNH Planner (MIT License).
 * Copyright (c) 2026 Sbancuz — https://github.com/jackwrichards/gtnh-planner-mod
 */
package com.typeomega.planomega.client.ui;

import com.typeomega.planomega.recipe.MachineCatalog.MachineChoice;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * In-canvas dropdown menu opened from a machine card's header (`Machine Name ▾`),
 * listing compatible GTCEu tiers and GTNA multiblocks for that recipe type.
 *
 * // EN: Inline machine switcher dropdown positioned under the card's machine name bar.
 * // PT: Menu suspenso inline para trocar a máquina diretamente abaixo do cabeçalho do cartão.
 * // ZH: 位于机器卡片标题栏下方的内联机器切换下拉菜单。
 */
public final class MachineDropdownPopup {

    private static final int WIDTH = 268;
    private static final int HEADER_H = 18;
    private static final int ROW_H = 22;
    private static final int MAX_ROWS = 7;

    private final String nodeId;
    private final String currentMachineId;
    private final int minTier;
    private final List<MachineChoice> choices;
    private final int x;
    private final int y;
    private final Consumer<MachineChoice> onSelect;
    private int scrollOffset = 0;

    public MachineDropdownPopup(
            String nodeId,
            @Nullable String currentMachineId,
            int minTier,
            List<MachineChoice> choices,
            int screenX,
            int screenY,
            int screenW,
            int screenH,
            Consumer<MachineChoice> onSelect
    ) {
        this.nodeId = nodeId;
        this.currentMachineId = currentMachineId != null ? currentMachineId : "";
        this.minTier = minTier;
        this.choices = List.copyOf(choices);
        this.onSelect = onSelect;
        int h = popupHeight();
        this.x = Math.max(6, Math.min(screenW - WIDTH - 6, screenX));
        this.y = (screenY + h > screenH - 8) ? Math.max(6, screenY - h - 24) : screenY;
    }

    public String nodeId() {
        return nodeId;
    }

    public int popupHeight() {
        return HEADER_H + Math.min(MAX_ROWS, Math.max(1, choices.size())) * ROW_H + 4;
    }

    public boolean contains(double mx, double my) {
        return mx >= x && mx < x + WIDTH && my >= y && my < y + popupHeight();
    }

    public void render(GuiGraphics gfx, Font font, int mouseX, int mouseY) {
        int h = popupHeight();
        // Drop shadow
        gfx.fill(x + 4, y + 5, x + WIDTH + 4, y + h + 5, 0x33000000);
        gfx.fill(x, y, x + WIDTH, y + h, Theme.KEY_EDGE);
        gfx.fill(x + 1, y + 1, x + WIDTH - 1, y + h - 1, Theme.CARD_SURFACE);
        gfx.fill(x + 1, y + 1, x + WIDTH - 1, y + HEADER_H, Theme.CARD_WELL_BG);
        gfx.fill(x + 1, y + HEADER_H, x + WIDTH - 1, y + HEADER_H + 1, Theme.CARD_HAIR);

        String title = Component.translatable("planomega.machine_chooser.dropdown_header").getString();
        gfx.drawString(font, title, x + 7, y + 5, Theme.TEXT_SECONDARY, false);

        int visible = Math.min(MAX_ROWS, choices.size());
        for (int i = 0; i < visible; i++) {
            int idx = scrollOffset + i;
            if (idx >= choices.size()) {
                break;
            }
            MachineChoice c = choices.get(idx);
            int ry = y + HEADER_H + 2 + i * ROW_H;
            boolean active = c.machineId().equals(currentMachineId);
            boolean hovered = mouseX >= x + 2 && mouseX < x + WIDTH - 2 && mouseY >= ry && mouseY < ry + ROW_H;
            if (active || hovered) {
                gfx.fill(x + 2, ry, x + WIDTH - 2, ry + ROW_H, active ? Theme.BTN_ACTIVE : Theme.TILE_HOVER);
            }

            ItemFluidIconRenderer.renderMachineIcon(gfx, c.machineId(), c.tier(), x + 6, ry + 3, 16);

            String tierName = Theme.gtTierName(c.tier());
            int tierW = 28;
            CardPaint.drawTierChip(gfx, font, x + WIDTH - tierW - 6, ry + 4, tierW, 14, tierName, c.tier(), true);

            String tag = c.multiblock() ? ("MB ×" + c.parallelLimit()) : "SB";
            int tagW = font.width(tag);
            gfx.drawString(font, tag, x + WIDTH - tierW - tagW - 11, ry + 7, Theme.TEXT_MUTED, false);

            int nameMaxW = Math.max(40, WIDTH - tierW - tagW - 44);
            String name = font.plainSubstrByWidth(c.displayName(), nameMaxW);
            int nameColor = c.tier() < minTier ? Theme.RED_INK : (active ? Theme.GOLD : Theme.TEXT_PRIMARY);
            gfx.drawString(font, name, x + 26, ry + 7, nameColor, false);
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY) {
        if (!contains(mouseX, mouseY)) {
            return false;
        }
        int visible = Math.min(MAX_ROWS, choices.size());
        for (int i = 0; i < visible; i++) {
            int idx = scrollOffset + i;
            if (idx >= choices.size()) {
                break;
            }
            int ry = y + HEADER_H + 2 + i * ROW_H;
            if (mouseY >= ry && mouseY < ry + ROW_H) {
                onSelect.accept(choices.get(idx));
                return true;
            }
        }
        return true;
    }

    public boolean mouseScrolled(double delta) {
        int maxScroll = Math.max(0, choices.size() - MAX_ROWS);
        if (maxScroll <= 0) {
            return false;
        }
        scrollOffset = (int) Math.max(0, Math.min(maxScroll, scrollOffset - Math.signum(delta)));
        return true;
    }
}
