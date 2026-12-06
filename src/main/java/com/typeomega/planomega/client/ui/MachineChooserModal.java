package com.typeomega.planomega.client.ui;

import com.typeomega.planomega.model.RecipeNode;
import com.typeomega.planomega.model.VoltageTier;
import com.typeomega.planomega.recipe.MachineCatalog.MachineChoice;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Consumer;

/**
 * Compact modal for selecting which machine (single-block tier or multiblock controller)
 * executes a recipe when a recipe type supports multiple machines.
 */
public final class MachineChooserModal extends PlannerModal {

    private static final int ROW_HEIGHT = 28;
    private static final int VISIBLE_ROWS = 6;
    private static final int LIST_TOP = 38;
    private static final int SCROLLBAR_WIDTH = 6;

    private final String recipeTitle;
    private final int minTier;
    private final List<MachineChoice> choices;
    private final Consumer<MachineChoice> onSelect;

    private int scrollOffset = 0;
    private int selectedIndex = 0;
    private int modalX;
    private int modalY;

    public MachineChooserModal(
            String recipeTitle,
            int minTier,
            List<MachineChoice> choices,
            Consumer<MachineChoice> onSelect
    ) {
        super(360, 236);
        this.recipeTitle = recipeTitle;
        this.minTier = minTier;
        this.choices = List.copyOf(choices);
        this.onSelect = onSelect;
        for (int i = 0; i < this.choices.size(); i++) {
            if (this.choices.get(i).tier() >= minTier) {
                this.selectedIndex = i;
                break;
            }
        }
    }

    @Override
    public void init(Font font, int screenW, int screenH) {
        editBoxes.clear();
        buttons.clear();
        int x = left(screenW);
        int y = top(screenH);
        this.modalX = x;
        this.modalY = y;
        buttons.add(new ModalButton(x + width - 66, y + height - 24, 54, 16,
                Component.translatable("planomega.modal.cancel").getString(),
                Theme.BTN_BORDER, this::close));
    }

    @Override
    protected void renderContents(GuiGraphics gfx, Font font, int x, int y, int mouseX, int mouseY, float partialTick) {
        gfx.drawString(font, Component.translatable("planomega.machine_chooser.title"), x + 12, y + 9, Theme.ACCENT_TEAL, false);
        String sub = font.plainSubstrByWidth(recipeTitle, width - 24);
        gfx.drawString(font, sub, x + 12, y + 21, Theme.TEXT_SECONDARY, false);

        int listTop = y + LIST_TOP;
        int listW = width - 24 - SCROLLBAR_WIDTH - 4;
        int rx = x + 12;

        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int idx = scrollOffset + row;
            if (idx >= choices.size()) {
                break;
            }
            MachineChoice c = choices.get(idx);
            int ry = listTop + row * ROW_HEIGHT;
            boolean hovered = mouseX >= rx && mouseX <= rx + listW && mouseY >= ry && mouseY < ry + ROW_HEIGHT - 2;
            boolean selected = idx == selectedIndex;

            int bg = selected ? Theme.BTN_HOVER : (hovered ? Theme.BTN_HOVER : Theme.BTN_BG);
            int border = selected ? Theme.ACCENT_TEAL : (hovered ? Theme.TEXT_SECONDARY : Theme.BTN_BORDER);
            gfx.fill(rx, ry, rx + listW, ry + ROW_HEIGHT - 2, bg);
            drawOutline(gfx, rx, ry, listW, ROW_HEIGHT - 2, border);

            ItemFluidIconRenderer.renderMachineIcon(gfx, c.machineId(), c.tier(), rx + 5, ry + 5, 16);

            VoltageTier vt = VoltageTier.byIndex(c.tier());
            String tierName = vt.shortName();
            int tierW = font.width(tierName) + 8;
            int tx = rx + listW - tierW - 6;
            gfx.fill(tx, ry + 6, tx + tierW, ry + 20, Theme.withAlpha(vt.badgeColor(), 0x38));
            drawOutline(gfx, tx, ry + 6, tierW, 14, vt.badgeColor());
            gfx.drawString(font, tierName, tx + 4, ry + 9, vt.badgeColor(), false);

            int nameMaxW = Math.max(40, tx - (rx + 28));
            String name = font.plainSubstrByWidth(c.displayName(), nameMaxW);
            int nameColor = c.tier() < minTier ? 0xFFFCA5A5 : Theme.TEXT_PRIMARY;
            gfx.drawString(font, name, rx + 26, ry + 4, nameColor, false);

            String tag = c.multiblock()
                    ? Component.translatable("planomega.machine_chooser.multiblock", c.parallelLimit()).getString()
                    : Component.translatable("planomega.machine_chooser.singleblock").getString();
            if (c.tier() < minTier) {
                tag += " • " + Component.translatable("planomega.machine_chooser.under_tier").getString();
            }
            gfx.drawString(font, font.plainSubstrByWidth(tag, nameMaxW), rx + 26, ry + 15,
                    c.tier() < minTier ? 0xFFEF4444 : Theme.TEXT_MUTED, false);
        }

        renderScrollbar(gfx, x + width - 12 - SCROLLBAR_WIDTH, listTop);
        gfx.drawString(font, Component.translatable("planomega.modal.recipe.nav_hint"),
                x + 12, y + height - 20, Theme.TEXT_MUTED, false);
    }

    private void renderScrollbar(GuiGraphics gfx, int trackX, int trackY) {
        int trackH = VISIBLE_ROWS * ROW_HEIGHT - 2;
        gfx.fill(trackX, trackY, trackX + SCROLLBAR_WIDTH, trackY + trackH, Theme.BTN_BG);
        drawOutline(gfx, trackX, trackY, SCROLLBAR_WIDTH, trackH, Theme.BTN_BORDER);
        if (choices.size() <= VISIBLE_ROWS) {
            return;
        }
        int maxScroll = choices.size() - VISIBLE_ROWS;
        int thumbH = Math.max(16, (int) ((double) VISIBLE_ROWS / choices.size() * trackH));
        int thumbY = trackY + (int) ((double) scrollOffset / maxScroll * (trackH - thumbH));
        gfx.fill(trackX + 1, thumbY, trackX + SCROLLBAR_WIDTH - 1, thumbY + thumbH, Theme.ACCENT_TEAL);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button, int screenW, int screenH) {
        if (super.mouseClicked(mouseX, mouseY, button, screenW, screenH)) {
            return true;
        }
        if (button != 0) {
            return false;
        }
        int listTop = modalY + LIST_TOP;
        int listW = width - 24 - SCROLLBAR_WIDTH - 4;
        int rx = modalX + 12;
        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int idx = scrollOffset + row;
            if (idx >= choices.size()) {
                break;
            }
            int ry = listTop + row * ROW_HEIGHT;
            if (mouseX >= rx && mouseX <= rx + listW && mouseY >= ry && mouseY < ry + ROW_HEIGHT - 2) {
                selectedIndex = idx;
                confirmSelection();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double delta) {
        if (choices.size() > VISIBLE_ROWS) {
            int maxScroll = choices.size() - VISIBLE_ROWS;
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) Math.signum(delta)));
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_DOWN && !choices.isEmpty()) {
            selectedIndex = Math.min(choices.size() - 1, selectedIndex + 1);
            ensureVisible();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_UP && !choices.isEmpty()) {
            selectedIndex = Math.max(0, selectedIndex - 1);
            ensureVisible();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            confirmSelection();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void ensureVisible() {
        if (selectedIndex < scrollOffset) {
            scrollOffset = selectedIndex;
        } else if (selectedIndex >= scrollOffset + VISIBLE_ROWS) {
            scrollOffset = selectedIndex - VISIBLE_ROWS + 1;
        }
    }

    private void confirmSelection() {
        if (selectedIndex >= 0 && selectedIndex < choices.size()) {
            MachineChoice chosen = choices.get(selectedIndex);
            close();
            onSelect.accept(chosen);
        }
    }

    /**
     * Applies a {@link MachineChoice} to a {@link RecipeNode}, updating its machineId, tier,
     * parallelLimit, and perfectOverclock flag.
     */
    public static RecipeNode applyMachineChoice(RecipeNode node, MachineChoice choice) {
        int newTier = Math.max(node.tier(), choice.tier());
        int newParallelLimit = Math.max(node.parallelLimit(), choice.parallelLimit());
        boolean newPerfectOc = node.perfectOverclock() || choice.perfectOverclock();
        return new RecipeNode(
                node.id(), node.x(), node.y(), node.width(), node.height(), node.groupId(),
                node.recipeId(), node.recipeTypeId(), choice.machineId(), node.title(),
                node.inputs(), node.outputs(), node.eut(), node.durationTicks(),
                newTier, node.circuit(), node.coilTemp(), node.cleanroom(),
                newPerfectOc, newParallelLimit, node.targetRate(), node.targetPortId(),
                node.lockedRate(), node.coilTier(), node.parallelCount()
        );
    }
}
