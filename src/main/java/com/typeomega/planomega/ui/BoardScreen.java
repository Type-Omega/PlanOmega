/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/BoardScreen.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.data.flowchart.Drawer;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.integration.PendingRecipeQueue;
import com.typeomega.planomega.layout.NewNodeSpot;
import com.typeomega.planomega.ui.canvas.WireLayer;
import com.typeomega.planomega.ui.card.CardFootPaint;
import com.typeomega.planomega.ui.card.CardLayout;
import com.typeomega.planomega.ui.card.CardModel;
import com.typeomega.planomega.ui.card.CardPaint;
import com.typeomega.planomega.ui.drawer.DrawerModel;
import com.typeomega.planomega.ui.drawer.DrawerPaint;
import com.typeomega.planomega.ui.mui.GuiDraw;
import com.typeomega.planomega.ui.theme.Hyb;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Main GTNH Planner-style board screen: dark charcoal canvas with dot grid, top bar,
 * collapsible left overview rail, floating canvas toolbars, minimap, recipe cards, and drawers.
 */
public final class BoardScreen extends Screen {

    private final BoardSession session;
    private final TopBar topBar = new TopBar();
    private final OverviewRail rail = new OverviewRail();
    private final NoticeBar noticeBar = new NoticeBar();
    private final WireLayer wireLayer = new WireLayer();
    private final CanvasToolbar canvasToolbar = new CanvasToolbar();
    private final BoardMinimap minimap = new BoardMinimap();

    private boolean panning;
    @Nullable
    private UUID draggingId;
    private double dragStartWorldX, dragStartWorldY;
    private int dragOrigX, dragOrigY;
    private double dragStartScreenX, dragStartScreenY;
    @Nullable
    private UUID pendingMachineDropdownNodeId;

    private final MachineDropdown machineDropdown = new MachineDropdown();
    private final PowerPicker powerPicker = new PowerPicker();
    private final ResourcePanel resourcePanel = new ResourcePanel();
    private final RecipeBrowserModal recipeBrowser = new RecipeBrowserModal();
    private final PlanTabMenu planTabMenu = new PlanTabMenu();
    private final PlansModal plansModal = new PlansModal();
    private final ShareModal shareModal = new ShareModal();
    private final CardActionMenu cardActionMenu = new CardActionMenu();
    private final CanvasContextMenu canvasContextMenu = new CanvasContextMenu();
    private final CardInteraction cardInteraction = new CardInteraction();
    private final CardInlineEditor inlineEditor = new CardInlineEditor();

    private UUID forcedHoverNodeId;
    private boolean suppressAutoHover;
    private boolean pendingFitView;
    @Nullable
    private UUID hoveredNodeId;

    public BoardScreen() {
        super(Component.translatable("planomega.screen.title"));
        this.session = new BoardSession();
    }

    public BoardSession session() {
        return session;
    }

    @Override
    public void tick() {
        super.tick();
        drainPendingRecipes();
        session.tick();
    }

    private void drainPendingRecipes() {
        final List<RecipeRef> pending = PendingRecipeQueue.drainAll();
        if (!pending.isEmpty()) {
            final List<int[]> cards = new ArrayList<>();
            session.graph().nodes.values().forEach(n -> cards.add(new int[] { n.x, n.y }));
            for (int i = 0; i < pending.size(); i++) {
                final int[] at = NewNodeSpot.of(cards, i);
                session.addRecipe(pending.get(i), at[0], at[1]);
            }
        }
    }

    private void addRecipeFromBrowser(
            final RecipeRef ref,
            @Nullable final UUID anchorNodeId,
            final int anchorPortIdx,
            final boolean anchorIsOutput) {
        final Node created;
        final Node anchor = anchorNodeId != null ? session.graph().nodes.get(anchorNodeId) : null;
        if (anchor != null) {
            final int nx = anchor.x + (anchorIsOutput ? CardLayout.W + 50 : -(CardLayout.W + 50));
            created = session.addRecipeAnchored(ref, nx, anchor.y, anchorNodeId, anchorPortIdx, anchorIsOutput);
        } else {
            final List<int[]> cards = new ArrayList<>();
            session.graph().nodes.values().forEach(n -> cards.add(new int[] { n.x, n.y }));
            final int[] at = NewNodeSpot.of(cards, 0);
            created = session.addRecipe(ref, at[0], at[1]);
        }
        session.selected.clear();
        session.selected.add(created.id);
    }

    @Override
    public void removed() {
        session.close();
        super.removed();
    }

    @Override
    protected void init() {
        super.init();
        drainPendingRecipes();
        if (pendingFitView) {
            pendingFitView = false;
            fitView();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick) {
        GuiDraw.begin(graphics);
        try {
            final int canvasX = rail.currentWidth();
            final int canvasY = TopBar.HEIGHT;
            final int canvasW = Math.max(1, width - canvasX - resourcePanel.currentWidth());
            final int canvasH = Math.max(1, height - canvasY);

            // 1. Dark charcoal canvas + dot grid
            Hyb.rect(canvasX, canvasY, canvasW, canvasH, Hyb.CANVAS);
            BoardViewport.drawDotGrid(session.graph(), canvasX, canvasY, canvasW, canvasH);

            // 2. World-space canvas (wires, drawers, cards)
            final Graph g = session.graph();
            final float zoom = Math.max(0.25f, Math.min(2.0f, g.getZoom()));
            final float panX = g.getPanX();
            final float panY = g.getPanY();

            GuiDraw.enableScissor(canvasX, canvasY, canvasW, canvasH);
            final PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.translate(canvasX + canvasW / 2f + panX, canvasY + canvasH / 2f + panY, 0);
            pose.scale(zoom, zoom, 1f);

            final float worldMouseX = (mouseX - (canvasX + canvasW / 2f + panX)) / zoom;
            final float worldMouseY = (mouseY - (canvasY + canvasH / 2f + panY)) / zoom;
            cardInteraction.updatePortHover(session, worldMouseX, worldMouseY);
            wireLayer.updateHover(worldMouseX, worldMouseY);

            wireLayer.draw(session, draggingId != null);
            cardInteraction.drawPendingWire(session, worldMouseX, worldMouseY);

            for (final Drawer d : g.getDrawers()) {
                final DrawerModel dm = session.drawerModel(d.getId());
                if (dm != null) {
                    final boolean sel = session.selected.contains(d.getId());
                    final boolean hov = worldMouseX >= d.getX() && worldMouseX < d.getX() + DrawerPaint.W
                            && worldMouseY >= d.getY() && worldMouseY < d.getY() + DrawerPaint.H;
                    DrawerPaint.draw(dm, session.rateUnit(), sel, hov, false);
                }
            }

            hoveredNodeId = null;
            for (final Node n : g.getNodes()) {
                final CardModel cm = session.cardModel(n.id);
                final CardLayout cl = session.cardLayout(n.id);
                if (cm == null || cl == null) continue;
                final boolean sel = session.selected.contains(n.id);
                final boolean hov = worldMouseX >= n.x && worldMouseX < n.x + CardLayout.W
                        && worldMouseY >= n.y && worldMouseY < n.y + cl.height;
                if (hov) hoveredNodeId = n.id;
                CardPaint.draw(cm, cl, session.rateUnit(), sel, hov, session.isUnset(n.id), inlineEditor, n.x, n.y);
            }

            pose.popPose();
            GuiDraw.disableScissor();

            // 3. Chrome (z = 400): TopBar, OverviewRail, ResourcePanel, NoticeBar, CanvasToolbar, Minimap
            pose.pushPose();
            pose.translate(0, 0, 400);
            topBar.draw(session, planTabMenu, plansModal, shareModal, width, mouseX, mouseY);
            rail.draw(session, inlineEditor, TopBar.HEIGHT, height - TopBar.HEIGHT, mouseX, mouseY);
            resourcePanel.draw(width - resourcePanel.currentWidth(), TopBar.HEIGHT, height - TopBar.HEIGHT, mouseX, mouseY);
            noticeBar.draw(session, canvasX, canvasX + canvasW, height);
            canvasToolbar.draw(session, canvasX, canvasW, mouseX, mouseY,
                    () -> { machineDropdown.close(); recipeBrowser.close(); powerPicker.toggle(); },
                    session::arrange, this::fitView,
                    () -> { machineDropdown.close(); powerPicker.close(); recipeBrowser.openEmpty(); });
            resourcePanel.drawCanvasSearchBar(canvasX, canvasW, height, mouseX, mouseY);
            minimap.draw(session, canvasX, canvasY, canvasW, canvasH);
            pose.popPose();

            // 4. Dropdowns & Context Menus (z = 700)
            pose.pushPose();
            pose.translate(0, 0, 700);
            machineDropdown.draw(session, canvasX, canvasY, canvasW, canvasH, zoom, panX, panY, mouseX, mouseY);
            powerPicker.draw(session, canvasX, canvasW, mouseX, mouseY);
            planTabMenu.draw(session, width, height, mouseX, mouseY);
            cardActionMenu.draw(session, canvasX, canvasY, canvasW, canvasH, mouseX, mouseY);
            canvasContextMenu.draw(canvasX, canvasY, canvasW, canvasH, mouseX, mouseY,
                    recipeBrowser::openEmpty, session::arrange, this::fitView);
            pose.popPose();

            // 5. Modals (z = 1000)
            pose.pushPose();
            pose.translate(0, 0, 1000);
            recipeBrowser.draw(canvasX, canvasY, canvasW, canvasH, mouseX, mouseY, this::addRecipeFromBrowser);
            plansModal.draw(session, width, height, mouseX, mouseY);
            shareModal.draw(session, width, height, mouseX, mouseY);
            pose.popPose();

            // 6. Tooltips (z = 1300)
            pose.pushPose();
            pose.translate(0, 0, 1300);
            final boolean modalOpen = machineDropdown.isOpen() || recipeBrowser.isOpen()
                    || cardActionMenu.isOpen() || plansModal.isOpen() || shareModal.isOpen();
            final var hoveredPort = cardInteraction.hoveredPort();
            if (hoveredPort != null && draggingId == null && !modalOpen) {
                final int px = Math.max(canvasX + 4, Math.min(width - 210, mouseX + 12));
                final int py = Math.max(canvasY + 4, Math.min(height - 96, mouseY + 12));
                CardFootPaint.drawPortTooltip(hoveredPort.view(), session.rateUnit(), px, py);
            } else if (!modalOpen && draggingId == null) {
                final UUID effectiveHover = forcedHoverNodeId != null
                        ? forcedHoverNodeId
                        : (suppressAutoHover ? null : hoveredNodeId);
                if (effectiveHover != null) {
                    final CardModel cm = session.cardModel(effectiveHover);
                    final Node hn = session.graph().nodes.get(effectiveHover);
                    if (cm != null) {
                        int px = mouseX + 12;
                        int py = mouseY + 12;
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
            resourcePanel.drawTooltip(mouseX, mouseY, width, height);
            pose.popPose();
        } finally {
            GuiDraw.end();
        }
    }

    public void fitView() {
        if (width <= rail.currentWidth() + resourcePanel.currentWidth() + 40 || height <= TopBar.HEIGHT + 40) {
            pendingFitView = true;
            return;
        }
        BoardViewport.fitView(session, width, height, rail.currentWidth(), resourcePanel.currentWidth());
    }

    @Override
    public boolean mouseClicked(final double mx, final double my, final int button) {
        if (inlineEditor.isEditing()) inlineEditor.commit(session);
        if (plansModal.isOpen()) return plansModal.mouseClicked(mx, my);
        if (shareModal.isOpen()) return shareModal.mouseClicked(session, mx, my);
        if (planTabMenu.isOpen() && planTabMenu.mouseClicked(session, mx, my)) return true;
        if (cardActionMenu.mouseClicked(mx, my)) return true;
        if (canvasContextMenu.mouseClicked(mx, my)) return true;
        if (resourcePanel.mouseClicked(mx, my, button, (key, makes) -> {
            if (recipeBrowser.isOpen()) recipeBrowser.addFilterResource(key, makes);
            else if (makes) recipeBrowser.openProducers(key);
            else recipeBrowser.openConsumers(key);
        })) return true;
        if (recipeBrowser.isOpen()) return recipeBrowser.mouseClicked(mx, my, button);
        if (powerPicker.mouseClicked(mx, my)) return true;
        if (machineDropdown.mouseClicked(mx, my)) return true;
        if (topBar.mouseClicked(mx, my, button)) return true;
        if (canvasToolbar.mouseClicked(mx, my)) return true;
        if (rail.mouseClicked(mx, my)) return true;
        if (minimap.mouseClicked(session, mx, my)) return true;

        final int canvasX = rail.currentWidth();
        final int canvasW = Math.max(1, width - canvasX - resourcePanel.currentWidth());
        final int canvasH = Math.max(1, height - TopBar.HEIGHT);
        final Graph g = session.graph();
        final float zoom = Math.max(0.25f, Math.min(2.0f, g.getZoom()));
        final float wx = (float) ((mx - (canvasX + canvasW / 2f + g.getPanX())) / zoom);
        final float wy = (float) ((my - (TopBar.HEIGHT + canvasH / 2f + g.getPanY())) / zoom);

        if (button == 2) {
            panning = true;
            return true;
        }

        for (final Node n : g.getNodes()) {
            final CardLayout cl = session.cardLayout(n.id);
            if (cl == null) continue;
            if (wx >= n.x && wx < n.x + CardLayout.W && wy >= n.y && wy < n.y + cl.height) {
                machineDropdown.close();
                cardActionMenu.close();
                canvasContextMenu.close();
                final float lx = wx - n.x;
                final float ly = wy - n.y;
                final var hh = ly < CardLayout.HEADER
                        ? cardInteraction.handleHeaderClick(session, machineDropdown, cardActionMenu, n, lx, (int) mx, (int) my, button)
                        : CardInteraction.HeaderHit.NONE;
                if (hh == CardInteraction.HeaderHit.HANDLED) return true;
                if (hh != CardInteraction.HeaderHit.TITLE_PRESSED) {
                    if (cardInteraction.handleWellClick(session, inlineEditor, n, lx, ly, button)) return true;
                    if (cardInteraction.handlePortClick(session, inlineEditor, n, lx, ly, button, mx, my)) return true;
                    if (button == 1) {
                        cardActionMenu.open(n.id, (int) mx, (int) my);
                        return true;
                    }
                }
                pendingMachineDropdownNodeId = hh == CardInteraction.HeaderHit.TITLE_PRESSED ? n.id : null;
                dragStartScreenX = mx;
                dragStartScreenY = my;
                cardInteraction.clearWire();
                session.selected.clear();
                session.selected.add(n.id);
                draggingId = n.id;
                dragStartWorldX = wx;
                dragStartWorldY = wy;
                dragOrigX = n.x;
                dragOrigY = n.y;
                return true;
            }
        }

        for (final Drawer d : g.getDrawers()) {
            if (wx >= d.getX() && wx < d.getX() + DrawerPaint.W && wy >= d.getY() && wy < d.getY() + DrawerPaint.H) {
                session.selected.clear();
                session.selected.add(d.getId());
                draggingId = d.getId();
                dragStartWorldX = wx;
                dragStartWorldY = wy;
                dragOrigX = d.getX();
                dragOrigY = d.getY();
                return true;
            }
        }

        machineDropdown.close();
        cardActionMenu.close();
        canvasContextMenu.close();
        cardInteraction.clearWire();
        session.selected.clear();
        if (button == 1) {
            if (wireLayer.hoveredEdgeId() != null) {
                session.deleteEdge(wireLayer.hoveredEdgeId());
            } else {
                canvasContextMenu.open((int) mx, (int) my);
            }
            return true;
        }
        panning = true;
        return true;
    }

    @Override
    public boolean mouseDragged(
            final double mx, final double my, final int button, final double dragX, final double dragY) {
        if (minimap.mouseDragged(session, mx, my)) return true;
        if (cardInteraction.hasPendingPortPress()) {
            cardInteraction.updatePortDrag(mx, my);
            return true;
        }
        final Graph g = session.graph();
        if (panning) {
            g.setPanX((float) (g.getPanX() + dragX));
            g.setPanY((float) (g.getPanY() + dragY));
            return true;
        }
        if (draggingId != null) {
            final int canvasX = rail.currentWidth();
            final int canvasW = Math.max(1, width - canvasX - resourcePanel.currentWidth());
            final int canvasH = Math.max(1, height - TopBar.HEIGHT);
            final float zoom = Math.max(0.25f, Math.min(2.0f, g.getZoom()));
            final float wx = (float) ((mx - (canvasX + canvasW / 2f + g.getPanX())) / zoom);
            final float wy = (float) ((my - (TopBar.HEIGHT + canvasH / 2f + g.getPanY())) / zoom);
            final int nx = Math.round(dragOrigX + (wx - (float) dragStartWorldX));
            final int ny = Math.round(dragOrigY + (wy - (float) dragStartWorldY));
            final Node n = g.nodes.get(draggingId);
            if (n != null) {
                n.x = nx;
                n.y = ny;
                g.touchLayout();
            }
            final Drawer d = g.drawers.get(draggingId);
            if (d != null) {
                d.setX(nx);
                d.setY(ny);
                g.touchLayout();
            }
            return true;
        }
        return super.mouseDragged(mx, my, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(final double mx, final double my, final int button) {
        minimap.stopDragging();
        if (cardInteraction.hasPendingPortPress()) {
            final int canvasX = rail.currentWidth();
            final int canvasW = Math.max(1, width - canvasX - resourcePanel.currentWidth());
            final int canvasH = Math.max(1, height - TopBar.HEIGHT);
            final Graph g = session.graph();
            final float zoom = Math.max(0.25f, Math.min(2.0f, g.getZoom()));
            final float wx = (float) ((mx - (canvasX + canvasW / 2f + g.getPanX())) / zoom);
            final float wy = (float) ((my - (TopBar.HEIGHT + canvasH / 2f + g.getPanY())) / zoom);
            cardInteraction.finishPortGesture(session, wx, wy,
                    (key, out, nid, pid) -> recipeBrowser.openFromPort(key, out, nid, pid, !out));
            return true;
        }
        if (pendingMachineDropdownNodeId != null) {
            if (Math.hypot(mx - dragStartScreenX, my - dragStartScreenY) < 4.0) {
                machineDropdown.open(pendingMachineDropdownNodeId);
            }
            pendingMachineDropdownNodeId = null;
        }
        if (draggingId != null) {
            final Graph g = session.graph();
            final Node n = g.nodes.get(draggingId);
            if (n != null) session.commitDragMove(draggingId, dragOrigX, dragOrigY, n.x, n.y);
            else {
                final Drawer d = g.drawers.get(draggingId);
                if (d != null) session.commitDragMove(draggingId, dragOrigX, dragOrigY, d.getX(), d.getY());
            }
        }
        panning = false;
        draggingId = null;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(final double mx, final double my, final double delta) {
        if (plansModal.isOpen()) return plansModal.mouseScrolled(delta);
        if (resourcePanel.mouseScrolled(mx, my, delta)) return true;
        if (recipeBrowser.isOpen()) return recipeBrowser.mouseScrolled(delta);
        if (rail.mouseScrolled(mx, my, delta, height - TopBar.HEIGHT)) return true;
        final Graph g = session.graph();
        final int canvasX = rail.currentWidth();
        final int canvasW = Math.max(1, width - canvasX - resourcePanel.currentWidth());
        if (mx >= canvasX && mx < canvasX + canvasW) {
            final int canvasH = Math.max(1, height - TopBar.HEIGHT);
            final float zoom = Math.max(0.25f, Math.min(2.0f, g.getZoom()));
            final float wx = (float) ((mx - (canvasX + canvasW / 2f + g.getPanX())) / zoom);
            final float wy = (float) ((my - (TopBar.HEIGHT + canvasH / 2f + g.getPanY())) / zoom);
            if (cardInteraction.handleWheel(session, wx, wy, delta)) return true;
        }
        g.setZoom(Math.max(0.25f, Math.min(2.0f, g.getZoom() * (delta > 0 ? 1.1f : 0.9f))));
        return true;
    }

    @Override
    public boolean keyPressed(final int keyCode, final int scanCode, final int modifiers) {
        if (inlineEditor.isEditing()) return inlineEditor.keyPressed(session, keyCode);
        if (rail.isFilterFocused()) return rail.keyPressed(keyCode);
        if (resourcePanel.isSearchFocused()) return resourcePanel.keyPressed(keyCode, recipeBrowser::openWithQuery);
        if (plansModal.isOpen()) return plansModal.keyPressed(keyCode);
        if (shareModal.isOpen()) return shareModal.keyPressed(keyCode);
        if (planTabMenu.isOpen()) return planTabMenu.keyPressed(session, keyCode);
        if (recipeBrowser.isOpen()) return recipeBrowser.keyPressed(keyCode);
        if (keyCode == GLFW.GLFW_KEY_R || keyCode == GLFW.GLFW_KEY_U) {
            final boolean isR = keyCode == GLFW.GLFW_KEY_R;
            final var hp = cardInteraction.hoveredPort();
            if (hp != null) {
                recipeBrowser.openFromPort(hp.view().key(), hp.output(), hp.nodeId(), hp.portIndex(), isR);
                return true;
            }
            final String rk = rail.hoveredResourceKey() != null ? rail.hoveredResourceKey() : resourcePanel.hoveredResourceKey();
            if (rk != null) {
                if (isR) recipeBrowser.openProducers(rk);
                else recipeBrowser.openConsumers(rk);
                return true;
            }
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE
                && (cardActionMenu.isOpen() || machineDropdown.isOpen() || powerPicker.isOpen() || cardInteraction.isWiring())) {
            cardActionMenu.close();
            machineDropdown.close();
            powerPicker.close();
            cardInteraction.clearWire();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            session.deleteSelected();
            return true;
        }
        if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0 && keyCode == GLFW.GLFW_KEY_Z) {
            session.undo();
            return true;
        }
        if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0 && keyCode == GLFW.GLFW_KEY_Y) {
            session.redo();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(final char codePoint, final int modifiers) {
        if (inlineEditor.isEditing()) return inlineEditor.charTyped(codePoint);
        if (rail.isFilterFocused()) return rail.charTyped(codePoint);
        if (resourcePanel.isSearchFocused()) return resourcePanel.charTyped(codePoint);
        if (planTabMenu.isRenaming()) return planTabMenu.charTyped(codePoint);
        if (recipeBrowser.isOpen()) return recipeBrowser.charTyped(codePoint);
        return super.charTyped(codePoint, modifiers);
    }

    public void setSuppressAutoHover(final boolean suppress) {
        this.suppressAutoHover = suppress;
    }

    @Override
    public void mouseMoved(final double mx, final double my) {
        suppressAutoHover = false;
        forcedHoverNodeId = null;
        super.mouseMoved(mx, my);
    }

    public void openDropdownForFirstNode() {
        final var nodes = session.graph().getNodes();
        if (!nodes.isEmpty()) {
            forcedHoverNodeId = null;
            machineDropdown.open(nodes.iterator().next().id);
        }
    }

    public void hoverFirstNode() {
        final var nodes = session.graph().getNodes();
        if (!nodes.isEmpty()) {
            machineDropdown.close();
            forcedHoverNodeId = nodes.iterator().next().id;
        }
    }
}
