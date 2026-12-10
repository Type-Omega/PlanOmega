/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/TopBar.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Plan;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.ui.theme.Icons;
import com.typeomega.planomega.util.Lang;
import java.util.ArrayList;
import java.util.List;

/**
 * Top bar 1:1 with GTNH Planner: plan tabs + {@code +} on the left, {@code Plans} & {@code Share} on the right.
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
            final PlansModal plansModal,
            final ShareModal shareModal,
            final SettingsModal settingsModal,
            final int width,
            final int mouseX,
            final int mouseY) {
        hits.clear();
        Hyb.rect(0, 0, width, HEIGHT, Hyb.FRAME);
        Hyb.rect(0, HEIGHT - 1, width, 1, Hyb.SHADOW);

        int x = 6;
        final int y = 4;
        final int h = 18;

        // Plan tabs on the left
        final Plan plan = Plan.getInstance();
        final List<Graph> graphs = plan.getGraphs();
        for (int i = 0; i < graphs.size(); i++) {
            final Graph g = graphs.get(i);
            if (!g.isOpen()) continue;
            final boolean active = i == plan.getActiveIndex();
            final String title = Hyb.fit(g.getName().isEmpty() ? "Plan " + (i + 1) : g.getName(), 96);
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

        // + New Plan button immediately after tabs (1:1 with GTNH Planner)
        final int plusW = 18;
        drawKey(x, y, plusW, h, mouseX, mouseY);
        final int[] pPos = Icons.centred(x, y, plusW, h);
        Icons.plus(pPos[0], pPos[1], Hyb.INK);
        hits.add(new HitRect(x, y, plusW, h, 0, session::newPlan));

        // Right-aligned Settings (⚙), Plans & Share buttons
        int rx = width - 6;

        final int gearW = 18;
        rx -= gearW;
        drawKey(rx, y, gearW, h, mouseX, mouseY);
        final int[] gPos = Icons.centred(rx, y, gearW, h);
        Icons.gear(gPos[0], gPos[1], settingsModal.isOpen() ? Hyb.GOLD : Hyb.INK);
        hits.add(new HitRect(rx, y, gearW, h, 0, () -> {
            plansModal.close();
            shareModal.close();
            tabMenu.close();
            if (settingsModal.isOpen()) settingsModal.close();
            else settingsModal.open();
        }));
        rx -= 4;

        final String shareLabel = Lang.tr("planomega.topbar.share");
        final int shareW = Hyb.width(shareLabel) + 22;
        rx -= shareW;
        drawKey(rx, y, shareW, h, mouseX, mouseY);
        Icons.share(rx + 5, y + 4, shareModal.isOpen() ? Hyb.GOLD : Hyb.INK);
        Hyb.text(shareLabel, rx + 17, y + 5, shareModal.isOpen() ? Hyb.GOLD : Hyb.INK);
        hits.add(new HitRect(rx, y, shareW, h, 0, () -> {
            plansModal.close();
            shareModal.toggle();
        }));
        rx -= 4;

        final String plansLabel = Lang.tr("planomega.topbar.plans");
        final int plansW = Hyb.width(plansLabel) + 22;
        rx -= plansW;
        drawKey(rx, y, plansW, h, mouseX, mouseY);
        Icons.plans(rx + 5, y + 4, plansModal.isOpen() ? Hyb.GOLD : Hyb.INK);
        Hyb.text(plansLabel, rx + 17, y + 5, plansModal.isOpen() ? Hyb.GOLD : Hyb.INK);
        hits.add(new HitRect(rx, y, plansW, h, 0, () -> {
            shareModal.close();
            plansModal.toggle();
        }));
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
