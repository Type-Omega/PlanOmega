package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.flowchart.Drawer;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.ui.card.CardLayout;
import com.typeomega.planomega.ui.drawer.DrawerPaint;
import com.typeomega.planomega.ui.theme.Hyb;

/**
 * Canvas dot grid rendering and fit-to-view camera calculation for {@link BoardScreen}.
 */
public final class BoardViewport {

    private BoardViewport() {}

    public static void drawDotGrid(final Graph g, final int cx, final int cy, final int cw, final int ch) {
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

    public static void fitView(
            final BoardSession session,
            final int width,
            final int height,
            final int leftWidth,
            final int rightWidth) {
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
        final float cw = Math.max(100, width - leftWidth - rightWidth - 40);
        final float ch = Math.max(100, height - TopBar.HEIGHT - 40);
        final float rawZoom = Math.min(cw / Math.max(1, maxX - minX), ch / Math.max(1, maxY - minY));
        final float zoom = Math.max(0.35f, Math.min(1.25f, rawZoom));
        g.setZoom(zoom);
        g.setPanX(-((minX + maxX) / 2f) * zoom);
        g.setPanY(-((minY + maxY) / 2f) * zoom);
    }
}
