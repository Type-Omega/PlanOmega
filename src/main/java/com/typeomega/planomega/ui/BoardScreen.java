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

    private final ResourcePanel resourcePanel = new ResourcePanel();
    private final BoardOverlays overlays = new BoardOverlays();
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
        final UUID replaceId = overlays.recipeBrowser.replaceNodeId();
        if (replaceId != null) {
            session.replaceRecipe(replaceId, ref);
            return;
        }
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
                if (PlannerSettings.zoomedOutLod() && zoom <= PlannerSettings.lodThreshold()) {
                    CardPaint.drawLod(cm, cl, sel, hov, n.x, n.y);
                } else {
                    CardPaint.draw(cm, cl, session.rateUnit(), sel, hov, session.isUnset(n.id), inlineEditor, n.x, n.y);
                }
            }

            pose.popPose();
            GuiDraw.disableScissor();

            // 3. Chrome (z = 400): TopBar, OverviewRail, ResourcePanel, NoticeBar, CanvasToolbar, Minimap
            pose.pushPose();
            pose.translate(0, 0, 400);
            topBar.draw(session, overlays.planTabMenu, overlays.plansModal, overlays.shareModal, overlays.settingsModal, width, mouseX, mouseY);
            rail.draw(session, inlineEditor, TopBar.HEIGHT, height - TopBar.HEIGHT, mouseX, mouseY);
            resourcePanel.draw(width - resourcePanel.currentWidth(), TopBar.HEIGHT, height - TopBar.HEIGHT, mouseX, mouseY);
            noticeBar.draw(session, canvasX, canvasX + canvasW, height);
            canvasToolbar.draw(session, canvasX, canvasW, mouseX, mouseY,
                    () -> { overlays.machineDropdown.close(); overlays.recipeBrowser.close(); overlays.powerPicker.toggle(); },
                    session::arrange, this::fitView,
                    () -> { overlays.closeAllPopups(); overlays.recipeBrowser.openEmpty(); });
            resourcePanel.drawCanvasSearchBar(canvasX, canvasW, height, mouseX, mouseY);
            if (PlannerSettings.showMinimap()) minimap.draw(session, canvasX, canvasY, canvasW, canvasH);
            pose.popPose();

            // 4. Dropdowns & Context Menus (z = 700)
            pose.pushPose();
            pose.translate(0, 0, 700);
            overlays.drawDropdowns(session, canvasX, canvasY, canvasW, canvasH, width, height,
                    zoom, panX, panY, mouseX, mouseY, session::arrange, this::fitView);
            pose.popPose();

            // 5. Modals (z = 1000)
            pose.pushPose();
            pose.translate(0, 0, 1000);
            overlays.drawModals(session, canvasX, canvasY, canvasW, canvasH, width, height,
                    mouseX, mouseY, this::addRecipeFromBrowser);
            pose.popPose();

            // 6. Tooltips (z = 1300)
            pose.pushPose();
            pose.translate(0, 0, 1300);
            overlays.drawTooltips(session, cardInteraction, resourcePanel, canvasX, canvasY, canvasW, canvasH,
                    width, height, zoom, panX, panY, mouseX, mouseY, draggingId,
                    forcedHoverNodeId, suppressAutoHover, hoveredNodeId);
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
        if (overlays.mouseClicked(session, mx, my, button)) return true;
        if (resourcePanel.mouseClicked(mx, my, button, (key, makes) -> {
            if (overlays.recipeBrowser.isOpen()) overlays.recipeBrowser.addFilterResource(key, makes);
            else if (makes) overlays.recipeBrowser.openProducers(key);
            else overlays.recipeBrowser.openConsumers(key);
        })) return true;
        if (overlays.recipeBrowser.isOpen()) return overlays.recipeBrowser.mouseClicked(mx, my, button);
        if (topBar.mouseClicked(mx, my, button)) return true;
        if (canvasToolbar.mouseClicked(mx, my)) return true;
        if (rail.mouseClicked(mx, my)) return true;
        if (PlannerSettings.showMinimap() && minimap.mouseClicked(session, mx, my)) return true;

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
                overlays.closeAllPopups();
                final float lx = wx - n.x;
                final float ly = wy - n.y;
                final var hh = ly < CardLayout.HEADER
                        ? cardInteraction.handleHeaderClick(session, overlays.cardSettings, overlays.cardActionMenu, n, lx, (int) mx, (int) my, button)
                        : CardInteraction.HeaderHit.NONE;
                if (hh == CardInteraction.HeaderHit.HANDLED) return true;
                if (hh != CardInteraction.HeaderHit.TITLE_PRESSED) {
                    if (cardInteraction.handleWellClick(session, inlineEditor, n, lx, ly, button)) return true;
                    if (cardInteraction.handlePortClick(session, inlineEditor, n, lx, ly, button, mx, my)) return true;
                    if (button == 1) {
                        overlays.cardActionMenu.open(n.id, (int) mx, (int) my);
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

        overlays.closeAllPopups();
        cardInteraction.clearWire();
        session.selected.clear();
        if (button == 1) {
            if (wireLayer.hoveredEdgeId() != null) {
                session.deleteEdge(wireLayer.hoveredEdgeId());
            } else {
                overlays.canvasContextMenu.open((int) mx, (int) my);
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
                    (key, out, nid, pid) -> overlays.recipeBrowser.openFromPort(key, out, nid, pid, !out));
            return true;
        }
        if (pendingMachineDropdownNodeId != null) {
            if (Math.hypot(mx - dragStartScreenX, my - dragStartScreenY) < 4.0) {
                overlays.machineDropdown.open(pendingMachineDropdownNodeId);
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
        if (overlays.mouseScrolled(delta)) return true;
        if (resourcePanel.mouseScrolled(mx, my, delta)) return true;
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
        if (resourcePanel.isSearchFocused()) return resourcePanel.keyPressed(keyCode, overlays.recipeBrowser::openWithQuery);
        if (overlays.keyPressed(session, keyCode)) return true;
        if (keyCode == GLFW.GLFW_KEY_R || keyCode == GLFW.GLFW_KEY_U) {
            final boolean isR = keyCode == GLFW.GLFW_KEY_R;
            final var hp = cardInteraction.hoveredPort();
            if (hp != null) {
                overlays.recipeBrowser.openFromPort(hp.view().key(), hp.output(), hp.nodeId(), hp.portIndex(), isR);
                return true;
            }
            final String rk = rail.hoveredResourceKey() != null ? rail.hoveredResourceKey() : resourcePanel.hoveredResourceKey();
            if (rk != null) {
                if (isR) overlays.recipeBrowser.openProducers(rk);
                else overlays.recipeBrowser.openConsumers(rk);
                return true;
            }
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && cardInteraction.isWiring()) {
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
        if (overlays.charTyped(codePoint)) return true;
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
            overlays.machineDropdown.open(nodes.iterator().next().id);
        }
    }

    public void hoverFirstNode() {
        final var nodes = session.graph().getNodes();
        if (!nodes.isEmpty()) {
            overlays.machineDropdown.close();
            forcedHoverNodeId = nodes.iterator().next().id;
        }
    }
}
