package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.flowchart.Drawer;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.ui.card.CardLayout;
import com.typeomega.planomega.ui.drawer.DrawerPaint;
import com.typeomega.planomega.ui.theme.Hyb;

/**
 * Bottom-right canvas minimap matching GTNH Planner's 1:1 overview box.
 */
public final class BoardMinimap {

    public static final int W = 96;
    public static final int H = 72;
    public static final int MARGIN = 10;

    private int boxX, boxY;
    private float minX, minY, scale;
    private boolean dragging;

    public boolean isDragging() {
        return dragging;
    }

    public void stopDragging() {
        dragging = false;
    }

    public void draw(
            final BoardSession session,
            final int canvasX,
            final int canvasY,
            final int canvasW,
            final int canvasH) {
        boxX = canvasX + canvasW - W - MARGIN;
        boxY = canvasY + canvasH - H - MARGIN;
        Hyb.rect(boxX, boxY, W, H, Hyb.seeThrough(Hyb.PICTURE, 0.85f));
        Hyb.ring(boxX, boxY, W, H, 1, Hyb.RING);

        final Graph g = session.graph();
        double loX = -400, loY = -300, hiX = 400, hiY = 300;
        for (final Node n : g.getNodes()) {
            final CardLayout cl = session.cardLayout(n.id);
            loX = Math.min(loX, n.x - 40);
            loY = Math.min(loY, n.y - 40);
            hiX = Math.max(hiX, n.x + CardLayout.W + 40);
            hiY = Math.max(hiY, n.y + (cl != null ? cl.height : CardLayout.PICTURE_MIN) + 40);
        }
        for (final Drawer d : g.getDrawers()) {
            loX = Math.min(loX, d.getX() - 40);
            loY = Math.min(loY, d.getY() - 40);
            hiX = Math.max(hiX, d.getX() + DrawerPaint.W + 40);
            hiY = Math.max(hiY, d.getY() + DrawerPaint.H + 40);
        }
        minX = (float) loX;
        minY = (float) loY;
        final float spanX = Math.max(1f, (float) (hiX - loX));
        final float spanY = Math.max(1f, (float) (hiY - loY));
        scale = Math.min((W - 8) / spanX, (H - 8) / spanY);

        for (final Node n : g.getNodes()) {
            final CardLayout cl = session.cardLayout(n.id);
            final int nw = Math.max(3, Math.round(CardLayout.W * scale));
            final int nh = Math.max(2, Math.round((cl != null ? cl.height : CardLayout.PICTURE_MIN) * scale));
            final int nx = boxX + 4 + Math.round((n.x - minX) * scale);
            final int ny = boxY + 4 + Math.round((n.y - minY) * scale);
            Hyb.rect(nx, ny, nw, nh, session.selected.contains(n.id) ? Hyb.GOLD : Hyb.FRAME);
        }

        // Current viewport rectangle
        final float zoom = Math.max(0.25f, Math.min(2.0f, g.getZoom()));
        final float viewLeft = (-canvasW / 2f - g.getPanX()) / zoom;
        final float viewTop = (-canvasH / 2f - g.getPanY()) / zoom;
        final float viewW = canvasW / zoom;
        final float viewH = canvasH / zoom;
        final int vx = Math.max(boxX + 1, boxX + 4 + Math.round((viewLeft - minX) * scale));
        final int vy = Math.max(boxY + 1, boxY + 4 + Math.round((viewTop - minY) * scale));
        final int vw = Math.max(4, Math.min(boxX + W - 1 - vx, Math.round(viewW * scale)));
        final int vh = Math.max(4, Math.min(boxY + H - 1 - vy, Math.round(viewH * scale)));
        Hyb.ring(vx, vy, vw, vh, 1, Hyb.SELECTION);
    }

    public boolean mouseClicked(final BoardSession session, final double mx, final double my) {
        if (mx < boxX || mx >= boxX + W || my < boxY || my >= boxY + H) return false;
        dragging = true;
        panTo(session, mx, my);
        return true;
    }

    public boolean mouseDragged(final BoardSession session, final double mx, final double my) {
        if (!dragging) return false;
        panTo(session, mx, my);
        return true;
    }

    private void panTo(final BoardSession session, final double mx, final double my) {
        final float[] world = worldCenterForMinimapClick(mx - boxX - 4, my - boxY - 4, minX, minY, scale);
        final Graph g = session.graph();
        final float zoom = Math.max(0.25f, Math.min(2.0f, g.getZoom()));
        g.setPanX(-world[0] * zoom);
        g.setPanY(-world[1] * zoom);
    }

    public static float[] worldCenterForMinimapClick(
            final double localX, final double localY, final float minX, final float minY, final float scale) {
        final float s = Math.max(1e-6f, scale);
        return new float[] { minX + (float) (localX / s), minY + (float) (localY / s) };
    }
}
