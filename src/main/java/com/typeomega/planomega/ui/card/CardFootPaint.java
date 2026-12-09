package com.typeomega.planomega.ui.card;

import com.typeomega.planomega.ui.theme.Fmt;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.util.Lang;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws the 1:1 GTNH Planner diagnostic foot bar ({@link CardFace.Foot}) and port hover tooltip.
 */
public final class CardFootPaint {

    private CardFootPaint() {}

    public static void drawFoot(final CardModel m, final CardLayout l, final int x, final int y) {
        if (l.footY < 0) return;
        final int fx = x + CardLayout.IN_RAIL_X;
        final int fy = y + l.footY;
        final int fw = CardFace.FOOT_W;
        final int fh = CardLayout.FOOT_H;

        if (m.hasStall()) {
            Hyb.rect(fx, fy, fw, fh, Hyb.mix(Hyb.RED_INK, Hyb.PICTURE, 0.25f));
            Hyb.ring(fx, fy, fw, fh, 1, Hyb.RED_INK);
            Hyb.text("STALLED: " + m.stall, fx + 5, fy + 4, Hyb.RED_INK);
            return;
        }

        final CardFace.Foot foot = m.foot;
        if (foot == null) {
            if (m.pinned) {
                Hyb.rect(fx, fy, fw, fh, Hyb.PICTURE);
                Hyb.ring(fx, fy, fw, fh, 1, Hyb.TILE_EDGE);
                Hyb.text(Lang.tr("planomega.card.pinned", m.node.machineConfig.getMachineCount()), fx + 5, fy + 4, Hyb.GOLD);
            }
            return;
        }

        final int toneColor = foot.tone().colour;
        Hyb.rect(fx, fy, fw, fh, Hyb.PICTURE);
        Hyb.ring(fx, fy, fw, fh, 1, Hyb.mix(toneColor, Hyb.TILE_EDGE, 0.45f));

        final int tx = fx + 2;
        final int ty = fy + 2;
        final int th = fh - 4;
        if (foot.fill() > 0) {
            Hyb.rect(tx, ty, foot.fill(), th, Hyb.mix(toneColor, Hyb.PICTURE, 0.32f));
        }
        if (foot.ghost() && foot.ghostWidth() > 0) {
            final int gx = tx + foot.ghostLeft();
            final int gCol = Hyb.mix(toneColor, Hyb.PICTURE, 0.16f);
            for (int sx = 0; sx < foot.ghostWidth(); sx += 4) {
                Hyb.rect(gx + sx, ty, Math.min(2, foot.ghostWidth() - sx), th, gCol);
            }
        }

        final int textY = fy + 4;
        int lx = fx + 5;
        if (!foot.word().isEmpty()) {
            Hyb.text(foot.word(), lx, textY, toneColor);
            lx += Hyb.width(foot.word()) + CardFace.FOOT_GAP;
        }
        if (!foot.say().isEmpty()) {
            Hyb.text(foot.say(), lx, textY, Hyb.INK);
        }
        if (!foot.frac().isEmpty()) {
            Hyb.textRight(foot.frac(), fx + fw - 5, textY, Hyb.INK);
        }
    }

    public static void drawPortTooltip(
            final CardModel.PortView p,
            final Fmt.RateUnit unit,
            final int px,
            final int py) {
        final List<String> lines = new ArrayList<>();
        final List<Integer> colors = new ArrayList<>();

        lines.add(p.name());
        colors.add(Hyb.INK);

        lines.add(Lang.tr(p.output() ? "planomega.port.output" : "planomega.port.input"));
        colors.add(p.output() ? Hyb.PRODUCT_INK : Hyb.SOURCE_INK);

        final String rateText = Fmt.rate(p.perSecond(), unit, p.isFluid());
        lines.add(Lang.tr(p.output() ? "planomega.port.produced" : "planomega.port.consumed", rateText));
        colors.add(Hyb.INK);

        lines.add(Lang.tr("planomega.port.tip_recipes"));
        colors.add(Hyb.MUTED);

        lines.add(Lang.tr("planomega.port.tip_uses"));
        colors.add(Hyb.MUTED);

        lines.add(Lang.tr("planomega.port.tip_connect"));
        colors.add(Hyb.GOLD);

        int maxW = 130;
        for (final String s : lines) maxW = Math.max(maxW, Hyb.width(s));
        final int boxW = maxW + 14;
        final int boxH = lines.size() * 11 + 10;

        Hyb.dropShadow(px, py, boxW, boxH);
        Hyb.bevel(px, py, boxW, boxH, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);

        int ly = py + 5;
        for (int i = 0; i < lines.size(); i++) {
            if (i == 3) {
                Hyb.rect(px + 5, ly, boxW - 10, 1, Hyb.SHADOW);
                ly += 3;
            }
            Hyb.text(lines.get(i), px + 7, ly, colors.get(i));
            ly += 11;
        }
    }
}
