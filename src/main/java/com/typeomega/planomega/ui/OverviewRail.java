/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/OverviewRail.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui;

import com.typeomega.planomega.ui.mui.GuiDraw;
import com.typeomega.planomega.ui.theme.Fmt;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.ui.theme.ScrollBar;
import com.typeomega.planomega.util.Lang;

/**
 * Left OVERVIEW rail showing INPUTS, OUTPUTS, INTERNAL, and MACHINES with EU/t totals.
 */
public final class OverviewRail {

    public static final int WIDTH = 176;

    private int scroll = 0;
    private int contentH = 0;

    public void draw(final BoardSession session, final int top, final int height) {
        Hyb.rect(0, top, WIDTH, height, Hyb.seeThrough(Hyb.FRAME, 0.92f));
        Hyb.rect(WIDTH - 1, top, 1, height, Hyb.SHADOW);

        final RailTotals totals = RailTotals.compute(session.graph(), session.result(), session);
        final Fmt.RateUnit unit = session.rateUnit();

        scroll = Math.max(0, Math.min(Math.max(0, contentH - height), scroll));
        int y = top + 6 - scroll;
        final int startY = y;

        GuiDraw.enableScissor(0, top, WIDTH, Math.max(1, height));
        try {
            Hyb.text(Lang.tr("planomega.rail.overview"), 8, y, Hyb.INK);
            y += 14;

            y = drawSection(Lang.tr("planomega.rail.inputs"), totals.inputs, unit, Hyb.SOURCE_INK, y);
            y = drawSection(Lang.tr("planomega.rail.outputs"), totals.outputs, unit, Hyb.PRODUCT_INK, y);
            y = drawSection(Lang.tr("planomega.rail.internal"), totals.internal, unit, Hyb.MUTED, y);

            // MACHINES section with EU/t summary
            Hyb.text(Lang.tr("planomega.rail.machines"), 8, y, Hyb.INK);
            if (totals.totalEuIn > 0 || totals.totalEuOut > 0) {
                final double netEu = totals.totalEuOut - totals.totalEuIn;
                final String euStr = (netEu < 0 ? "-" : "+") + Fmt.power(Math.abs(netEu)) + " EU/t";
                Hyb.textRight(euStr, WIDTH - 8, y, Hyb.ENERGY);
            }
            y += 12;

            for (final RailTotals.MachineLine ml : totals.machines) {
                final int tx = 8;
                if (!ml.model().machineStack.isEmpty()) {
                    Hyb.item(ml.model().machineStack, tx, y, 12, 0);
                }
                final String name = Hyb.fit(ml.model().machineName, WIDTH - 78);
                Hyb.text(name, tx + 15, y + 2, Hyb.INK);
                if (session.energyView()) {
                    final double outEu = ml.model().genEuPerTick * ml.model().machines
                            + (ml.model().power != null ? ml.model().power.madePerMachine() * ml.model().machines : 0.0);
                    final double net = outEu - ml.model().euPerTick * ml.model().machines;
                    final String euText = (net < 0 ? "-" : "+") + Fmt.power(Math.abs(net));
                    Hyb.textRight(euText, WIDTH - 8, y + 2, Hyb.ENERGY);
                } else {
                    final String count = "\u00D7" + Fmt.machines(ml.model().machines);
                    Hyb.textRight(count, WIDTH - 8, y + 2, ml.model().pinned ? Hyb.GOLD : Hyb.MUTED);
                }
                y += 16;
            }

            contentH = y - startY + 12;
            scroll = Math.max(0, Math.min(Math.max(0, contentH - height), scroll));
            ScrollBar.draw(WIDTH - 5, top + 4, height - 8, scroll, contentH, height);
        } finally {
            GuiDraw.disableScissor();
        }
    }

    private static int drawSection(
            final String title,
            final java.util.List<RailTotals.ResourceLine> lines,
            final Fmt.RateUnit unit,
            final int color,
            int y) {
        if (lines.isEmpty()) return y;
        Hyb.text(title, 8, y, color);
        y += 12;
        for (final RailTotals.ResourceLine line : lines) {
            Hyb.icon(line.item(), line.fluid(), 8, y, 12, 0);
            final String rate = Fmt.rate(line.perSecond(), unit, line.fluid() != null);
            final int rw = Hyb.width(rate);
            Hyb.text(Hyb.fit(line.name(), WIDTH - 32 - rw), 23, y + 2, Hyb.INK);
            Hyb.textRight(rate, WIDTH - 8, y + 2, color);
            y += 15;
        }
        return y + 6;
    }

    public boolean mouseScrolled(final double mx, final double my, final double delta, final int height) {
        if (mx > WIDTH) return false;
        final int maxScroll = Math.max(0, contentH - height);
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.round(delta * 16)));
        return true;
    }
}
