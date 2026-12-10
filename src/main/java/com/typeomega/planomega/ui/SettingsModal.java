package com.typeomega.planomega.ui;

import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.util.Lang;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.glfw.GLFW;

/**
 * Planner Settings modal (Board, Minimap, Controls) opened from {@link TopBar}.
 */
public final class SettingsModal {

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(final double mx, final double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private boolean open;
    private int tab; // 0 = Board, 1 = Minimap, 2 = Controls
    private int modalX, modalY, modalW, modalH;
    private final List<Hit> hits = new ArrayList<>();

    public boolean isOpen() {
        return open;
    }

    public void open() {
        open = true;
    }

    public void close() {
        open = false;
        hits.clear();
    }

    public void draw(final int screenW, final int screenH, final int mx, final int my) {
        hits.clear();
        if (!open) return;

        modalW = 320;
        modalH = 190;
        modalX = (screenW - modalW) / 2;
        modalY = (screenH - modalH) / 2;

        Hyb.dropShadow(modalX, modalY, modalW, modalH);
        Hyb.bevel(modalX, modalY, modalW, modalH, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);
        Hyb.text(Lang.tr("planomega.settings.title"), modalX + 10, modalY + 8, Hyb.GOLD);
        drawBtn(modalX + modalW - 24, modalY + 5, 18, 14, "\u00D7", false, mx, my, this::close);

        // Left tab rail
        final int navX = modalX + 8;
        final int navY = modalY + 26;
        final int navW = 84;
        final String[] tabs = {
                Lang.tr("planomega.settings.tab.board"),
                Lang.tr("planomega.settings.tab.minimap"),
                Lang.tr("planomega.settings.tab.controls")
        };
        for (int i = 0; i < tabs.length; i++) {
            final int idx = i;
            drawBtn(navX, navY + i * 20, navW, 18, tabs[i], tab == i, mx, my, () -> tab = idx);
        }

        // Right body
        final int bx = navX + navW + 10;
        final int bw = modalW - navW - 26;
        final int by = navY;
        Hyb.well(bx, by, bw, modalH - 36, Hyb.FRAME, Hyb.SHADOW, Hyb.HIGHLIGHT);

        int ry = by + 10;
        if (tab == 0) {
            ry = drawToggle(bx + 8, ry, bw - 16, Lang.tr("planomega.settings.lod"),
                    PlannerSettings.zoomedOutLod(), mx, my,
                    () -> PlannerSettings.setZoomedOutLod(!PlannerSettings.zoomedOutLod()));
            ry = drawToggle(bx + 8, ry, bw - 16, Lang.tr("planomega.settings.outlines"),
                    PlannerSettings.problemOutlines(), mx, my,
                    () -> PlannerSettings.setProblemOutlines(!PlannerSettings.problemOutlines()));
            drawToggle(bx + 8, ry, bw - 16, Lang.tr("planomega.settings.scroll_values"),
                    PlannerSettings.scrollChangesValues(), mx, my,
                    () -> PlannerSettings.setScrollChangesValues(!PlannerSettings.scrollChangesValues()));
        } else if (tab == 1) {
            drawToggle(bx + 8, ry, bw - 16, Lang.tr("planomega.settings.show_minimap"),
                    PlannerSettings.showMinimap(), mx, my,
                    () -> PlannerSettings.setShowMinimap(!PlannerSettings.showMinimap()));
        } else {
            Hyb.text(Lang.tr("planomega.settings.ctrl_pan"), bx + 8, ry, Hyb.INK); ry += 14;
            Hyb.text(Lang.tr("planomega.settings.ctrl_port"), bx + 8, ry, Hyb.INK); ry += 14;
            Hyb.text(Lang.tr("planomega.settings.ctrl_wire"), bx + 8, ry, Hyb.INK); ry += 14;
            Hyb.text(Lang.tr("planomega.settings.ctrl_del"), bx + 8, ry, Hyb.INK);
        }
    }

    private int drawToggle(
            final int x, final int y, final int w, final String label,
            final boolean on, final int mx, final int my, final Runnable action) {
        Hyb.text(Hyb.fit(label, w - 42), x, y + 4, Hyb.INK);
        drawBtn(x + w - 36, y, 36, 15, Lang.tr(on ? "planomega.toggle.on" : "planomega.toggle.off"), on, mx, my, action);
        return y + 22;
    }

    public boolean mouseClicked(final double mx, final double my) {
        if (!open) return false;
        for (final Hit h : hits) {
            if (h.contains(mx, my)) {
                h.action().run();
                return true;
            }
        }
        if (mx < modalX || mx >= modalX + modalW || my < modalY || my >= modalY + modalH) {
            close();
        }
        return true;
    }

    public boolean keyPressed(final int keyCode) {
        if (!open) return false;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return false;
    }

    private void drawBtn(
            final int x, final int y, final int w, final int h,
            final String label, final boolean active, final int mx, final int my, final Runnable action) {
        final boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        Hyb.bevel(x, y, w, h, active ? Hyb.NAMEBAR : (hov ? Hyb.KEY_HOVER : Hyb.KEY),
                active ? Hyb.GOLD : Hyb.KEY_HI, Hyb.KEY_LO, active ? Hyb.GOLD : Hyb.KEY_EDGE, 1);
        Hyb.textCentered(Hyb.fit(label, w - 6), x + w / 2, y + Math.max(1, (h - 8) / 2), active ? Hyb.GOLD : Hyb.INK);
        hits.add(new Hit(x, y, w, h, action));
    }
}
