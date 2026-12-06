/*
 * Portions of this file are ported/adapted from GTNH Planner (MIT License).
 * Copyright (c) 2026 Sbancuz — https://github.com/jackwrichards/gtnh-planner-mod
 */
package com.typeomega.planomega.client.ui;

import com.typeomega.planomega.model.ProcessNode;
import com.typeomega.planomega.model.RecipeNode;
import com.typeomega.planomega.solver.OverclockCalculator;
import com.typeomega.planomega.solver.OverclockCalculator.OverclockSpec;

/**
 * Shared geometry and hit-rect calculator for GTNH-Planner-style machine cards
 * and compact Sink/Source drawer cards.
 *
 * // EN: Computes exact pixel rects for header buttons, machine dropdown, tier/amp badges, ports, and well.
 * // PT: Calcula retângulos exatos em pixels para botões do cabeçalho, seletor de máquina, selos, portas e poço central.
 * // ZH: 计算卡片标题栏按钮、机器下拉框、电压/电流徽章、端口和中心机器槽的精确像素区域。
 */
public final class CardLayout {

    // Machine card dimensions (GUI pixels)
    public static final int W = 360;
    public static final int PAD = 6;
    public static final int HEAD_Y = 6;
    public static final int HEAD = 20;
    public static final int HEADER = HEAD_Y * 2 + HEAD; // 32

    public static final int ROW = 42;
    public static final int ICON = 32;
    public static final int ICON_X = 3;
    public static final int ICON_Y = (ROW - ICON) / 2;
    public static final int RAIL_W = 114;
    public static final int TEXT_X = ICON_X + ICON + 4;
    public static final int TEXT_W = RAIL_W - TEXT_X - 3;
    public static final int BOX_Y = 1;
    public static final int BOX_H = ROW - 2;

    public static final int RAILS_Y = HEADER + 6; // 38
    public static final int IN_RAIL_X = 4;
    public static final int OUT_RAIL_X = W - 4 - RAIL_W; // 242
    public static final int PICTURE_X = IN_RAIL_X + RAIL_W; // 118
    public static final int PICTURE_W = OUT_RAIL_X - PICTURE_X; // 124
    public static final int WELL_X = PICTURE_X + 4; // 122
    public static final int WELL_W = PICTURE_W - 8; // 116
    public static final int PICTURE = 76;
    public static final int PICTURE_MIN = 128;
    public static final int CIRCUIT = 22;

    public static final int CHIP_H = 18;
    public static final int STRIP_PAD = 6;

    // Header controls
    public static final int MENU_X = 6;
    public static final int PIN_X = MENU_X + HEAD + 2; // 28
    public static final int GEAR_X = PIN_X + HEAD + 2; // 50
    public static final int NAME_X = GEAR_X + HEAD + 4; // 74
    public static final int TIER_W = 38;
    public static final int AMPS_W = 42;
    public static final int TIER_X = W - PAD - TIER_W; // 316
    public static final int AMPS_X = TIER_X - 2 - AMPS_W; // 272

    // Sink / Source compact drawer dimensions
    public static final int DRAWER_W = 204;
    public static final int DRAWER_H = 84;
    public static final int DRAWER_COLLAPSED_H = 22;
    public static final int DRAWER_HEAD_H = 18;

    public record Rect(int x, int y, int w, int h) {
        public boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    public final int railsH;
    public final int powerRowY;
    public final boolean powerOnRight;
    public final int stripY;
    public final boolean hasStrip;
    public final int height;

    private CardLayout(int railsH, int powerRowY, boolean powerOnRight, int stripY, boolean hasStrip, int height) {
        this.railsH = railsH;
        this.powerRowY = powerRowY;
        this.powerOnRight = powerOnRight;
        this.stripY = stripY;
        this.hasStrip = hasStrip;
        this.height = height;
    }

    public static CardLayout compute(ProcessNode node) {
        OverclockSpec oc = OverclockCalculator.compute(node);
        boolean hasPower = Math.abs(oc.effectiveEut()) > 0;
        boolean generator = node.eut() < 0;

        int inCount = node.inputs().size() + (hasPower && !generator ? 1 : 0);
        int outCount = node.outputs().size() + (hasPower && generator ? 1 : 0);
        int rows = Math.max(inCount, outCount);
        int railsH = Math.max(PICTURE_MIN, rows * ROW);

        int powerRowY = -1;
        if (hasPower) {
            int idx = generator ? node.outputs().size() : node.inputs().size();
            powerRowY = RAILS_Y + idx * ROW;
        }

        boolean hasStrip = (node instanceof RecipeNode r && (r.coilTier() != null || r.parallelCount() > 1));
        int stripY = RAILS_Y + railsH + 4;
        int height = hasStrip ? stripY + CHIP_H + STRIP_PAD : RAILS_Y + railsH + 6;
        return new CardLayout(railsH, powerRowY, generator, stripY, hasStrip, height);
    }

    public static int visualWidth(ProcessNode node) {
        return node.isExternalIo() ? DRAWER_W : W;
    }

    public static int visualHeight(ProcessNode node, boolean collapsed) {
        if (node.isExternalIo()) {
            return collapsed ? DRAWER_COLLAPSED_H : DRAWER_H;
        }
        return compute(node).height;
    }

    public static int railX(boolean output) {
        return output ? OUT_RAIL_X : IN_RAIL_X;
    }

    public static int iconX(boolean output) {
        return output ? (OUT_RAIL_X + RAIL_W - ICON_X - ICON) : (IN_RAIL_X + ICON_X);
    }

    public static int textEdge(boolean output) {
        return output ? (OUT_RAIL_X + RAIL_W - TEXT_X) : (IN_RAIL_X + TEXT_X);
    }

    public static int portRowY(int index) {
        return RAILS_Y + index * ROW;
    }

    public static int portAnchorY(int index) {
        return portRowY(index) + ROW / 2;
    }

    public Rect wellRect() {
        return new Rect(WELL_X, RAILS_Y + 1, WELL_W, railsH - 2);
    }

    public Rect pictureRect() {
        Rect well = wellRect();
        int px = well.x() + (well.w() - PICTURE) / 2;
        int py = well.y() + Math.max(4, (well.h() - PICTURE - 28) / 2);
        return new Rect(px, py, PICTURE, PICTURE);
    }

    public Rect circuitRect() {
        Rect well = wellRect();
        return new Rect(well.x() + 3, well.y() + 3, CIRCUIT, CIRCUIT);
    }

    public Rect countRect() {
        Rect pic = pictureRect();
        return new Rect(WELL_X + 4, pic.y() + pic.h() + 4, WELL_W - 8, 24);
    }

    public static Rect menuButton() {
        return new Rect(MENU_X, HEAD_Y, HEAD, HEAD);
    }

    public static Rect pinButton() {
        return new Rect(PIN_X, HEAD_Y, HEAD, HEAD);
    }

    public static Rect gearButton() {
        return new Rect(GEAR_X, HEAD_Y, HEAD, HEAD);
    }

    public static Rect machineDropdown(boolean hasAmps) {
        int right = hasAmps ? (AMPS_X - 4) : (TIER_X - 4);
        return new Rect(NAME_X, HEAD_Y, Math.max(40, right - NAME_X), HEAD);
    }

    public static Rect ampsBadge() {
        return new Rect(AMPS_X, HEAD_Y, AMPS_W, HEAD);
    }

    public static Rect tierBadge() {
        return new Rect(TIER_X, HEAD_Y, TIER_W, HEAD);
    }

    // Drawer hit rects (relative to drawer top-left)
    public static Rect drawerCollapseBtn() {
        return new Rect(DRAWER_W - 34, 2, 14, 14);
    }

    public static Rect drawerSwapBtn() {
        return new Rect(DRAWER_W - 18, 2, 14, 14);
    }

    public static Rect drawerModeBtn() {
        return new Rect(46, 54, 28, 16);
    }

    public static Rect drawerRateBox() {
        return new Rect(78, 54, DRAWER_W - 86, 16);
    }
}
