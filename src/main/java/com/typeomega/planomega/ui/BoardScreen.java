/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/BoardScreen.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.flowchart.Drawer;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.provider.GTCEuCoils;
import com.typeomega.planomega.data.provider.GTKeys;
import com.typeomega.planomega.integration.PendingRecipeQueue;
import com.typeomega.planomega.integration.gtna.GTNAIntegration;
import com.typeomega.planomega.integration.gtna.SteamMachineConfig;
import com.typeomega.planomega.power.PowerRegistry;
import com.typeomega.planomega.power.PowerSetting;
import com.typeomega.planomega.power.PowerSource;
import com.typeomega.planomega.power.game.PowerPorts;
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

    @Nullable
    private UUID dropdownNodeId;
    private boolean powerPickerOpen;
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

    private record DropdownHit(int x, int y, int w, int h, String label, boolean active, Runnable action) {
        boolean contains(final double mx, final double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<CanvasButton> canvasButtons = new ArrayList<>();
    private final List<DropdownHit> dropdownHits = new ArrayList<>();
    private final List<DropdownHit> powerPickerHits = new ArrayList<>();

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
        final List<RecipeRef> pending = PendingRecipeQueue.drainAll();
        if (!pending.isEmpty()) {
            final List<int[]> cards = new java.util.ArrayList<>();
            session.graph().nodes.values().forEach(n -> cards.add(new int[] { n.x, n.y }));
            for (int i = 0; i < pending.size(); i++) {
                final int[] at = com.typeomega.planomega.layout.NewNodeSpot.of(cards, i);
                session.addRecipe(pending.get(i), at[0], at[1]);
            }
        }
        session.tick();
    }

    @Override
    public void removed() {
        session.close();
        super.removed();
    }

    @Override
    protected void init() {
        super.init();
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
            topBar.draw(session, width, mouseX, mouseY);
            rail.draw(session, TopBar.HEIGHT, height - TopBar.HEIGHT);
            noticeBar.draw(session, canvasX, width, height);
            drawCanvasButtons(mouseX, mouseY);

            // 4. Machine dropdown or Power picker (if open)
            dropdownHits.clear();
            powerPickerHits.clear();
            if (dropdownNodeId != null) {
                drawMachineDropdown(canvasX, canvasY, canvasW, canvasH, zoom, panX, panY, mouseX, mouseY);
            }
            if (powerPickerOpen) {
                drawPowerPicker(canvasX, canvasY, canvasW, canvasH, mouseX, mouseY);
            }

            // 5. Hover detail popup drawn in screen space (never breaks card row layout)
            final UUID effectiveHover = forcedHoverNodeId != null
                    ? forcedHoverNodeId
                    : (suppressAutoHover ? null : hoveredNodeId);
            if (effectiveHover != null && draggingId == null && dropdownNodeId == null) {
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
            Lang.tr("planomega.btn.arrange"),
            Lang.tr("planomega.btn.fit"),
            Lang.tr("planomega.btn.non_recipe")
        };
        final Runnable[] actions = {
            session::arrange,
            this::fitView,
            () -> {
                dropdownNodeId = null;
                powerPickerOpen = !powerPickerOpen;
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

    private void drawMachineDropdown(
            final int cx,
            final int cy,
            final int cw,
            final int ch,
            final float zoom,
            final float panX,
            final float panY,
            final int mx,
            final int my) {
        final Node n = session.graph().nodes.get(dropdownNodeId);
        if (n == null) return;
        final List<DropdownEntry> entries = buildDropdownEntries(n);
        if (entries.isEmpty()) return;

        final int sx = Math.round(cx + cw / 2f + panX + (n.x + 62) * zoom);
        final int sy = Math.round(cy + ch / 2f + panY + (n.y + CardLayout.HEADER) * zoom);
        final int bw = 176;
        final int rowH = 15;
        final int bh = entries.size() * rowH + 6;
        final int clampedX = Math.max(cx + 4, Math.min(cx + cw - bw - 4, sx));
        final int clampedY = Math.max(cy + 4, Math.min(cy + ch - bh - 4, sy));
        Hyb.dropShadow(clampedX, clampedY, bw, bh);
        Hyb.bevel(clampedX, clampedY, bw, bh, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);

        for (int i = 0; i < entries.size(); i++) {
            final DropdownEntry e = entries.get(i);
            final int ry = clampedY + 3 + i * rowH;
            final boolean hov = mx >= clampedX + 2 && mx < clampedX + bw - 2 && my >= ry && my < ry + rowH;
            if (hov) {
                Hyb.rect(clampedX + 2, ry, bw - 4, rowH, Hyb.KEY_HOVER);
            }
            Hyb.text(Hyb.fit(e.label(), bw - 12), clampedX + 6, ry + 3, e.active() ? Hyb.GOLD : Hyb.INK);
            dropdownHits.add(new DropdownHit(clampedX + 2, ry, bw - 4, rowH, e.label(), e.active(), e.action()));
        }
    }

    private record DropdownEntry(String label, boolean active, Runnable action) {}

    private List<DropdownEntry> buildDropdownEntries(final Node n) {
        final List<DropdownEntry> entries = new ArrayList<>();
        if (n.isPower()) {
            final PowerSource src = PowerRegistry.get(n.powerSource);
            if (src != null) {
                for (final PowerSetting setting : src.settings()) {
                    if (setting instanceof final PowerSetting.Select sel && !sel.options().isEmpty()) {
                        final String cur = n.powerSettings.getOrDefault(sel.id(), sel.defaultKey());
                        for (final PowerSetting.Option opt : sel.options()) {
                            if (entries.size() >= 14) break;
                            entries.add(new DropdownEntry(
                                    sel.label() + ": " + opt.label(),
                                    opt.key().equals(cur),
                                    () -> {
                                        n.powerSettings.put(sel.id(), opt.key());
                                        PowerPorts.build(n);
                                        session.graph().touch();
                                    }));
                        }
                    } else if (setting instanceof final PowerSetting.Toggle tog) {
                        final boolean cur = Boolean.parseBoolean(
                                n.powerSettings.getOrDefault(tog.id(), String.valueOf(tog.defaultOn())));
                        entries.add(new DropdownEntry(
                                tog.label() + ": " + Lang.tr(cur ? "planomega.toggle.on" : "planomega.toggle.off"),
                                cur,
                                () -> {
                                    n.powerSettings.put(tog.id(), String.valueOf(!cur));
                                    PowerPorts.build(n);
                                    session.graph().touch();
                                }));
                    }
                }
            }
            return entries;
        }

        final boolean isMulti = n.machineConfig.getBoolean(Settings.GT_MULTIBLOCK.key());
        final int curParallels = n.machineConfig.getInt(Settings.PARALLELS.key());
        final int curHeat = n.machineConfig.getInt(Settings.MACHINE_HEAT.key());
        final int recipeHeat = (int) n.properties.getOrDefault(GTKeys.COIL_HEAT, 0);

        entries.add(new DropdownEntry(Lang.tr("planomega.machine.singleblock"), !isMulti && curParallels <= 1, () -> {
            n.machineConfig.settings.put(Settings.GT_MULTIBLOCK.key(), false);
            n.machineConfig.settings.put(Settings.PARALLELS.key(), 1);
            n.machineConfig.settings.put(Settings.SPEED.key(), 100);
            n.machineConfig.settings.put(Settings.MACHINE_HEAT.key(), 0);
            SteamMachineConfig.clear(n.machineConfig.settings);
            session.graph().touch();
        }));
        entries.add(new DropdownEntry(Lang.tr("planomega.machine.multiblock"), isMulti && curParallels <= 1 && curHeat == 0, () -> {
            n.machineConfig.settings.put(Settings.GT_MULTIBLOCK.key(), true);
            n.machineConfig.settings.put(Settings.PARALLELS.key(), 1);
            n.machineConfig.settings.put(Settings.SPEED.key(), 100);
            SteamMachineConfig.clear(n.machineConfig.settings);
            session.graph().touch();
        }));
        for (final int p : new int[] { 4, 16, 64, 256 }) {
            entries.add(new DropdownEntry(Lang.tr("planomega.machine.parallel", p), isMulti && curParallels == p, () -> {
                n.machineConfig.settings.put(Settings.GT_MULTIBLOCK.key(), true);
                n.machineConfig.settings.put(Settings.PARALLELS.key(), p);
                n.machineConfig.settings.put(Settings.SPEED.key(), 100);
                SteamMachineConfig.clear(n.machineConfig.settings);
                session.graph().touch();
            }));
        }
        final GTNAIntegration.SteamSpec steamSpec = GTNAIntegration.findSteamSpec(n.recipeTypeId);
        if (steamSpec != null) {
            final int curLevel = n.machineConfig.getInt(Settings.STEAM_LEVEL.key());
            for (final int casing : new int[] { GTNAIntegration.BRONZE, GTNAIntegration.STEEL }) {
                final GTNAIntegration.Level lv = steamSpec.level(casing);
                entries.add(new DropdownEntry(
                        Lang.tr(casing == GTNAIntegration.STEEL ? "planomega.machine.steam_steel"
                                : "planomega.machine.steam_bronze", lv.parallel()),
                        curLevel == casing,
                        () -> {
                            SteamMachineConfig.apply(n.machineConfig.settings, lv, casing);
                            session.graph().touch();
                        }));
            }
            if (curLevel > 0 && steamSpec.overclock()) {
                final int curOc = n.machineConfig.getInt(Settings.STEAM_OC.key());
                for (int oc = 0; oc <= 4; oc++) {
                    final int o = oc;
                    entries.add(new DropdownEntry(Lang.tr("planomega.machine.steam_overclock", oc), curOc == oc, () -> {
                        n.machineConfig.settings.put(Settings.STEAM_OC.key(), o);
                        session.graph().touch();
                    }));
                }
            }
        }
        if (recipeHeat > 0) {
            for (final GTCEuCoils.Coil coil : GTCEuCoils.ALL) {
                entries.add(new DropdownEntry(
                        coil.name() + " (" + coil.temperature() + "K)",
                        curHeat == coil.temperature(),
                        () -> {
                            n.machineConfig.settings.put(Settings.GT_MULTIBLOCK.key(), true);
                            n.machineConfig.settings.put(Settings.MACHINE_HEAT.key(), coil.temperature());
                            session.graph().touch();
                        }));
            }
        }
        return entries;
    }

    private void drawPowerPicker(
            final int cx, final int cy, final int cw, final int ch, final int mx, final int my) {
        final List<PowerSource> sources = PowerRegistry.all();
        final int bw = 220;
        final int rowH = 16;
        final int bh = sources.size() * rowH + 24;
        final int px = cx + cw - bw - 12;
        final int py = TopBar.HEIGHT + 30;
        Hyb.dropShadow(px, py, bw, bh);
        Hyb.bevel(px, py, bw, bh, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);
        Hyb.text(Lang.tr("planomega.btn.non_recipe"), px + 8, py + 6, Hyb.GOLD);
        for (int i = 0; i < sources.size(); i++) {
            final PowerSource src = sources.get(i);
            final int ry = py + 20 + i * rowH;
            final boolean hov = mx >= px + 4 && mx < px + bw - 4 && my >= ry && my < ry + rowH;
            if (hov) {
                Hyb.rect(px + 4, ry, bw - 8, rowH, Hyb.KEY_HOVER);
            }
            final String label = src.unlock() != null ? "[" + src.unlock() + "] " + src.name() : src.name();
            Hyb.text(Hyb.fit(label, bw - 14), px + 8, ry + 4, Hyb.INK);
            powerPickerHits.add(new DropdownHit(px + 4, ry, bw - 8, rowH, label, false, () -> {
                final Graph g = session.graph();
                final int wx = Math.round(-g.getPanX() / Math.max(0.25f, g.getZoom())) - CardLayout.W / 2;
                final int wy = Math.round(-g.getPanY() / Math.max(0.25f, g.getZoom())) - 60;
                final Node node = Node.power(src.id(), java.util.Map.of(), wx, wy);
                PowerPorts.build(node);
                g.addNode(node);
                g.touch();
            }));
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
        if (powerPickerOpen) {
            for (final DropdownHit hit : powerPickerHits) {
                if (hit.contains(mx, my)) {
                    hit.action().run();
                    powerPickerOpen = false;
                    return true;
                }
            }
            powerPickerOpen = false;
        }
        if (dropdownNodeId != null) {
            for (final DropdownHit hit : dropdownHits) {
                if (hit.contains(mx, my)) {
                    hit.action().run();
                    dropdownNodeId = null;
                    return true;
                }
            }
            dropdownNodeId = null;
        }
        if (topBar.mouseClicked(mx, my)) return true;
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
                dropdownNodeId = null;
                final float lx = wx - n.x;
                final float ly = wy - n.y;
                if (ly < CardLayout.HEADER) {
                    if (lx >= 24 && lx < 42) {
                        session.togglePin(n.id);
                        return true;
                    }
                    if (lx >= 62 && lx < 220) {
                        dropdownNodeId = n.id;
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

        dropdownNodeId = null;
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
        if (rail.mouseScrolled(mx, my, delta, height - TopBar.HEIGHT)) return true;
        final Graph g = session.graph();
        final float next = Math.max(0.25f, Math.min(2.0f, g.getZoom() * (delta > 0 ? 1.1f : 0.9f)));
        g.setZoom(next);
        return true;
    }

    @Override
    public boolean keyPressed(final int keyCode, final int scanCode, final int modifiers) {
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
            dropdownNodeId = nodes.iterator().next().id;
        }
    }

    public void hoverFirstNode() {
        final var nodes = session.graph().getNodes();
        if (!nodes.isEmpty()) {
            dropdownNodeId = null;
            forcedHoverNodeId = nodes.iterator().next().id;
        }
    }
}
