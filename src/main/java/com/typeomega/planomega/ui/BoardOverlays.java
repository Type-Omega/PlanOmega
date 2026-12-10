package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.ui.card.CardFootPaint;
import com.typeomega.planomega.ui.card.CardLayout;
import com.typeomega.planomega.ui.card.CardModel;
import com.typeomega.planomega.ui.card.CardPaint;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Owns dropdowns, context menus, and modal dialogs for {@link BoardScreen}
 * so {@link BoardScreen} stays focused on canvas rendering and pointer routing.
 */
final class BoardOverlays {

    @FunctionalInterface
    interface AddRecipeCallback {
        void onAdd(RecipeRef ref, @Nullable UUID anchorNodeId, int anchorPortIdx, boolean anchorIsOutput);
    }

    final MachineDropdown machineDropdown = new MachineDropdown();
    final CardSettingsPopover cardSettings = new CardSettingsPopover();
    final PowerPicker powerPicker = new PowerPicker();
    final RecipeBrowserModal recipeBrowser = new RecipeBrowserModal();
    final PlanTabMenu planTabMenu = new PlanTabMenu();
    final PlansModal plansModal = new PlansModal();
    final ShareModal shareModal = new ShareModal();
    final SettingsModal settingsModal = new SettingsModal();
    final CardActionMenu cardActionMenu = new CardActionMenu();
    final CanvasContextMenu canvasContextMenu = new CanvasContextMenu();

    void drawDropdowns(
            final BoardSession session, final int cx, final int cy, final int cw, final int ch,
            final int width, final int height, final float zoom, final float panX, final float panY,
            final int mx, final int my, final Runnable onArrange, final Runnable onFit) {
        machineDropdown.draw(session, cx, cy, cw, ch, zoom, panX, panY, mx, my);
        cardSettings.draw(session, cx, cy, cw, ch, zoom, panX, panY, mx, my);
        powerPicker.draw(session, cx, cw, mx, my);
        planTabMenu.draw(session, width, height, mx, my);
        cardActionMenu.draw(session, cx, cy, cw, ch, mx, my, recipeBrowser::openForReplace);
        canvasContextMenu.draw(cx, cy, cw, ch, mx, my, recipeBrowser::openEmpty, onArrange, onFit);
    }

    void drawModals(
            final BoardSession session, final int cx, final int cy, final int cw, final int ch,
            final int width, final int height, final int mx, final int my, final AddRecipeCallback onAdd) {
        recipeBrowser.draw(cx, cy, cw, ch, mx, my, onAdd::onAdd);
        plansModal.draw(session, width, height, mx, my);
        shareModal.draw(session, width, height, mx, my);
        settingsModal.draw(width, height, mx, my);
    }

    void drawTooltips(
            final BoardSession session, final CardInteraction cardInteraction, final ResourcePanel resourcePanel,
            final int canvasX, final int canvasY, final int canvasW, final int canvasH,
            final int width, final int height, final float zoom, final float panX, final float panY,
            final int mx, final int my, @Nullable final UUID draggingId,
            @Nullable final UUID forcedHoverNodeId, final boolean suppressAutoHover, @Nullable final UUID hoveredNodeId) {
        final boolean modalOpen = anyModalOpen();
        final var hoveredPort = cardInteraction.hoveredPort();
        if (hoveredPort != null && draggingId == null && !modalOpen) {
            final int px = Math.max(canvasX + 4, Math.min(width - 210, mx + 12));
            final int py = Math.max(canvasY + 4, Math.min(height - 96, my + 12));
            CardFootPaint.drawPortTooltip(hoveredPort.view(), session.rateUnit(), px, py);
        } else if (!modalOpen && draggingId == null) {
            final UUID effectiveHover = forcedHoverNodeId != null
                    ? forcedHoverNodeId
                    : (suppressAutoHover ? null : hoveredNodeId);
            if (effectiveHover != null) {
                final CardModel cm = session.cardModel(effectiveHover);
                final Node hn = session.graph().nodes.get(effectiveHover);
                if (cm != null) {
                    int px = mx + 12;
                    int py = my + 12;
                    if (forcedHoverNodeId != null && hn != null) {
                        px = Math.round(canvasX + canvasW / 2f + panX + (hn.x + CardLayout.W + 8) * zoom);
                        py = Math.round(canvasY + canvasH / 2f + panY + hn.y * zoom);
                    }
                    px = Math.max(canvasX + 4, Math.min(width - 180, px));
                    py = Math.max(canvasY + 4, Math.min(height - 90, py));
                    CardPaint.drawHoverPopup(cm, px, py);
                }
            }
        }
        resourcePanel.drawTooltip(mx, my, width, height);
    }

    boolean anyModalOpen() {
        return machineDropdown.isOpen() || cardSettings.isOpen() || recipeBrowser.isOpen()
                || cardActionMenu.isOpen() || canvasContextMenu.isOpen()
                || plansModal.isOpen() || shareModal.isOpen() || settingsModal.isOpen();
    }

    boolean closeAnyOnEscape() {
        if (cardActionMenu.isOpen() || canvasContextMenu.isOpen() || machineDropdown.isOpen()
                || cardSettings.isOpen() || powerPicker.isOpen()) {
            closeAllPopups();
            return true;
        }
        return false;
    }

    void closeAllPopups() {
        machineDropdown.close();
        cardSettings.close();
        cardActionMenu.close();
        canvasContextMenu.close();
        powerPicker.close();
    }

    boolean mouseClicked(final BoardSession session, final double mx, final double my, final int button) {
        if (settingsModal.isOpen()) return settingsModal.mouseClicked(mx, my);
        if (plansModal.isOpen()) return plansModal.mouseClicked(mx, my);
        if (shareModal.isOpen()) return shareModal.mouseClicked(session, mx, my);
        if (planTabMenu.isOpen() && planTabMenu.mouseClicked(session, mx, my)) return true;
        if (cardActionMenu.mouseClicked(mx, my)) return true;
        if (canvasContextMenu.mouseClicked(mx, my)) return true;
        if (cardSettings.mouseClicked(mx, my)) return true;
        if (machineDropdown.mouseClicked(mx, my)) return true;
        if (powerPicker.mouseClicked(mx, my)) return true;
        return false;
    }

    boolean mouseScrolled(final double delta) {
        if (plansModal.isOpen()) return plansModal.mouseScrolled(delta);
        if (recipeBrowser.isOpen()) return recipeBrowser.mouseScrolled(delta);
        return false;
    }

    boolean keyPressed(final BoardSession session, final int keyCode) {
        if (settingsModal.isOpen()) return settingsModal.keyPressed(keyCode);
        if (plansModal.isOpen()) return plansModal.keyPressed(keyCode);
        if (shareModal.isOpen()) return shareModal.keyPressed(keyCode);
        if (planTabMenu.isOpen()) return planTabMenu.keyPressed(session, keyCode);
        if (recipeBrowser.isOpen()) return recipeBrowser.keyPressed(keyCode);
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) return closeAnyOnEscape();
        return false;
    }

    boolean charTyped(final char c) {
        if (planTabMenu.isRenaming()) return planTabMenu.charTyped(c);
        if (recipeBrowser.isOpen()) return recipeBrowser.charTyped(c);
        return false;
    }
}
