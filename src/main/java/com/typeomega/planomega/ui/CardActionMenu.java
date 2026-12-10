package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.util.Lang;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * Compact card header {@code ☰} action menu (auto-connect, disconnect, cycle pin, delete).
 */
public final class CardActionMenu {

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(final double mx, final double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    @Nullable
    private UUID nodeId;
    private int screenX, screenY;
    private final List<Hit> hits = new ArrayList<>();

    public boolean isOpen() {
        return nodeId != null;
    }

    public void open(final UUID nodeId, final int x, final int y) {
        this.nodeId = nodeId;
        this.screenX = x;
        this.screenY = y;
    }

    public void close() {
        this.nodeId = null;
        this.hits.clear();
    }

    public void draw(
            final BoardSession session,
            final int cx,
            final int cy,
            final int cw,
            final int ch,
            final int mx,
            final int my,
            final java.util.function.Consumer<UUID> onReplaceRecipe) {
        hits.clear();
        if (nodeId == null) return;
        final Node n = session.graph().nodes.get(nodeId);
        if (n == null) {
            close();
            return;
        }
        final String[] labels = {
            Lang.tr("planomega.ctx.clone"),
            Lang.tr("planomega.ctx.replace_recipe"),
            Lang.tr("planomega.ctx.auto_connect"),
            Lang.tr("planomega.ctx.disconnect_port"),
            Lang.tr("planomega.ctx.delete")
        };
        final UUID targetId = nodeId;
        final Runnable[] actions = {
            () -> session.cloneNode(targetId),
            () -> onReplaceRecipe.accept(targetId),
            () -> session.autoConnectNode(targetId),
            () -> session.disconnectAllEdges(targetId),
            () -> session.deleteNode(targetId)
        };

        final int bw = 152;
        final int rowH = 16;
        final int bh = labels.length * rowH + 6;
        final int px = Math.max(cx + 4, Math.min(cx + cw - bw - 4, screenX));
        final int py = Math.max(cy + 4, Math.min(cy + ch - bh - 4, screenY));
        Hyb.dropShadow(px, py, bw, bh);
        Hyb.bevel(px, py, bw, bh, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);

        for (int i = 0; i < labels.length; i++) {
            final int ry = py + 3 + i * rowH;
            final boolean hov = mx >= px + 2 && mx < px + bw - 2 && my >= ry && my < ry + rowH;
            if (hov) Hyb.rect(px + 2, ry, bw - 4, rowH, Hyb.KEY_HOVER);
            Hyb.text(Hyb.fit(labels[i], bw - 12), px + 6, ry + 4, i == 4 ? Hyb.RED_INK : Hyb.INK);
            hits.add(new Hit(px + 2, ry, bw - 4, rowH, actions[i]));
        }
    }

    public boolean mouseClicked(final double mx, final double my) {
        if (nodeId == null) return false;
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
