package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Plan;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.util.Lang;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.glfw.GLFW;

/**
 * Right-click plan tab menu (Rename, Duplicate, Delete) and compact inline rename modal.
 */
public final class PlanTabMenu {

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(final double mx, final double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private int menuSlot = -1;
    private int menuX, menuY;
    private int renameSlot = -1;
    private String renameText = "";
    private int modalX, modalY, modalW, modalH;
    private int saveX, saveY, saveW, saveH;
    private int cancelX, cancelY, cancelW, cancelH;
    private final List<Hit> hits = new ArrayList<>();

    public boolean isOpen() {
        return menuSlot >= 0 || renameSlot >= 0;
    }

    public boolean isRenaming() {
        return renameSlot >= 0;
    }

    public void openMenu(final int slotIndex, final int x, final int y) {
        this.renameSlot = -1;
        this.menuSlot = slotIndex;
        this.menuX = x;
        this.menuY = y;
    }

    public void close() {
        this.menuSlot = -1;
        this.renameSlot = -1;
        this.hits.clear();
    }

    private void openRename(final int slotIndex) {
        final List<Graph> graphs = Plan.getInstance().getGraphs();
        if (slotIndex < 0 || slotIndex >= graphs.size()) return;
        this.menuSlot = -1;
        this.renameSlot = slotIndex;
        this.renameText = graphs.get(slotIndex).getName();
    }

    public void draw(final BoardSession session, final int width, final int height, final int mx, final int my) {
        hits.clear();
        if (menuSlot >= 0) {
            final int bw = 128;
            final int rowH = 16;
            final int bh = 3 * rowH + 6;
            final int px = Math.max(4, Math.min(width - bw - 4, menuX));
            final int py = Math.max(TopBar.HEIGHT, Math.min(height - bh - 4, menuY));
            Hyb.dropShadow(px, py, bw, bh);
            Hyb.bevel(px, py, bw, bh, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);

            final int slot = menuSlot;
            final String[] labels = {
                Lang.tr("planomega.plan.rename"),
                Lang.tr("planomega.plan.duplicate"),
                Lang.tr("planomega.plan.delete")
            };
            final Runnable[] actions = {
                () -> openRename(slot),
                () -> {
                    close();
                    session.duplicatePlan(slot);
                },
                () -> {
                    close();
                    session.deletePlan(slot);
                }
            };
            for (int i = 0; i < labels.length; i++) {
                final int ry = py + 3 + i * rowH;
                final boolean hov = mx >= px + 2 && mx < px + bw - 2 && my >= ry && my < ry + rowH;
                if (hov) Hyb.rect(px + 2, ry, bw - 4, rowH, Hyb.KEY_HOVER);
                Hyb.text(Hyb.fit(labels[i], bw - 12), px + 6, ry + 4, i == 2 ? Hyb.RED_INK : Hyb.INK);
                hits.add(new Hit(px + 2, ry, bw - 4, rowH, actions[i]));
            }
        } else if (renameSlot >= 0) {
            modalW = 240;
            modalH = 74;
            modalX = Math.max(8, (width - modalW) / 2);
            modalY = Math.max(TopBar.HEIGHT + 8, (height - modalH) / 2);
            Hyb.dropShadow(modalX, modalY, modalW, modalH);
            Hyb.bevel(modalX, modalY, modalW, modalH, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);

            Hyb.text(Lang.tr("planomega.plan.rename_title"), modalX + 8, modalY + 7, Hyb.GOLD);
            Hyb.well(modalX + 8, modalY + 21, modalW - 16, 18, Hyb.PICTURE, Hyb.SHADOW, Hyb.HIGHLIGHT);
            Hyb.text(Hyb.fit(renameText + "_", modalW - 24), modalX + 12, modalY + 26, Hyb.INK);

            saveW = 72;
            saveH = 18;
            saveX = modalX + modalW - saveW - 8;
            saveY = modalY + modalH - saveH - 8;
            final boolean hovSave = mx >= saveX && mx < saveX + saveW && my >= saveY && my < saveY + saveH;
            Hyb.bevel(saveX, saveY, saveW, saveH, hovSave ? Hyb.KEY_HOVER : Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
            Hyb.textCentered(Lang.tr("planomega.ui.save"), saveX + saveW / 2f, saveY + 5, Hyb.INK);

            cancelW = 72;
            cancelH = 18;
            cancelX = saveX - cancelW - 6;
            cancelY = saveY;
            final boolean hovCancel = mx >= cancelX && mx < cancelX + cancelW && my >= cancelY && my < cancelY + cancelH;
            Hyb.bevel(cancelX, cancelY, cancelW, cancelH, hovCancel ? Hyb.KEY_HOVER : Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
            Hyb.textCentered(Lang.tr("planomega.ui.cancel"), cancelX + cancelW / 2f, cancelY + 5, Hyb.MUTED);
        }
    }

    public boolean mouseClicked(final BoardSession session, final double mx, final double my) {
        if (menuSlot >= 0) {
            for (final Hit hit : hits) {
                if (hit.contains(mx, my)) {
                    hit.action().run();
                    return true;
                }
            }
            close();
            return false;
        }
        if (renameSlot >= 0) {
            if (mx >= saveX && mx < saveX + saveW && my >= saveY && my < saveY + saveH) {
                final int slot = renameSlot;
                final String text = renameText;
                close();
                session.renamePlan(slot, text);
                return true;
            }
            if (mx >= cancelX && mx < cancelX + cancelW && my >= cancelY && my < cancelY + cancelH) {
                close();
                return true;
            }
            if (mx < modalX || mx >= modalX + modalW || my < modalY || my >= modalY + modalH) {
                close();
            }
            return true;
        }
        return false;
    }

    public boolean keyPressed(final BoardSession session, final int keyCode) {
        if (renameSlot < 0 && menuSlot < 0) return false;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (renameSlot >= 0) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (!renameText.isEmpty()) renameText = renameText.substring(0, renameText.length() - 1);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                final int slot = renameSlot;
                final String text = renameText;
                close();
                session.renamePlan(slot, text);
                return true;
            }
            return true;
        }
        return false;
    }

    public boolean charTyped(final char codePoint) {
        if (renameSlot < 0) return false;
        if (!Character.isISOControl(codePoint) && renameText.length() < 48) {
            renameText += codePoint;
        }
        return true;
    }
}
