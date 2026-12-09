package com.typeomega.planomega.ui;

import com.typeomega.planomega.api.PlanAPI;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.ui.theme.Icons;
import com.typeomega.planomega.util.Lang;
import java.util.ArrayList;
import java.util.List;

/**
 * Top-left and top-right floating canvas action strips matching GTNH Planner's 1:1 layout.
 */
public final class CanvasToolbar {

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(final double mx, final double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<Hit> hits = new ArrayList<>();

    public void draw(
            final BoardSession session,
            final int canvasX,
            final int canvasW,
            final int mx,
            final int my,
            final Runnable onTogglePower,
            final Runnable onArrange,
            final Runnable onFit,
            final Runnable onAddRecipe) {
        hits.clear();
        final int y = TopBar.HEIGHT + 8;
        final int h = 18;

        // Top-left strip: [⚡ Non-recipe] [↶] [↷]
        int lx = canvasX + 10;
        final String nonRec = "\u26A1 " + Lang.tr("planomega.btn.non_recipe");
        final int nrW = Hyb.width(nonRec) + 12;
        drawKey(lx, y, nrW, h, mx, my);
        Hyb.text("\u26A1", lx + 6, y + 5, Hyb.ENERGY);
        Hyb.text(Lang.tr("planomega.btn.non_recipe"), lx + 6 + Hyb.width("\u26A1 "), y + 5, Hyb.INK);
        hits.add(new Hit(lx, y, nrW, h, onTogglePower));
        lx += nrW + 4;

        final var hist = PlanAPI.undoHistory(session.graph());
        final int btnW = 18;
        drawKey(lx, y, btnW, h, mx, my);
        final int[] uPos = Icons.centred(lx, y, btnW, h);
        Icons.undo(uPos[0], uPos[1], hist.canUndo() ? Hyb.INK : Hyb.MUTED);
        hits.add(new Hit(lx, y, btnW, h, session::undo));
        lx += btnW + 2;

        drawKey(lx, y, btnW, h, mx, my);
        final int[] rPos = Icons.centred(lx, y, btnW, h);
        Icons.redo(rPos[0], rPos[1], hist.canRedo() ? Hyb.INK : Hyb.MUTED);
        hits.add(new Hit(lx, y, btnW, h, session::redo));

        // Top-right strip: [+ Recipe] [Arrange] [Fit] [/s] [EU/t]
        int rx = canvasX + canvasW - 10;

        final String euLabel = "EU/t";
        final int euW = Hyb.width(euLabel) + 10;
        rx -= euW;
        drawKey(rx, y, euW, h, mx, my);
        Hyb.text(euLabel, rx + 5, y + 5, session.energyView() ? Hyb.ENERGY : Hyb.INK);
        hits.add(new Hit(rx, y, euW, h, session::toggleEnergyView));
        rx -= 4;

        final String unitLabel = session.rateUnit().suffix;
        final int unitW = Hyb.width(unitLabel) + 10;
        rx -= unitW;
        drawKey(rx, y, unitW, h, mx, my);
        Hyb.text(unitLabel, rx + 5, y + 5, Hyb.INK);
        hits.add(new Hit(rx, y, unitW, h, session::cycleRateUnit));
        rx -= 4;

        final String fitLabel = Lang.tr("planomega.btn.fit");
        final int fitW = Hyb.width(fitLabel) + 12;
        rx -= fitW;
        drawKey(rx, y, fitW, h, mx, my);
        Hyb.text(fitLabel, rx + 6, y + 5, Hyb.INK);
        hits.add(new Hit(rx, y, fitW, h, onFit));
        rx -= 4;

        final String arrLabel = Lang.tr("planomega.btn.arrange");
        final int arrW = Hyb.width(arrLabel) + 12;
        rx -= arrW;
        drawKey(rx, y, arrW, h, mx, my);
        Hyb.text(arrLabel, rx + 6, y + 5, Hyb.INK);
        hits.add(new Hit(rx, y, arrW, h, onArrange));
        rx -= 4;

        final String recLabel = Lang.tr("planomega.toolbar.add_recipe");
        final int recW = Hyb.width(recLabel) + 12;
        rx -= recW;
        drawKey(rx, y, recW, h, mx, my);
        Hyb.text(recLabel, rx + 6, y + 5, Hyb.GOLD);
        hits.add(new Hit(rx, y, recW, h, onAddRecipe));
    }

    public void drawBottomSearch(
            final int canvasX,
            final int canvasW,
            final int screenH,
            final int mx,
            final int my,
            final Runnable onOpenSearch) {
        final int w = Math.min(200, Math.max(120, canvasW - 40));
        final int h = 18;
        final int x = canvasX + (canvasW - w) / 2;
        final int y = screenH - h - 10;
        final boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        Hyb.well(x, y, w, h, Hyb.PICTURE, Hyb.SHADOW, hov ? Hyb.GOLD : Hyb.HIGHLIGHT);
        Hyb.text(Lang.tr("planomega.resource.search_hint"), x + 6, y + 5, Hyb.MUTED);
        hits.add(new Hit(x, y, w, h, onOpenSearch));
    }

    public boolean mouseClicked(final double mx, final double my) {
        for (final Hit hit : hits) {
            if (hit.contains(mx, my)) {
                hit.action().run();
                return true;
            }
        }
        return false;
    }

    private static void drawKey(final int x, final int y, final int w, final int h, final int mx, final int my) {
        final boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        Hyb.bevel(x, y, w, h, hov ? Hyb.KEY_HOVER : Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
    }
}
