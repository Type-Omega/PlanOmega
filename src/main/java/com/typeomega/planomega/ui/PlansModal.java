package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Plan;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.util.Lang;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.glfw.GLFW;

/**
 * Top-bar {@code Plans} modal listing all saved plans (open or closed) with create, switch, duplicate, and delete.
 */
public final class PlansModal {

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(final double mx, final double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private boolean open;
    private int scroll;
    private int boxX, boxY, boxW, boxH;
    private final List<Hit> hits = new ArrayList<>();

    public boolean isOpen() {
        return open;
    }

    public void toggle() {
        open = !open;
        scroll = 0;
    }

    public void close() {
        open = false;
        hits.clear();
    }

    public void draw(final BoardSession session, final int width, final int height, final int mx, final int my) {
        hits.clear();
        if (!open) return;

        final List<Graph> graphs = Plan.getInstance().getGraphs();
        final int activeIdx = Plan.getInstance().getActiveIndex();
        final int visibleRows = Math.min(9, Math.max(3, graphs.size()));
        final int rowH = 22;
        boxW = 340;
        boxH = 44 + visibleRows * rowH + 14;
        boxX = Math.max(8, (width - boxW) / 2);
        boxY = Math.max(TopBar.HEIGHT + 8, (height - boxH) / 2);

        Hyb.dropShadow(boxX, boxY, boxW, boxH);
        Hyb.bevel(boxX, boxY, boxW, boxH, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);

        Hyb.text(Lang.tr("planomega.topbar.plans"), boxX + 10, boxY + 8, Hyb.GOLD);

        final String newLabel = "+ " + Lang.tr("planomega.plans.new");
        final int newW = Hyb.width(newLabel) + 10;
        final int newX = boxX + boxW - newW - 26;
        final int newY = boxY + 5;
        final boolean hovNew = mx >= newX && mx < newX + newW && my >= newY && my < newY + 15;
        Hyb.bevel(newX, newY, newW, 15, hovNew ? Hyb.KEY_HOVER : Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
        Hyb.text(newLabel, newX + 5, newY + 3, Hyb.INK);
        hits.add(new Hit(newX, newY, newW, 15, () -> {
            session.newPlan();
            close();
        }));

        final int closeX = boxX + boxW - 20;
        Hyb.text("\u00D7", closeX + 4, boxY + 7, Hyb.MUTED);
        hits.add(new Hit(closeX, boxY + 4, 14, 14, this::close));

        final int listY = boxY + 28;
        final int maxOff = Math.max(0, graphs.size() - visibleRows);
        scroll = Math.max(0, Math.min(maxOff, scroll));
        for (int i = 0; i < visibleRows && scroll + i < graphs.size(); i++) {
            final int idx = scroll + i;
            final Graph g = graphs.get(idx);
            final int ry = listY + i * rowH;
            final boolean isAct = idx == activeIdx;
            final boolean hov = mx >= boxX + 8 && mx < boxX + boxW - 8 && my >= ry && my < ry + rowH - 2;
            Hyb.rect(boxX + 8, ry, boxW - 16, rowH - 2, isAct ? Hyb.NAMEBAR : (hov ? Hyb.KEY_HOVER : Hyb.PICTURE));
            if (isAct) Hyb.ring(boxX + 8, ry, boxW - 16, rowH - 2, 1, Hyb.SELECTION);

            final String title = Hyb.fit(g.getName() + " (" + g.nodes.size() + ")", boxW - 140);
            Hyb.text(title, boxX + 14, ry + 6, isAct ? Hyb.GOLD : Hyb.INK);

            final int delW = 16;
            final int delX = boxX + boxW - 12 - delW;
            Hyb.bevel(delX, ry + 2, delW, 15, Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
            Hyb.textCentered("\u00D7", delX + delW / 2f, ry + 5, Hyb.RED_INK);
            hits.add(new Hit(delX, ry + 2, delW, 15, () -> session.deletePlan(idx)));

            final String dupStr = Lang.tr("planomega.plan.duplicate");
            final int dupW = Math.min(72, Hyb.width(dupStr) + 8);
            final int dupX = delX - dupW - 4;
            Hyb.bevel(dupX, ry + 2, dupW, 15, Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
            Hyb.textCentered(Hyb.fit(dupStr, dupW - 4), dupX + dupW / 2f, ry + 5, Hyb.INK);
            hits.add(new Hit(dupX, ry + 2, dupW, 15, () -> session.duplicatePlan(idx)));

            hits.add(new Hit(boxX + 8, ry, dupX - (boxX + 10), rowH - 2, () -> {
                session.switchSlot(idx);
                close();
            }));
        }
    }

    public boolean mouseClicked(final double mx, final double my) {
        if (!open) return false;
        if (mx < boxX || mx >= boxX + boxW || my < boxY || my >= boxY + boxH) {
            close();
            return true;
        }
        for (final Hit hit : hits) {
            if (hit.contains(mx, my)) {
                hit.action().run();
                return true;
            }
        }
        return true;
    }

    public boolean mouseScrolled(final double delta) {
        if (!open) return false;
        scroll = Math.max(0, scroll - (int) Math.signum(delta));
        return true;
    }

    public boolean keyPressed(final int keyCode) {
        if (!open) return false;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return true;
    }
}
