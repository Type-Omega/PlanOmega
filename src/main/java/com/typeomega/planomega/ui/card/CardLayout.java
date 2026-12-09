/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/card/CardLayout.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui.card;

import com.typeomega.planomega.data.flowchart.Graph;

/**
 * Geometry of a card in board pixels, shared by {@link CardPaint}, {@link RecipeCard}, and wire anchors.
 */
public final class CardLayout {

    public static final int W = 320;
    public static final int PAD = 6;
    public static final int HEAD_Y = 6;
    public static final int HEAD = 20;
    public static final int HEADER = HEAD_Y * 2 + HEAD;

    public static final int ROW = 44;
    public static final int ICON = 32;
    public static final int ICON_X = 3;
    public static final int ICON_Y = (ROW - ICON) / 2;

    public static final int RAIL_W = 112;
    public static final int TEXT_X = ICON_X + ICON + 4;
    public static final int TEXT_W = RAIL_W - TEXT_X - 2;
    public static final int CTRL_H = 11, CTRL_KEY = 10, CTRL_GAP = 2, CTRL_BOX = TEXT_W - CTRL_KEY - CTRL_GAP;
    public static final int BOX_Y = 1, BOX_H = ROW - 2;

    public static final int PICTURE = 80;
    public static final int ITEM = 64;
    public static final int PICTURE_MIN = 120;

    public static final int RAILS_Y = HEADER + 6;
    public static final int IN_RAIL_X = 4;
    public static final int OUT_RAIL_X = W - 4 - RAIL_W;
    public static final int PICTURE_X = IN_RAIL_X + RAIL_W;
    public static final int PICTURE_W = OUT_RAIL_X - PICTURE_X;
    public static final int WELL_X = PICTURE_X + 4, WELL_W = PICTURE_W - 8;
    public static final int COUNT_GAP = 4, RUN_H = 12, LINE_GAP = 2, LINE_H = 9;
    public static final int FOOT_H = 16;
    public static final int CIRCUIT = 24;
    public static final int CHIP = 18, CHIP_ROW = 22, CHIP_PAD = 5;

    public final int railsH;
    public final int powerRowY;
    public final int stripY;
    public final int footY;
    public final int height;

    public CardLayout(final CardModel model, final Graph graph) {
        final boolean hasPowerRow = model.euPerTick > 0;
        final int inRows = model.inputs.size() + (hasPowerRow ? 1 : 0);
        final int outRows = model.outputs.size();
        final int rows = Math.max(inRows, outRows);
        this.railsH = Math.max(PICTURE_MIN, rows * ROW);
        this.powerRowY = hasPowerRow ? RAILS_Y + model.inputs.size() * ROW : -1;
        this.stripY = RAILS_Y + railsH + 4;
        final boolean hasStrip = model.usesHeat || model.parallels > 1;
        final int afterStrip = stripY + (hasStrip ? CHIP_ROW : 0);
        final boolean hasFoot = model.hasStall() || model.foot != null || model.pinned;
        this.footY = hasFoot ? afterStrip + 2 : -1;
        this.height = hasFoot ? footY + FOOT_H + 4 : afterStrip + 4;
    }

    public int inputAnchorY(final int index) {
        return RAILS_Y + index * ROW + ROW / 2;
    }

    public int outputAnchorY(final int index) {
        return RAILS_Y + index * ROW + ROW / 2;
    }

    public int inputRowY(final int index) {
        return RAILS_Y + index * ROW;
    }

    public int outputRowY(final int index) {
        return RAILS_Y + index * ROW;
    }
}
