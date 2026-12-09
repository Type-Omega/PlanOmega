/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/TopBar.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui;

import com.typeomega.planomega.api.PlanAPI;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Plan;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.ui.theme.Icons;
import java.util.ArrayList;
import java.util.List;

/**
 * Top bar: {@code +} (new plan), plan tabs, {@code /s} rate unit toggle, {@code EU/t} toggle, undo/redo.
 */
public final class TopBar {

    public static final int HEIGHT = 26;

    private record HitRect(int x, int y, int w, int h, int button, Runnable action) {
        boolean contains(final double mx, final double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<HitRect> hits = new ArrayList<>();

    public void draw(
            final BoardSession session,
            final PlanTabMenu tabMenu,
            final int width,
            final int mouseX,
            final int mouseY) {
        hits.clear();
        Hyb.rect(0, 0, width, HEIGHT, Hyb.FRAME);
        Hyb.rect(0, HEIGHT - 1, width, 1, Hyb.SHADOW);

        int x = 6;
        final int y = 4;
        final int h = 18;

        // + New Plan button
        final int plusW = 18;
        drawKey(x, y, plusW, h, mouseX, mouseY);
        final int[] pPos = Icons.centred(x, y, plusW, h);
        Icons.plus(pPos[0], pPos[1], Hyb.INK);
        hits.add(new HitRect(x, y, plusW, h, 0, session::newPlan));
        x += plusW + 4;

        // Plan tabs
        final Plan plan = Plan.getInstance();
        final List<Graph> graphs = plan.getGraphs();
        for (int i = 0; i < graphs.size(); i++) {
            final Graph g = graphs.get(i);
            if (!g.isOpen()) continue;
            final boolean active = i == plan.getActiveIndex();
            final String title = Hyb.fit(g.getName().isEmpty() ? "Plan " + (i + 1) : g.getName(), 90);
            final int closeW = active ? 12 : 0;
            final int tw = Hyb.width(title) + 12 + closeW;
            if (x + tw > width - 160) break;
            if (active) {
                Hyb.bevel(x, y, tw, h, Hyb.NAMEBAR, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);
                Hyb.rect(x + 1, y + h - 2, tw - 2, 2, Hyb.SELECTION);
            } else {
                drawKey(x, y, tw, h, mouseX, mouseY);
            }
            Hyb.text(title, x + 6, y + 5, active ? Hyb.INK : Hyb.MUTED);
            final int slotIdx = i;
            if (active) {
                final int cx = x + tw - closeW - 1;
                final boolean hovClose = mouseX >= cx && mouseX < cx + closeW && mouseY >= y && mouseY < y + h;
                Hyb.text("\u00D7", cx + 3, y + 5, hovClose ? Hyb.RED_INK : Hyb.MUTED);
                hits.add(new HitRect(cx, y, closeW, h, 0, () -> session.deletePlan(slotIdx)));
                hits.add(new HitRect(x, y, tw - closeW, h, 0, () -> session.switchSlot(slotIdx)));
            } else {
                hits.add(new HitRect(x, y, tw, h, 0, () -> session.switchSlot(slotIdx)));
            }
            final int menuX = x;
            hits.add(new HitRect(x, y, tw, h, 1, () -> tabMenu.openMenu(slotIdx, menuX, HEIGHT)));
            x += tw + 3;
        }

        // Right-aligned controls: Undo, Redo, /s unit, EU/t toggle
        int rx = width - 6;

        final String euLabel = "EU/t";
        final int euW = Hyb.width(euLabel) + 10;
        rx -= euW;
        drawKey(rx, y, euW, h, mouseX, mouseY);
        Hyb.text(euLabel, rx + 5, y + 5, session.energyView() ? Hyb.ENERGY : Hyb.MUTED);
        hits.add(new HitRect(rx, y, euW, h, 0, session::toggleEnergyView));
        rx -= 4;

        final String unitLabel = session.rateUnit().suffix;
        final int unitW = Hyb.width(unitLabel) + 10;
        rx -= unitW;
        drawKey(rx, y, unitW, h, mouseX, mouseY);
        Hyb.text(unitLabel, rx + 5, y + 5, Hyb.INK);
        hits.add(new HitRect(rx, y, unitW, h, 0, session::cycleRateUnit));
        rx -= 6;

        final var hist = PlanAPI.undoHistory(session.graph());
        final int redoW = 18;
        rx -= redoW;
        drawKey(rx, y, redoW, h, mouseX, mouseY);
        final int[] rPos = Icons.centred(rx, y, redoW, h);
        Icons.redo(rPos[0], rPos[1], hist.canRedo() ? Hyb.INK : Hyb.MUTED);
        hits.add(new HitRect(rx, y, redoW, h, 0, session::redo));
        rx -= 2;

        final int undoW = 18;
        rx -= undoW;
        drawKey(rx, y, undoW, h, mouseX, mouseY);
        final int[] uPos = Icons.centred(rx, y, undoW, h);
        Icons.undo(uPos[0], uPos[1], hist.canUndo() ? Hyb.INK : Hyb.MUTED);
        hits.add(new HitRect(rx, y, undoW, h, 0, session::undo));
    }

    public boolean mouseClicked(final double mx, final double my) {
        return mouseClicked(mx, my, 0);
    }

    public boolean mouseClicked(final double mx, final double my, final int button) {
        if (my > HEIGHT) return false;
        for (final HitRect hr : hits) {
            if (hr.button() == button && hr.contains(mx, my)) {
                hr.action().run();
                return true;
            }
        }
        return true;
    }

    private static void drawKey(final int x, final int y, final int w, final int h, final int mx, final int my) {
        final boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        Hyb.bevel(x, y, w, h, hov ? Hyb.KEY_HOVER : Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
    }
}
