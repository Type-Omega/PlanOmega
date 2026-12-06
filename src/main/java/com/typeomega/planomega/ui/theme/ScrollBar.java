/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/theme/ScrollBar.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui.theme;

public final class ScrollBar {

    public static final int WIDTH = 4;

    private ScrollBar() {}

    public static void draw(
            final int x, final int y, final int height, final int scroll, final int content, final int viewport) {
        if (content <= viewport || viewport <= 0) return;
        Hyb.rect(x, y, WIDTH, height, Hyb.KEY_LO);
        final int thumbH = Math.max(12, Math.round((float) height * viewport / content));
        final int maxScroll = Math.max(1, content - viewport);
        final int thumbY = y + Math.round((float) (height - thumbH) * scroll / maxScroll);
        Hyb.rect(x, thumbY, WIDTH, thumbH, Hyb.HIGHLIGHT);
    }
}
