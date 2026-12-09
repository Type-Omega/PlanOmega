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
import com.typeomega.planomega.ui.card.CardLayout;
import com.typeomega.planomega.ui.card.CardModel;
import com.typeomega.planomega.ui.card.CardPaint;
import com.typeomega.planomega.ui.drawer.DrawerModel;
import com.typeomega.planomega.ui.drawer.DrawerPaint;
import com.typeomega.planomega.ui.mui.GuiDraw;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.util.Lang;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Main GTNH Planner-style board screen: dark charcoal canvas with dot grid, top bar, left overview rail,
 * recipe cards, drawers, orthogonal wires, Arrange/Fit/Non-recipe buttons, machine dropdown, and hover popup.
 */
public final class BoardScreen extends Screen {

    private final BoardSession session;
    private final TopBar topBar = new TopBar();
    private final OverviewRail rail = new OverviewRail();
    private final NoticeBar noticeBar = new NoticeBar();
    private final WireLayer wireLayer = new WireLayer();

    private boolean panning;
    @Nullable
    private UUID draggingId;
    private double dragStartWorldX, dragStartWorldY;
    private int dragOrigX, dragOrigY;

    private final MachineDropdown machineDropdown = new MachineDropdown();
    private final PowerPicker powerPicker = new PowerPicker();
    private final RecipePicker recipePicker = new RecipePicker();
    private final PlanTabMenu planTabMenu = new PlanTabMenu();
    private UUID forcedHoverNodeId;
    private boolean suppressAutoHover;
    private boolean pendingFitView;
    @Nullable
    private UUID hoveredNodeId;

    private record CanvasButton(int x, int y, int w, int h, String label, Runnable action) {
        boolean contains(final double mx, final double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<CanvasButton> canvasButtons = new ArrayList<>();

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

    private void addRecipeFromPicker(final RecipeRef ref) {
        final List<int[]> cards = new ArrayList<>();
        session.graph().nodes.values().forEach(n -> cards.add(new int[] { n.x, n.y }));
        final int[] at = NewNodeSpot.of(cards, 0);
        final Node created = session.addRecipe(ref, at[0], at[1]);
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
            final int canvasX = OverviewRail.WIDTH;
            final int canvasY = TopBar.HEIGHT;
            final int canvasW = Math.max(1, width - canvasX);
            final int canvasH = Math.max(1, height - canvasY);

            // 1. Dark charcoal canvas + dot grid
            Hyb.rect(canvasX, canvasY, canvasW, canvasH, Hyb.CANVAS);
            drawDotGrid(canvasX, canvasY, canvasW, canvasH);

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

            wireLayer.draw(session, draggingId != null);

            for (final Drawer d : g.getDrawers()) {
                final DrawerModel dm = session.drawerModel(d.getId());
                if (dm != null) {
                    final boolean sel = session.selected.contains(d.getId());
                    final boolean hov = worldMouseX >= d.getX()
                            && worldMouseX < d.getX() + DrawerPaint.W
                            && worldMouseY >= d.getY()
                            && worldMouseY < d.getY() + DrawerPaint.H;
                    DrawerPaint.draw(dm, session.rateUnit(), sel, hov, false);
                }
            }

            hoveredNodeId = null;
            for (final Node n : g.getNodes()) {
                final CardModel cm = session.cardModel(n.id);
                final CardLayout cl = session.cardLayout(n.id);
                if (cm == null || cl == null) continue;
                final boolean sel = session.selected.contains(n.id);
                final boolean hov = worldMouseX >= n.x
                        && worldMouseX < n.x + CardLayout.W
                        && worldMouseY >= n.y
                        && worldMouseY < n.y + cl.height;
                if (hov) hoveredNodeId = n.id;
                CardPaint.draw(cm, cl, session.rateUnit(), sel, hov, session.isUnset(n.id), n.x, n.y);
            }

            pose.popPose();
            GuiDraw.disableScissor();

            // 3. Chrome: TopBar, OverviewRail, NoticeBar, Canvas buttons (drawn above 3D item icons at z=400)
            pose.pushPose();
            pose.translate(0, 0, 400);
            topBar.draw(session, planTabMenu, width, mouseX, mouseY);
            rail.draw(session, TopBar.HEIGHT, height - TopBar.HEIGHT);
            noticeBar.draw(session, canvasX, width, height);
            drawCanvasButtons(mouseX, mouseY);

            // 4. Machine dropdown, Power picker, Recipe picker, or Plan tab menu (if open)
            machineDropdown.draw(session, canvasX, canvasY, canvasW, canvasH, zoom, panX, panY, mouseX, mouseY);
            powerPicker.draw(session, canvasX, canvasW, mouseX, mouseY);
            recipePicker.draw(canvasX, canvasY, canvasW, canvasH, mouseX, mouseY);
            planTabMenu.draw(session, width, height, mouseX, mouseY);

            // 5. Hover detail popup drawn in screen space (never breaks card row layout)
            final UUID effectiveHover = forcedHoverNodeId != null
                    ? forcedHoverNodeId
                    : (suppressAutoHover ? null : hoveredNodeId);
            if (effectiveHover != null && draggingId == null && !machineDropdown.isOpen() && !recipePicker.isOpen()) {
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
            pose.popPose();
        } finally {
            GuiDraw.end();
        }
    }

    private void drawDotGrid(final int cx, final int cy, final int cw, final int ch) {
        final Graph g = session.graph();
        final float zoom = Math.max(0.25f, Math.min(2.0f, g.getZoom()));
        final float step = 20f * zoom;
        if (step < 6f) return;
        final float ox = ((cx + cw / 2f + g.getPanX()) % step + step) % step;
        final float oy = ((cy + ch / 2f + g.getPanY()) % step + step) % step;
        Hyb.beginBatch();
        for (float x = cx + ox; x < cx + cw; x += step) {
            for (float y = cy + oy; y < cy + ch; y += step) {
                Hyb.rect(x, y, 1, 1, Hyb.CANVAS_DOT);
            }
        }
        Hyb.endBatch();
    }

    private void drawCanvasButtons(final int mx, final int my) {
        canvasButtons.clear();
        final String[] labels = {
            Lang.tr("planomega.toolbar.add_recipe"),
            Lang.tr("planomega.btn.arrange"),
            Lang.tr("planomega.btn.fit"),
            Lang.tr("planomega.btn.non_recipe")
        };
        final Runnable[] actions = {
            () -> {
                machineDropdown.close();
                powerPicker.close();
                recipePicker.open();
            },
            session::arrange,
            this::fitView,
            () -> {
                machineDropdown.close();
                recipePicker.close();
                powerPicker.toggle();
            }
        };
        int bx = width - 10;
        final int by = TopBar.HEIGHT + 8;
        final int bh = 18;
        for (int i = labels.length - 1; i >= 0; i--) {
            final int bw = Hyb.width(labels[i]) + 12;
            bx -= bw;
            final boolean hov = mx >= bx && mx < bx + bw && my >= by && my < by + bh;
            Hyb.bevel(bx, by, bw, bh, hov ? Hyb.KEY_HOVER : Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
            Hyb.text(labels[i], bx + 6, by + 5, Hyb.INK);
            canvasButtons.add(new CanvasButton(bx, by, bw, bh, labels[i], actions[i]));
            bx -= 4;
        }
    }

    public void fitView() {
        if (width <= OverviewRail.WIDTH + 40 || height <= TopBar.HEIGHT + 40) {
            pendingFitView = true;
            return;
        }
        final Graph g = session.graph();
        if (g.nodes.isEmpty() && g.drawers.isEmpty()) {
            g.setPanX(0);
            g.setPanY(0);
            g.setZoom(1f);
            return;
        }
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
        for (final Node n : g.getNodes()) {
            final CardLayout l = session.cardLayout(n.id);
            minX = Math.min(minX, n.x);
            minY = Math.min(minY, n.y);
            maxX = Math.max(maxX, n.x + CardLayout.W);
            maxY = Math.max(maxY, n.y + (l != null ? l.height : CardLayout.PICTURE_MIN));
        }
        for (final Drawer d : g.getDrawers()) {
            minX = Math.min(minX, d.getX());
            minY = Math.min(minY, d.getY());
            maxX = Math.max(maxX, d.getX() + DrawerPaint.W);
            maxY = Math.max(maxY, d.getY() + DrawerPaint.H);
        }
        final float cw = Math.max(100, width - OverviewRail.WIDTH - 40);
        final float ch = Math.max(100, height - TopBar.HEIGHT - 40);
        final float rawZoom = Math.min(cw / Math.max(1, maxX - minX), ch / Math.max(1, maxY - minY));
        final float zoom = Math.max(0.35f, Math.min(1.25f, rawZoom));
        g.setZoom(zoom);
        g.setPanX(-((minX + maxX) / 2f) * zoom);
        g.setPanY(-((minY + maxY) / 2f) * zoom);
    }

    @Override
    public boolean mouseClicked(final double mx, final double my, final int button) {
        if (planTabMenu.isOpen() && planTabMenu.mouseClicked(session, mx, my)) return true;
        if (recipePicker.isOpen()) {
            return recipePicker.mouseClicked(mx, my, button, this::addRecipeFromPicker);
        }
        if (powerPicker.mouseClicked(mx, my)) return true;
        if (machineDropdown.mouseClicked(mx, my)) return true;
        if (topBar.mouseClicked(mx, my, button)) return true;
        for (final CanvasButton cb : canvasButtons) {
            if (cb.contains(mx, my)) {
                cb.action().run();
                return true;
            }
        }
        if (mx < OverviewRail.WIDTH) return true;

        final Graph g = session.graph();
        final float zoom = Math.max(0.25f, Math.min(2.0f, g.getZoom()));
        final float wx = (float) ((mx - (OverviewRail.WIDTH + (width - OverviewRail.WIDTH) / 2f + g.getPanX())) / zoom);
        final float wy = (float) ((my - (TopBar.HEIGHT + (height - TopBar.HEIGHT) / 2f + g.getPanY())) / zoom);

        if (button == 2) {
            panning = true;
            return true;
        }

        // Check card header/body hits
        for (final Node n : g.getNodes()) {
            final CardLayout cl = session.cardLayout(n.id);
            if (cl == null) continue;
            if (wx >= n.x && wx < n.x + CardLayout.W && wy >= n.y && wy < n.y + cl.height) {
                machineDropdown.close();
                final float lx = wx - n.x;
                final float ly = wy - n.y;
                if (ly < CardLayout.HEADER) {
                    if (lx >= 24 && lx < 42) {
                        session.togglePin(n.id);
                        return true;
                    }
                    if (lx >= 62 && lx < 220) {
                        machineDropdown.open(n.id);
                        return true;
                    }
                    if (lx >= CardLayout.W - 44) {
                        session.stepTier(n.id, button == 1 ? -1 : 1);
                        return true;
                    }
                }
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
        session.selected.clear();
        panning = true;
        return true;
    }

    @Override
    public boolean mouseDragged(
            final double mx, final double my, final int button, final double dragX, final double dragY) {
        final Graph g = session.graph();
        if (panning) {
            g.setPanX((float) (g.getPanX() + dragX));
            g.setPanY((float) (g.getPanY() + dragY));
            return true;
        }
        if (draggingId != null) {
            final float zoom = Math.max(0.25f, Math.min(2.0f, g.getZoom()));
            final float wx = (float) ((mx - (OverviewRail.WIDTH + (width - OverviewRail.WIDTH) / 2f + g.getPanX())) / zoom);
            final float wy = (float) ((my - (TopBar.HEIGHT + (height - TopBar.HEIGHT) / 2f + g.getPanY())) / zoom);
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
        panning = false;
        draggingId = null;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(final double mx, final double my, final double delta) {
        if (recipePicker.isOpen()) return recipePicker.mouseScrolled(delta);
        if (rail.mouseScrolled(mx, my, delta, height - TopBar.HEIGHT)) return true;
        final Graph g = session.graph();
        final float next = Math.max(0.25f, Math.min(2.0f, g.getZoom() * (delta > 0 ? 1.1f : 0.9f)));
        g.setZoom(next);
        return true;
    }

    @Override
    public boolean keyPressed(final int keyCode, final int scanCode, final int modifiers) {
        if (planTabMenu.isOpen()) {
            return planTabMenu.keyPressed(session, keyCode);
        }
        if (recipePicker.isOpen()) {
            return recipePicker.keyPressed(keyCode, this::addRecipeFromPicker);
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
        if (planTabMenu.isRenaming()) {
            return planTabMenu.charTyped(codePoint);
        }
        if (recipePicker.isOpen()) {
            return recipePicker.charTyped(codePoint);
        }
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
