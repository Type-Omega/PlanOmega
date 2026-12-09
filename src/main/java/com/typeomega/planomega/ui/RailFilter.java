package com.typeomega.planomega.ui;

import java.util.Locale;
import org.jetbrains.annotations.Nullable;

/**
 * Pure-Java filter helper for {@link OverviewRail}.
 */
public final class RailFilter {

    private RailFilter() {}

    public static boolean matches(@Nullable final String label, @Nullable final String query) {
        if (query == null || query.isBlank()) return true;
        if (label == null || label.isEmpty()) return false;
        final String lower = label.toLowerCase(Locale.ROOT);
        for (final String tok : query.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (!tok.isEmpty() && !lower.contains(tok)) return false;
        }
        return true;
    }
}
