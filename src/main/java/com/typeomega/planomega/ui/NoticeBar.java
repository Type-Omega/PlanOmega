/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/NoticeBar.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.flowchart.Plan;
import com.typeomega.planomega.data.flowchart.balancer.Note;
import com.typeomega.planomega.util.Lang;
import com.typeomega.planomega.ui.theme.Hyb;
import java.util.List;

/**
 * Bottom bar displaying the highest-severity solver notice, if any.
 */
public final class NoticeBar {

    public static final int HEIGHT = 20;

    public void draw(final BoardSession session, final int left, final int width, final int screenH) {
        final List<Note> notes = session.notices();
        final Plan loaded = Plan.loaded();
        final boolean recovery = loaded != null && loaded.isRecoveryView();
        if (!recovery && notes.isEmpty()) return;
        final int y = screenH - HEIGHT;
        Hyb.rect(left, y, width - left, HEIGHT, Hyb.NAMEBAR);
        Hyb.rect(left, y, width - left, 1, Hyb.SHADOW);
        if (recovery) {
            Hyb.text(Hyb.fit(Lang.tr("planomega.recovery.read_only"), width - left - 16), left + 8, y + 6, Hyb.RED_INK);
            return;
        }
        final Note top = notes.get(0);
        final int color = switch (top.severity()) {
            case ERROR -> Hyb.RED_INK;
            case WARN -> Hyb.AMBER_INK;
            case INFO -> Hyb.MUTED;
        };
        Hyb.text(Hyb.fit(top.render(), width - left - 16), left + 8, y + 6, color);
    }
}
