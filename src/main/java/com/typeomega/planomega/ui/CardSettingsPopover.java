package com.typeomega.planomega.ui;

import com.typeomega.planomega.api.RecipePropertyAPI;
import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.provider.GTCEuCoils;
import com.typeomega.planomega.data.provider.GTKeys;
import com.typeomega.planomega.ui.card.CardLayout;
import com.typeomega.planomega.ui.card.CardModel;
import com.typeomega.planomega.ui.theme.Fmt;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.util.Lang;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * 2-column Card Settings & Formulas popover opened from a card's {@code ⚙} header button.
 */
public final class CardSettingsPopover {

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(final double mx, final double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    @Nullable
    private UUID nodeId;
    private int px, py, pw, ph;
    private final List<Hit> hits = new ArrayList<>();

    public boolean isOpen() {
        return nodeId != null;
    }

    public void open(final UUID nodeId) {
        this.nodeId = nodeId;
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
            final float zoom,
            final float panX,
            final float panY,
            final int mx,
            final int my) {
        hits.clear();
        if (nodeId == null) return;
        final Node n = session.graph().nodes.get(nodeId);
        final CardModel cm = session.cardModel(nodeId);
        if (n == null || cm == null) {
            close();
            return;
        }

        pw = 286;
        ph = cm.usesHeat ? 132 : 108;
        final int sx = Math.round(cx + cw / 2f + panX + (n.x + 24) * zoom);
        final int sy = Math.round(cy + ch / 2f + panY + (n.y + CardLayout.HEADER) * zoom);
        px = Math.max(cx + 4, Math.min(cx + cw - pw - 4, sx));
        py = Math.max(cy + 4, Math.min(cy + ch - ph - 4, sy));

        Hyb.dropShadow(px, py, pw, ph);
        Hyb.bevel(px, py, pw, ph, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);

        final int midX = px + pw / 2;
        Hyb.rect(midX, py + 6, 1, ph - 12, Hyb.SHADOW);

        // Left column: Settings
        Hyb.text(Lang.tr("planomega.settings.tab.card"), px + 8, py + 7, Hyb.INK);
        int ly = py + 22;
        final boolean multi = n.machineConfig.getBoolean(Settings.GT_MULTIBLOCK.key());
        final int curPar = Math.max(1, n.machineConfig.getInt(Settings.PARALLELS.key()));
        if (multi) {
            Hyb.text(Lang.tr("planomega.settings.parallels"), px + 8, ly, Hyb.MUTED);
            ly += 11;
            int bx = px + 8;
            for (final int p : new int[] { 1, 4, 16, 64, 256 }) {
                final String lbl = String.valueOf(p);
                final int bw = Hyb.width(lbl) + 8;
                drawBtn(bx, ly, bw, 14, lbl, curPar == p, mx, my, () -> session.edit(() ->
                        n.machineConfig.settings.put(Settings.PARALLELS.key(), p)));
                bx += bw + 3;
            }
            ly += 19;
        }

        final boolean perf = n.machineConfig.getBoolean(Settings.PERFECT_OC.key());
        drawBtn(px + 8, ly, 124, 15,
                Lang.tr("planomega.settings.perfect_oc") + ": " + Lang.tr(perf ? "planomega.toggle.on" : "planomega.toggle.off"),
                perf, mx, my,
                () -> session.edit(() -> n.machineConfig.settings.put(Settings.PERFECT_OC.key(), !perf)));
        ly += 20;

        if (cm.usesHeat) {
            Hyb.text(Lang.tr("planomega.settings.coil_heat"), px + 8, ly, Hyb.MUTED);
            ly += 11;
            final int curHeat = n.machineConfig.getInt(Settings.MACHINE_HEAT.key());
            drawBtn(px + 8, ly, 124, 15, curHeat > 0 ? curHeat + "K" : "None", curHeat > 0, mx, my, () -> session.edit(() -> {
                int next = GTCEuCoils.ALL.get(0).temperature();
                for (int i = 0; i < GTCEuCoils.ALL.size(); i++) {
                    if (GTCEuCoils.ALL.get(i).temperature() > curHeat) {
                        next = GTCEuCoils.ALL.get(i).temperature();
                        break;
                    }
                    if (i == GTCEuCoils.ALL.size() - 1) next = GTCEuCoils.ALL.get(0).temperature();
                }
                n.machineConfig.settings.put(Settings.MACHINE_HEAT.key(), next);
            }));
        }

        // Right column: Formulas
        final int rx = midX + 8;
        Hyb.text(Lang.tr("planomega.settings.formulas"), rx, py + 7, Hyb.INK);
        final int baseTicks = (int) n.properties.getOrDefault(RecipePropertyAPI.DURATION_TICKS, 20);
        final long baseEu = Math.max(0L, (long) n.properties.getOrDefault(GTKeys.EU_PER_TICK, 0L));
        final double craftsSec = (20.0 / Math.max(1, cm.durationTicks)) * Math.max(1, cm.parallels);
        int fy = py + 22;
        Hyb.text(cm.tier + " (" + cm.amps + "A)", rx, fy, Hyb.GOLD); fy += 12;
        Hyb.text("Base: " + baseTicks + "t · " + Fmt.power(baseEu), rx, fy, Hyb.MUTED); fy += 12;
        Hyb.text("OC: " + cm.durationTicks + "t (" + Fmt.compact(cm.durationTicks / 20.0) + "s)", rx, fy, Hyb.INK); fy += 12;
        Hyb.text("EU/t: " + Fmt.power(cm.euPerTick), rx, fy, Hyb.ENERGY); fy += 12;
        Hyb.text("Rate: " + Fmt.compact(craftsSec) + "/s", rx, fy, Hyb.INK);
    }

    public boolean mouseClicked(final double mx, final double my) {
        if (nodeId == null) return false;
        for (final Hit h : hits) {
            if (h.contains(mx, my)) {
                h.action().run();
                return true;
            }
        }
        if (mx >= px && mx < px + pw && my >= py && my < py + ph) return true;
        close();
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
