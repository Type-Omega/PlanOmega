/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/card/CardPaint.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui.card;

import com.typeomega.planomega.data.flowchart.PinRule;
import com.typeomega.planomega.ui.CardInlineEditor;
import com.typeomega.planomega.ui.gt.CircuitIcons;
import com.typeomega.planomega.ui.mui.GuiDraw;
import com.typeomega.planomega.ui.theme.Fmt;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.ui.theme.Icons;
import com.typeomega.planomega.util.Lang;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * Draws a recipe card in board space matching GTNH Planner's 1:1 visual layout.
 */
public final class CardPaint {

    public static final int SURFACE = Hyb.FRAME;
    public static final int EDGE = Hyb.RING;
    public static final int HAIR = Hyb.SHADOW;
    public static final String SET_COUNT = "(set count)";

    private CardPaint() {}

    public static void draw(
            final CardModel m,
            final CardLayout l,
            final Fmt.RateUnit unit,
            final boolean selected,
            final boolean hovered,
            final boolean unset,
            @Nullable final CardInlineEditor editor,
            final int x,
            final int y) {
        Hyb.dropShadow(x, y, CardLayout.W, l.height);
        Hyb.cardFrame(x, y, CardLayout.W, l.height);

        if (selected) {
            Hyb.ring(x, y, CardLayout.W, l.height, 2, Hyb.SELECTION);
        } else if (m.hasStall()) {
            Hyb.ring(x, y, CardLayout.W, l.height, 2, Hyb.RED_INK);
        } else if (m.frameEdgeColor != 0) {
            Hyb.ring(x, y, CardLayout.W, l.height, 1, m.frameEdgeColor);
        } else if (hovered) {
            Hyb.ring(x, y, CardLayout.W, l.height, 1, Hyb.LIT);
        }

        drawHeader(m, x, y);
        drawWell(m, l, unset, editor, x, y);
        drawRails(m, l, unit, editor, x, y);
        drawStrip(m, l, x, y);
        CardFootPaint.drawFoot(m, l, x, y);
    }

    private static void drawHeader(final CardModel m, final int x, final int y) {
        final int hx = x + CardLayout.PAD;
        final int hy = y + CardLayout.HEAD_Y;
        final int btn = 16;

        // ☰ Actions and ⚙ Settings buttons (1:1 with GTNH Planner header)
        Hyb.bevel(hx, hy + 2, btn, btn, Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
        Hyb.text("\u2630", hx + 4, hy + 6, Hyb.INK);

        final int gearX = hx + btn + 2;
        Hyb.bevel(gearX, hy + 2, btn, btn, Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
        final int[] gearPos = Icons.centred(gearX, hy + 2, btn, btn);
        Icons.gear(gearPos[0], gearPos[1], m.hasStall() ? Hyb.RED_INK : Hyb.MUTED);

        // Tier & Amps chips on the right
        int right = x + CardLayout.W - CardLayout.PAD;
        if (m.gregtech) {
            final Hyb.Tier t = Hyb.tier(m.tier);
            final int tw = Hyb.width(t.name()) + 10;
            final int tx = right - tw;
            Hyb.bevel(tx, hy + 1, tw, CardLayout.HEAD - 2, t.bg(), Hyb.mix(0xFFFFFFFF, t.bg(), 0.4f), t.border(), t.border(), 1);
            Hyb.text(t.name(), tx + 5, hy + 6, 1f, t.text(), false);
            if (t.underline()) {
                Hyb.rect(tx + 5, hy + 14, Hyb.width(t.name()), 1, t.text());
            }
            right = tx - 3;

            final String ampStr = m.amps + "A";
            final int aw = Hyb.width(ampStr) + 8;
            final int ax = right - aw;
            Hyb.bevel(ax, hy + 1, aw, CardLayout.HEAD - 2, t.bg(), Hyb.mix(0xFFFFFFFF, t.bg(), 0.4f), t.border(), t.border(), 1);
            Hyb.text(ampStr, ax + 4, hy + 6, 1f, t.text(), false);
            right = ax - 4;
        }

        // Machine name + dropdown chevron
        final int nameX = gearX + btn + 6;
        final int maxNameW = Math.max(20, right - nameX - 10);
        final String title = Hyb.fit(m.machineName, maxNameW);
        Hyb.text(title, nameX, hy + 6, Hyb.INK);
        Hyb.text("\u25BE", nameX + Hyb.width(title) + 3, hy + 6, Hyb.MUTED);

        // Header hairline
        Hyb.rect(x + 4, y + CardLayout.HEADER, CardLayout.W - 8, 1, Hyb.SHADOW);
    }

    private static void drawWell(
            final CardModel m,
            final CardLayout l,
            final boolean unset,
            @Nullable final CardInlineEditor editor,
            final int x,
            final int y) {
        final int wx = x + CardLayout.WELL_X;
        final int wy = y + CardLayout.RAILS_Y;
        final int ww = CardLayout.WELL_W;
        final int wh = l.railsH;
        Hyb.well(wx, wy, ww, wh, Hyb.PICTURE, Hyb.SHADOW, Hyb.HIGHLIGHT);

        final int picX = wx + (ww - CardLayout.ITEM) / 2;
        final int picY = wy + 10;
        if (!m.machineStack.isEmpty()) {
            Hyb.item(m.machineStack, picX, picY, CardLayout.ITEM, 0);
        }

        if (m.circuit >= 0) {
            final var pose = GuiDraw.graphics().pose();
            pose.pushPose();
            pose.translate(0, 0, 200);
            CircuitIcons.draw(m.circuit, wx + 3, wy + 3, CardLayout.CIRCUIT);
            pose.popPose();
        }

        final PinRule rule = PinRule.of(m.node);
        final String countStr = "\u00D7" + Fmt.machines(m.machines);
        final int countColor = m.pinned ? Hyb.GOLD : Hyb.INK;
        final int countY = wy + CardLayout.PICTURE + CardLayout.COUNT_GAP;
        Hyb.textCentered(countStr, wx + ww / 2f, countY, countColor);

        final int ctrlY = countY + 12;
        final boolean editingCount = editor != null && editor.isEditingCount(m.node.id);
        if (rule == PinRule.ANY && !editingCount) {
            final String label = unset ? Lang.tr("planomega.card.set_count") : Lang.tr("planomega.card.rule.any");
            Hyb.textCentered(label, wx + ww / 2f, ctrlY + 1, unset ? Hyb.MUTED : Hyb.INK);
        } else {
            final String ruleWord = rule == PinRule.ANY
                    ? Lang.tr("planomega.card.rule.up_to")
                    : Lang.tr("planomega.card.rule." + rule.name().toLowerCase(java.util.Locale.ROOT));
            final String valStr = editingCount
                    ? editor.buffer() + "_"
                    : CardFace.setText(m.node.machineConfig.getMachineCount());
            final int rw = Hyb.width(ruleWord);
            final int boxW = Math.max(24, Hyb.width(valStr) + 8);
            final int totalW = rw + 4 + boxW;
            final int rx = wx + (ww - totalW) / 2;
            Hyb.text(ruleWord, rx, ctrlY + 2, Hyb.MUTED);
            final int bx = rx + rw + 4;
            Hyb.bevel(bx, ctrlY, boxW, 12, Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO,
                    editingCount ? Hyb.GOLD : Hyb.KEY_EDGE, 1);
            Hyb.textCentered(valStr, bx + boxW / 2f, ctrlY + 2, editingCount ? Hyb.GOLD : Hyb.INK);
        }
    }

    private static void drawRails(
            final CardModel m,
            final CardLayout l,
            final Fmt.RateUnit unit,
            @Nullable final CardInlineEditor editor,
            final int x,
            final int y) {
        for (int i = 0; i < m.inputs.size(); i++) {
            drawPortRow(m, m.inputs.get(i), m.inputTones.get(i), unit, editor,
                    x + CardLayout.IN_RAIL_X, y + l.inputRowY(i), false);
        }
        if (l.powerRowY >= 0) {
            drawPowerRow(m.euPerTick, x + CardLayout.IN_RAIL_X, y + l.powerRowY);
        }
        for (int i = 0; i < m.outputs.size(); i++) {
            drawPortRow(m, m.outputs.get(i), m.outputTones.get(i), unit, editor,
                    x + CardLayout.OUT_RAIL_X, y + l.outputRowY(i), true);
        }
    }

    private static void drawPortRow(
            final CardModel m,
            final CardModel.PortView p,
            @Nullable final CardFace.Tone reasonTone,
            final Fmt.RateUnit unit,
            @Nullable final CardInlineEditor editor,
            final int rx,
            final int ry,
            final boolean rightAlign) {
        final int bx = rx;
        final int by = ry + CardLayout.BOX_Y;
        final int bw = CardLayout.RAIL_W;
        final int bh = CardLayout.BOX_H;

        Hyb.tile(bx, by, bw, bh);
        if (reasonTone != null) {
            final int[] stripes = CardFace.stripes(reasonTone);
            Hyb.rect(bx + 1, by + 1, bw - 2, bh - 2, stripes[0]);
            for (int sy = 2; sy < bh - 2; sy += 4) {
                Hyb.rect(bx + 1, by + sy, bw - 2, 1, stripes[1]);
            }
            Hyb.ring(bx, by, bw, bh, 1, reasonTone.colour);
        } else if (!p.wired()) {
            final int tint = p.output() ? Hyb.PRODUCT_INK : Hyb.SOURCE_INK;
            Hyb.ring(bx, by, bw, bh, 1, Hyb.mix(tint, Hyb.FRAME, 0.45f));
        }

        final int iconX = rightAlign ? rx + CardLayout.RAIL_W - CardLayout.ICON_X - CardLayout.ICON : rx + CardLayout.ICON_X;
        final int iconY = ry + CardLayout.ICON_Y;
        Hyb.icon(p.item(), p.fluid(), iconX, iconY, CardLayout.ICON, 0);

        final int tx = rightAlign ? rx + 4 : rx + CardLayout.TEXT_X;
        final String rateNum = Fmt.compact(p.perSecond() * unit.perSecond);
        final String unitStr = (p.isFluid() ? " L" : "") + unit.suffix;
        final String name = Hyb.fit(p.name() + (p.chance() < 0.999f ? " " + Math.round(p.chance() * 100) + "%" : ""), CardLayout.TEXT_W);
        final int rateColor = p.wired() ? Hyb.INK : (p.output() ? Hyb.PRODUCT_INK : Hyb.SOURCE_INK);

        if (rightAlign) {
            final int rightEdge = rx + CardLayout.RAIL_W - CardLayout.ICON - CardLayout.ICON_X - 4;
            final int uw = Hyb.width(unitStr);
            Hyb.textRight(unitStr, rightEdge, ry + 4, Hyb.MUTED);
            Hyb.textRight(rateNum, rightEdge - uw - 2, ry + 3, rateColor);
            Hyb.textRight(name, rightEdge, ry + 15, Hyb.MUTED);
        } else {
            Hyb.text(rateNum, tx, ry + 3, rateColor);
            Hyb.text(unitStr, tx + Hyb.width(rateNum) + 2, ry + 4, Hyb.MUTED);
            Hyb.text(name, tx, ry + 15, Hyb.MUTED);
        }

        // Inline [~] [Set] controls at bottom of unwired ports (1:1 with GTNH Planner)
        if (!p.wired()) {
            final int cy = ry + CardLayout.ROW - CardLayout.CTRL_H - 3;
            final boolean hasTarget = p.targetRate() > 0;
            final boolean editing = editor != null && editor.isEditingPort(m.node.id, p.index(), p.output());
            Hyb.bevel(tx, cy, CardLayout.CTRL_KEY, CardLayout.CTRL_H, Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO,
                    hasTarget ? Hyb.GOLD : Hyb.KEY_EDGE, 1);
            Hyb.textCentered(hasTarget ? "=" : "~", tx + CardLayout.CTRL_KEY / 2f, cy + 1,
                    hasTarget ? Hyb.GOLD : Hyb.MUTED);

            final int sbx = tx + CardLayout.CTRL_KEY + CardLayout.CTRL_GAP;
            final String setLabel = editing
                    ? editor.buffer() + "_"
                    : (hasTarget ? Fmt.compact(p.targetRate() * unit.perSecond) : Lang.tr("planomega.port.set"));
            Hyb.bevel(sbx, cy, CardLayout.CTRL_BOX, CardLayout.CTRL_H, Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO,
                    editing ? Hyb.GOLD : Hyb.KEY_EDGE, 1);
            Hyb.textCentered(Hyb.fit(setLabel, CardLayout.CTRL_BOX - 4),
                    sbx + CardLayout.CTRL_BOX / 2f, cy + 1,
                    editing || hasTarget ? Hyb.GOLD : Hyb.MUTED);
        }
    }

    private static void drawPowerRow(final long euPerTick, final int rx, final int ry) {
        Hyb.tile(rx, ry + CardLayout.BOX_Y, CardLayout.RAIL_W, CardLayout.BOX_H);
        final int iconX = rx + CardLayout.ICON_X;
        final int iconY = ry + CardLayout.ICON_Y;
        Hyb.well(iconX, iconY, CardLayout.ICON, CardLayout.ICON, Hyb.PICTURE, Hyb.SHADOW, Hyb.HIGHLIGHT);
        Hyb.text("\u26A1", iconX + 12, iconY + 11, Hyb.ENERGY);

        final int tx = rx + CardLayout.TEXT_X;
        Hyb.text(Fmt.power(euPerTick) + " EU/t", tx, ry + 7, Hyb.ENERGY);
        Hyb.text(Lang.tr("planomega.card.power"), tx, ry + 21, Hyb.ENERGY_TAIL);
    }

    private static void drawStrip(final CardModel m, final CardLayout l, final int x, final int y) {
        int cx = x + CardLayout.PAD;
        final int cy = y + l.stripY + 2;
        if (m.usesHeat) {
            final boolean cold = m.coilHeat > 0 && m.coilHeat < m.recipeHeat;
            final String label = (m.coilHeat > 0 ? m.coilHeat : m.recipeHeat) + "K";
            final int w = Hyb.width(label) + 10;
            Hyb.bevel(cx, cy, w, CardLayout.CHIP, cold ? 0xFF4A2020 : Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
            Hyb.text(label, cx + 5, cy + 5, cold ? Hyb.RED_INK : Hyb.AMBER_INK);
            cx += w + 4;
        }
        if (m.parallels > 1) {
            final String label = Lang.tr("planomega.card.parallel", m.parallels);
            final int w = Hyb.width(label) + 10;
            Hyb.bevel(cx, cy, w, CardLayout.CHIP, Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
            Hyb.text(label, cx + 5, cy + 5, Hyb.SELECTION);
        }
    }

    public static void drawHoverPopup(final CardModel m, final int px, final int py) {
        final List<String> lines = new java.util.ArrayList<>();
        lines.add(m.machineName);
        if (m.gregtech) {
            lines.add("Tier: " + m.tier + " (" + m.amps + "A)");
        }
        lines.add("Duration: " + m.durationTicks + " ticks (" + String.format("%.2fs", m.durationTicks / 20.0) + ")");
        if (m.euPerTick > 0) {
            lines.add("Power: " + Fmt.power(m.euPerTick) + " EU/t");
        }
        if (m.usesHeat) {
            lines.add("Heat: " + m.recipeHeat + "K" + (m.coilHeat > 0 ? " (Coil: " + m.coilHeat + "K)" : ""));
        }
        if (m.parallels > 1) {
            lines.add("Parallels: " + m.parallels + "x");
        }
        int maxW = 80;
        for (final String s : lines) maxW = Math.max(maxW, Hyb.width(s));
        final int boxW = maxW + 12;
        final int boxH = lines.size() * 11 + 8;
        Hyb.dropShadow(px, py, boxW, boxH);
        Hyb.bevel(px, py, boxW, boxH, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);
        for (int i = 0; i < lines.size(); i++) {
            Hyb.text(lines.get(i), px + 6, py + 4 + i * 11, i == 0 ? Hyb.GOLD : Hyb.INK);
        }
    }

    public static void drawLod(
            final CardModel m,
            final CardLayout l,
            final boolean selected,
            final boolean hovered,
            final int x,
            final int y) {
        Hyb.dropShadow(x, y, CardLayout.W, l.height);
        Hyb.cardFrame(x, y, CardLayout.W, l.height);
        if (selected) Hyb.ring(x, y, CardLayout.W, l.height, 2, Hyb.SELECTION);
        else if (m.hasStall()) Hyb.ring(x, y, CardLayout.W, l.height, 2, Hyb.RED_INK);
        else if (hovered) Hyb.ring(x, y, CardLayout.W, l.height, 1, Hyb.LIT);

        final int iconSize = 48;
        final int ix = x + (CardLayout.W - iconSize) / 2;
        final int iy = y + Math.max(10, (l.height - iconSize) / 2 - 12);
        if (!m.machineStack.isEmpty()) Hyb.item(m.machineStack, ix, iy, iconSize, 0);
        final String countStr = "\u00D7" + Fmt.machines(m.machines);
        Hyb.textCentered(countStr, x + CardLayout.W / 2f, iy + iconSize + 6, m.pinned ? Hyb.GOLD : Hyb.INK);
        CardFootPaint.drawFoot(m, l, x, y);
    }
}
