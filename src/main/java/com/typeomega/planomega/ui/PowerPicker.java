package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.power.PowerRegistry;
import com.typeomega.planomega.power.PowerSource;
import com.typeomega.planomega.ui.card.CardLayout;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.util.Lang;
import java.util.ArrayList;
import java.util.List;

/**
 * Non-recipe / generator picker overlay.
 */
public final class PowerPicker {

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(final double mx, final double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private boolean open;
    private final List<Hit> hits = new ArrayList<>();

    public boolean isOpen() {
        return open;
    }

    public void toggle() {
        open = !open;
        if (!open) hits.clear();
    }

    public void close() {
        open = false;
        hits.clear();
    }

    public void draw(final BoardSession session, final int cx, final int cw, final int mx, final int my) {
        hits.clear();
        if (!open) return;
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
            hits.add(new Hit(px + 4, ry, bw - 8, rowH, () -> {
                final Graph g = session.graph();
                final int wx = Math.round(-g.getPanX() / Math.max(0.25f, g.getZoom())) - CardLayout.W / 2;
                final int wy = Math.round(-g.getPanY() / Math.max(0.25f, g.getZoom())) - 60;
                session.addPowerNode(src.id(), wx, wy);
            }));
        }
    }

    public boolean mouseClicked(final double mx, final double my) {
        if (!open) return false;
        for (final Hit hit : hits) {
            if (hit.contains(mx, my)) {
                hit.action().run();
                close();
                return true;
            }
        }
        close();
        return false;
    }
}
