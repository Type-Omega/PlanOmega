/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/theme/Icons.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui.theme;

public final class Icons {

    public static final int SIZE = 9;

    private Icons() {}

    public static void undo(final int x, final int y, final int c) {
        draw(UNDO, x, y, c, false);
    }

    public static void redo(final int x, final int y, final int c) {
        draw(UNDO, x, y, c, true);
    }

    public static void bug(final int x, final int y, final int c) {
        draw(BUG, x, y, c, false);
    }

    public static void gear(final int x, final int y, final int c) {
        draw(GEAR, x, y, c, false);
    }

    public static void help(final int x, final int y, final int c) {
        draw(HELP, x, y, c, false);
    }

    public static void bulb(final int x, final int y, final int c) {
        draw(BULB, x, y, c, false);
    }

    public static void check(final int x, final int y, final int c) {
        draw(CHECK, x, y, c, false);
    }

    public static void comment(final int x, final int y, final int c) {
        draw(COMMENT, x, y, c, false);
    }

    public static void card(final int x, final int y, final int c) {
        draw(CARD, x, y, c, false);
    }

    public static void pin(final int x, final int y, final int c) {
        draw(PIN, x, y, c, false);
    }

    public static void camera(final int x, final int y, final int c) {
        draw(CAMERA, x, y, c, false);
    }

    public static void book(final int x, final int y, final int c) {
        draw(BOOK, x, y, c, false);
    }

    public static void plus(final int x, final int y, final int c) {
        draw(PLUS, x, y, c, false);
    }

    public static void pencil(final int x, final int y, final int c) {
        draw(PENCIL, x, y, c, false);
    }

    public static void plans(final int x, final int y, final int c) {
        draw(PLANS, x, y, c, false);
    }

    public static void share(final int x, final int y, final int c) {
        draw(SHARE, x, y, c, false);
    }

    public static void account(final int x, final int y, final int c) {
        draw(ACCOUNT, x, y, c, false);
    }

    public static int[] centred(final int x, final int y, final int w, final int h) {
        return new int[] { x + (w - 1 - SIZE) / 2, y + (h - 1 - SIZE) / 2 };
    }

    private static final String[] UNDO = {
        "..#......", ".##......", "#######..", "########.", ".##...##.", "..#...##.", "......##.", "..#####..", "..####..."
    };
    private static final String[] BUG = {
        ".#.....#.", "..#...#..", "...###...", "#.#####.#", ".###.###.", "#.##.##.#", ".###.###.", "#.##.##.#", "..##.##.."
    };
    private static final String[] GEAR = {
        "..##.##..", "..#####..", "#########", "###...###", ".##...##.", "###...###", "#########", "..#####..", "..##.##.."
    };
    private static final String[] HELP = {
        "..#####..", ".##...##.", "......##.", ".....##..", "....##...", "....##...", ".........", "....##...", "....##..."
    };
    private static final String[] BULB = {
        "...###...", "..##.##..", ".##...##.", ".##...##.", "..##.##..", "...###...", ".........", "...###...", "...###..."
    };
    private static final String[] CHECK = {
        ".........", ".......##", "......###", ".....###.", "##..###..", "######...", ".####....", "..##.....", "........."
    };
    private static final String[] COMMENT = {
        ".#######.", "#########", "##.....##", "##.....##", "#########", ".#######.", "..##.....", ".##......", "........."
    };
    private static final String[] CARD = {
        "#########", "#########", "#.......#", "#########", "#.......#", "#.......#", "#.......#", "#########", "........."
    };
    private static final String[] PIN = {
        "..#####..", ".#######.", ".##...##.", ".##...##.", ".#######.", "..#####..", "...###...", "...###...", "....#...."
    };
    private static final String[] CAMERA = {
        ".........", "...###...", "#########", "###...###", "##.....##", "###...###", "#########", ".........", "........."
    };
    private static final String[] BOOK = {
        ".........", "##.....##", "####.####", "####.####", "####.####", "####.####", "####.####", ".##...##.", "........."
    };
    private static final String[] PLUS = {
        ".........", "...##....", "...##....", ".######..", ".######..", "...##....", "...##....", ".........", "........."
    };
    private static final String[] PENCIL = {
        "......##.", ".....###.", "....###..", "...###...", "..###....", ".###.....", "####.....", "###......", "........."
    };
    private static final String[] PLANS = {
        "####.####", "####.####", "####.####", "####.####", ".........", "####.####", "####.####", "####.####", "####.####"
    };
    private static final String[] SHARE = {
        "...##....", "..####...", ".######..", "...##....", "##.##.##.", "##....##.", "##....##.", "########.", "########."
    };
    private static final String[] ACCOUNT = {
        "...###...", "..#####..", "..#####..", "...###...", ".........", ".#######.", "#########", "#########", "#########"
    };

    private static void draw(final String[] rows, final int x, final int y, final int c, final boolean mirror) {
        final boolean own = !Hyb.batching();
        if (own) Hyb.beginBatch();
        for (int row = 0; row < rows.length; row++) {
            final String r = rows[row];
            int col = 0;
            while (col < r.length()) {
                if (r.charAt(col) != '#') {
                    col++;
                    continue;
                }
                final int from = col;
                while (col < r.length() && r.charAt(col) == '#') col++;
                final int left = mirror ? r.length() - col : from;
                Hyb.rect(x + left, y + row, col - from, 1, c);
            }
        }
        if (own) Hyb.endBatch();
    }
}
