package com.typeomega.planomega.ui;

import com.typeomega.planomega.api.PlanAPI;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Plan;
import com.typeomega.planomega.data.flowchart.Serializer;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.util.Lang;
import org.lwjgl.glfw.GLFW;

/**
 * Top-bar {@code Share} modal for copying share codes and importing plans from clipboard.
 */
public final class ShareModal {

    private boolean open;
    private String status = "";
    private int statusColor = Hyb.MUTED;
    private int boxX, boxY, boxW, boxH;
    private int copyX, copyY, copyW, copyH;
    private int importX, importY, importW, importH;
    private int closeX, closeY;

    public boolean isOpen() {
        return open;
    }

    public void toggle() {
        open = !open;
        status = "";
    }

    public void close() {
        open = false;
    }

    public void draw(final BoardSession session, final int width, final int height, final int mx, final int my) {
        if (!open) return;
        boxW = 300;
        boxH = 104;
        boxX = Math.max(8, (width - boxW) / 2);
        boxY = Math.max(TopBar.HEIGHT + 8, (height - boxH) / 2);

        Hyb.dropShadow(boxX, boxY, boxW, boxH);
        Hyb.bevel(boxX, boxY, boxW, boxH, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);

        Hyb.text(Lang.tr("planomega.share.title"), boxX + 10, boxY + 8, Hyb.GOLD);
        closeX = boxX + boxW - 20;
        closeY = boxY + 4;
        Hyb.text("\u00D7", closeX + 4, boxY + 7, Hyb.MUTED);

        final String preview = Hyb.fit(Serializer.encodeShared(session.graph()), boxW - 24);
        Hyb.well(boxX + 10, boxY + 26, boxW - 20, 20, Hyb.PICTURE, Hyb.SHADOW, Hyb.HIGHLIGHT);
        Hyb.text(preview, boxX + 14, boxY + 32, Hyb.MUTED);

        copyW = 132;
        copyH = 18;
        copyX = boxX + 10;
        copyY = boxY + 54;
        final boolean hovCopy = mx >= copyX && mx < copyX + copyW && my >= copyY && my < copyY + copyH;
        Hyb.bevel(copyX, copyY, copyW, copyH, hovCopy ? Hyb.KEY_HOVER : Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
        Hyb.textCentered(Lang.tr("planomega.share.copy"), copyX + copyW / 2f, copyY + 5, Hyb.INK);

        importW = 132;
        importH = 18;
        importX = boxX + boxW - importW - 10;
        importY = boxY + 54;
        final boolean hovImp = mx >= importX && mx < importX + importW && my >= importY && my < importY + importH;
        Hyb.bevel(importX, importY, importW, importH, hovImp ? Hyb.KEY_HOVER : Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
        Hyb.textCentered(Lang.tr("planomega.share.import"), importX + importW / 2f, importY + 5, Hyb.INK);

        if (!status.isEmpty()) {
            Hyb.text(Hyb.fit(status, boxW - 20), boxX + 10, boxY + 82, statusColor);
        }
    }

    public boolean mouseClicked(final BoardSession session, final double mx, final double my) {
        if (!open) return false;
        if (mx < boxX || mx >= boxX + boxW || my < boxY || my >= boxY + boxH) {
            close();
            return true;
        }
        if (mx >= closeX && mx < closeX + 14 && my >= closeY && my < closeY + 14) {
            close();
            return true;
        }
        if (mx >= copyX && mx < copyX + copyW && my >= copyY && my < copyY + copyH) {
            PlanAPI.copyToClipboard(session.graph());
            status = Lang.tr("planomega.share.copied");
            statusColor = Hyb.OK_INK;
            return true;
        }
        if (mx >= importX && mx < importX + importW && my >= importY && my < importY + importH) {
            final Graph imported = PlanAPI.importFromClipboard();
            if (imported == null) {
                status = Lang.tr("planomega.share.invalid");
                statusColor = Hyb.RED_INK;
            } else {
                final Plan plan = Plan.getInstance();
                if (imported.getName().isBlank()) imported.setName(plan.nextDefaultName());
                plan.getGraphs().add(imported);
                session.switchSlot(plan.getGraphs().size() - 1);
                PlanAPI.save();
                status = Lang.tr("planomega.share.imported", imported.getName());
                statusColor = Hyb.OK_INK;
            }
            return true;
        }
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
