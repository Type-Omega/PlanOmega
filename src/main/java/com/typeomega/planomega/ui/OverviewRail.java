/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/OverviewRail.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.ui.card.CardFace;
import com.typeomega.planomega.ui.card.CardLayout;
import com.typeomega.planomega.ui.card.CardModel;
import com.typeomega.planomega.ui.mui.GuiDraw;
import com.typeomega.planomega.ui.theme.Fmt;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.ui.theme.ScrollBar;
import com.typeomega.planomega.util.Lang;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Left OVERVIEW rail 1:1 with GTNH Planner: collapsible panel, {@code Filter resources...},
 * collapsible INPUTS/OUTPUTS/INTERNAL/MACHINES sections, inline {@code [~][Set]}, and machine focus.
 */
public final class OverviewRail {

    public static final int WIDTH = 176;
    public static final int COLLAPSED_WIDTH = 20;

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(final double mx, final double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private boolean collapsed = false;
    private boolean showInputs = true;
    private boolean showOutputs = true;
    private boolean showInternal = false;
    private boolean showMachines = true;
    private String filter = "";
    private boolean filterFocused = false;
    private int scroll = 0;
    private int contentH = 0;
    private int filterX, filterY, filterW, filterH;
    private int collapseX, collapseY, collapseW, collapseH;
    @Nullable
    private String hoveredResourceKey;
    private final List<Hit> hits = new ArrayList<>();

    public int currentWidth() {
        return collapsed ? COLLAPSED_WIDTH : WIDTH;
    }

    public boolean isFilterFocused() {
        return !collapsed && filterFocused;
    }

    public void unfocusFilter() {
        filterFocused = false;
    }

    @Nullable
    public String hoveredResourceKey() {
        return hoveredResourceKey;
    }

    public void draw(
            final BoardSession session,
            final CardInlineEditor editor,
            final int top,
            final int height,
            final int mouseX,
            final int mouseY) {
        hits.clear();
        hoveredResourceKey = null;
        final int w = currentWidth();
        Hyb.rect(0, top, w, height, Hyb.seeThrough(Hyb.FRAME, 0.92f));
        Hyb.rect(w - 1, top, 1, height, Hyb.SHADOW);

        collapseW = 14;
        collapseH = 14;
        collapseX = w - collapseW - 4;
        collapseY = top + 5;
        final boolean hovCol = mouseX >= collapseX && mouseX < collapseX + collapseW
                && mouseY >= collapseY && mouseY < collapseY + collapseH;
        Hyb.bevel(collapseX, collapseY, collapseW, collapseH,
                hovCol ? Hyb.KEY_HOVER : Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
        Hyb.textCentered(collapsed ? "\u00BB" : "\u00AB", collapseX + collapseW / 2f, collapseY + 3, Hyb.INK);

        if (collapsed) return;

        Hyb.text(Lang.tr("planomega.rail.overview"), 8, top + 8, Hyb.INK);

        filterX = 8;
        filterY = top + 22;
        filterW = w - 16;
        filterH = 16;
        Hyb.well(filterX, filterY, filterW, filterH, Hyb.PICTURE, Hyb.SHADOW,
                filterFocused ? Hyb.GOLD : Hyb.HIGHLIGHT);
        final String disp = filter.isEmpty() && !filterFocused
                ? Lang.tr("planomega.rail.filter_hint")
                : (filter + (filterFocused ? "_" : ""));
        Hyb.text(Hyb.fit(disp, filterW - 8), filterX + 4, filterY + 4,
                filter.isEmpty() && !filterFocused ? Hyb.MUTED : Hyb.INK);

        final int bodyTop = filterY + filterH + 6;
        final int bodyH = Math.max(1, height - (bodyTop - top));
        final RailTotals totals = RailTotals.compute(session.graph(), session.result(), session);
        final Fmt.RateUnit unit = session.rateUnit();

        final List<RailTotals.ResourceLine> ins = filterResources(totals.inputs);
        final List<RailTotals.ResourceLine> outs = filterResources(totals.outputs);
        final List<RailTotals.ResourceLine> ints = filterResources(totals.internal);
        final List<RailTotals.MachineLine> macs = filterMachines(totals.machines);

        scroll = Math.max(0, Math.min(Math.max(0, contentH - bodyH), scroll));
        int y = bodyTop + 2 - scroll;
        final int startY = y;

        GuiDraw.enableScissor(0, bodyTop, w, bodyH);
        try {
            y = drawCollapsibleHeader(Lang.tr("planomega.rail.inputs"), ins.size(), unit.suffix,
                    Hyb.SOURCE_INK, showInputs, () -> showInputs = !showInputs, y);
            if (showInputs) {
                y = drawResourceRows(session, editor, ins, unit, Hyb.SOURCE_INK, false, y, mouseX, mouseY);
            }

            y = drawCollapsibleHeader(Lang.tr("planomega.rail.outputs"), outs.size(), unit.suffix,
                    Hyb.PRODUCT_INK, showOutputs, () -> showOutputs = !showOutputs, y);
            if (showOutputs) {
                if (outs.isEmpty()) {
                    Hyb.text(Hyb.fit(Lang.tr("planomega.rail.nothing_out"), WIDTH - 18), 10, y, Hyb.MUTED);
                    y += 14;
                } else {
                    y = drawResourceRows(session, editor, outs, unit, Hyb.PRODUCT_INK, true, y, mouseX, mouseY);
                }
            }

            y = drawCollapsibleHeader(Lang.tr("planomega.rail.internal"), ints.size(), "",
                    Hyb.MUTED, showInternal, () -> showInternal = !showInternal, y);
            if (showInternal) {
                y = drawResourceRows(session, editor, ints, unit, Hyb.MUTED, false, y, mouseX, mouseY);
            }

            final String euSum = (totals.totalEuIn > 0 || totals.totalEuOut > 0)
                    ? ((totals.totalEuOut - totals.totalEuIn < 0 ? "-" : "+")
                            + Fmt.power(Math.abs(totals.totalEuOut - totals.totalEuIn)) + " EU/t")
                    : "";
            y = drawCollapsibleHeader(Lang.tr("planomega.rail.machines"), macs.size(), euSum,
                    Hyb.ENERGY, showMachines, () -> showMachines = !showMachines, y);
            if (showMachines) {
                for (final RailTotals.MachineLine ml : macs) {
                    if (!ml.model().machineStack.isEmpty()) {
                        Hyb.item(ml.model().machineStack, 8, y, 12, 0);
                    }
                    final String name = Hyb.fit(ml.model().machineName, WIDTH - 78);
                    Hyb.text(name, 23, y + 2, Hyb.INK);
                    if (session.energyView()) {
                        final double outEu = ml.model().genEuPerTick * ml.model().machines
                                + (ml.model().power != null ? ml.model().power.madePerMachine() * ml.model().machines : 0.0);
                        final double net = outEu - ml.model().euPerTick * ml.model().machines;
                        Hyb.textRight((net < 0 ? "-" : "+") + Fmt.power(Math.abs(net)), WIDTH - 8, y + 2, Hyb.ENERGY);
                    } else {
                        Hyb.textRight("\u00D7" + Fmt.machines(ml.model().machines), WIDTH - 8, y + 2,
                                ml.model().pinned ? Hyb.GOLD : Hyb.MUTED);
                    }
                    final Node target = ml.node();
                    final CardLayout cl = session.cardLayout(target.id);
                    hits.add(new Hit(6, y, WIDTH - 14, 15, () -> {
                        session.selected.clear();
                        session.selected.add(target.id);
                        final float z = Math.max(0.25f, Math.min(2.0f, session.graph().getZoom()));
                        final int ch = cl != null ? cl.height : CardLayout.PICTURE_MIN;
                        session.graph().setPanX(-(target.x + CardLayout.W / 2f) * z);
                        session.graph().setPanY(-(target.y + ch / 2f) * z);
                    }));
                    y += 16;
                }
            }

            contentH = y - startY + 14;
            scroll = Math.max(0, Math.min(Math.max(0, contentH - bodyH), scroll));
            ScrollBar.draw(WIDTH - 5, bodyTop + 2, bodyH - 4, scroll, contentH, bodyH);
        } finally {
            GuiDraw.disableScissor();
        }
    }

    private int drawCollapsibleHeader(
            final String title, final int count, final String rightText, final int rightColor,
            final boolean expanded, final Runnable toggle, final int y) {
        final String label = (expanded ? "\u25BE " : "\u25B8 ") + title + " " + count;
        Hyb.text(label, 8, y, Hyb.INK);
        if (!rightText.isEmpty()) {
            Hyb.textRight(rightText, WIDTH - 8, y, rightColor);
        }
        hits.add(new Hit(6, y - 1, WIDTH - 12, 12, toggle));
        return y + 13;
    }

    private int drawResourceRows(
            final BoardSession session,
            final CardInlineEditor editor,
            final List<RailTotals.ResourceLine> lines,
            final Fmt.RateUnit unit,
            final int color,
            final boolean outputSide,
            int y,
            final int mx,
            final int my) {
        for (final RailTotals.ResourceLine line : lines) {
            if (mx >= 6 && mx < WIDTH - 6 && my >= y && my < y + 15) {
                hoveredResourceKey = line.key();
            }
            Hyb.icon(line.item(), line.fluid(), 8, y, 12, 0);
            final String rate = Fmt.rate(line.perSecond(), unit, line.fluid() != null);
            final boolean canTarget = color != Hyb.MUTED;
            final int ctrlW = canTarget ? 28 : 0;
            final int rw = Hyb.width(rate);
            Hyb.text(Hyb.fit(line.name(), WIDTH - 32 - rw - ctrlW), 23, y + 2, Hyb.INK);
            Hyb.textRight(rate, WIDTH - 8 - ctrlW, y + 2, color);

            if (canTarget) {
                final int setX = WIDTH - 32;
                final String setTxt = Lang.tr("planomega.port.set");
                Hyb.bevel(setX, y + 1, 24, 11, Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
                Hyb.textCentered(Hyb.fit(setTxt, 20), setX + 12, y + 2, Hyb.MUTED);
                hits.add(new Hit(setX, y + 1, 24, 11, () -> beginTargetForResource(session, editor, line.key(), outputSide)));
            }
            y += 15;
        }
        return y + 4;
    }

    private static void beginTargetForResource(
            final BoardSession session, final CardInlineEditor editor, final String resourceKey, final boolean output) {
        for (final Node n : session.graph().getNodes()) {
            final CardModel cm = session.cardModel(n.id);
            if (cm == null) continue;
            final var ports = output ? cm.outputs : cm.inputs;
            for (final var pv : ports) {
                if (!pv.wired() && resourceKey.equals(pv.key())) {
                    final String init = pv.targetRate() > 0
                            ? CardFace.setText(pv.targetRate() * session.rateUnit().perSecond)
                            : "";
                    editor.beginPort(n.id, pv.index(), output, init);
                    return;
                }
            }
        }
    }

    private List<RailTotals.ResourceLine> filterResources(final List<RailTotals.ResourceLine> list) {
        if (filter.isBlank()) return list;
        final List<RailTotals.ResourceLine> out = new ArrayList<>();
        for (final var r : list) if (RailFilter.matches(r.name(), filter)) out.add(r);
        return out;
    }

    private List<RailTotals.MachineLine> filterMachines(final List<RailTotals.MachineLine> list) {
        if (filter.isBlank()) return list;
        final List<RailTotals.MachineLine> out = new ArrayList<>();
        for (final var m : list) if (RailFilter.matches(m.model().machineName, filter)) out.add(m);
        return out;
    }

    public boolean mouseClicked(final double mx, final double my) {
        if (mx >= currentWidth()) {
            filterFocused = false;
            return false;
        }
        if (mx >= collapseX && mx < collapseX + collapseW && my >= collapseY && my < collapseY + collapseH) {
            collapsed = !collapsed;
            filterFocused = false;
            return true;
        }
        if (collapsed) return true;
        if (mx >= filterX && mx < filterX + filterW && my >= filterY && my < filterY + filterH) {
            filterFocused = true;
            return true;
        }
        filterFocused = false;
        for (final Hit hit : hits) {
            if (hit.contains(mx, my)) {
                hit.action().run();
                return true;
            }
        }
        return true;
    }

    public boolean keyPressed(final int keyCode) {
        if (!isFilterFocused()) return false;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            filterFocused = false;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (!filter.isEmpty()) filter = filter.substring(0, filter.length() - 1);
            return true;
        }
        return true;
    }

    public boolean charTyped(final char ch) {
        if (!isFilterFocused()) return false;
        if (!Character.isISOControl(ch) && filter.length() < 40) {
            filter += ch;
        }
        return true;
    }

    public boolean mouseScrolled(final double mx, final double my, final double delta, final int height) {
        if (collapsed || mx > currentWidth()) return false;
        final int maxScroll = Math.max(0, contentH - Math.max(1, height - 44));
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.round(delta * 16)));
        return true;
    }
}
