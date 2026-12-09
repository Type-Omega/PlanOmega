package com.typeomega.planomega.ui;

import com.typeomega.planomega.recipe.RecipeCatalog;
import com.typeomega.planomega.recipe.RecipeIndex;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.util.Lang;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Right-hand collapsible resource grid panel matching GTNH Planner's 1:1 item/fluid index.
 * LMB/R opens recipes producing the resource; RMB/U opens recipes consuming it.
 */
public final class ResourcePanel {

    public static final int WIDTH = 186;
    public static final int COLLAPSED_WIDTH = 20;
    private static final int HEADER_H = 20;
    private static final int CELL = 18;
    private static final int GAP = 2;

    private record CellHit(int x, int y, RecipeIndex.ResourceEntry entry) {
        boolean contains(final double mx, final double my) {
            return mx >= x && mx < x + CELL && my >= y && my < y + CELL;
        }
    }

    private boolean collapsed;
    private String query = "";
    private boolean searchFocused;
    private int page;
    private int perPage = 80;
    private List<RecipeIndex.ResourceEntry> filtered = List.of();
    private final List<CellHit> cellHits = new ArrayList<>();
    private int panelX, panelY, panelW, panelH;
    private int collapseX, collapseY, collapseW, collapseH;
    private int prevX, prevY, prevW, prevH;
    private int nextX, nextY, nextW, nextH;
    private int searchX, searchY, searchW, searchBoxH;
    @Nullable
    private RecipeIndex.ResourceEntry hoveredEntry;

    public int currentWidth() {
        return collapsed ? COLLAPSED_WIDTH : WIDTH;
    }

    public boolean isSearchFocused() {
        return searchFocused;
    }

    @Nullable
    public String hoveredResourceKey() {
        return hoveredEntry != null ? hoveredEntry.key() : null;
    }

    public void refresh() {
        RecipeCatalog.ensureBuilt();
        filtered = RecipeCatalog.get().index().searchResources(query);
        final int pages = RecipeIndex.pageCount(filtered.size(), Math.max(1, perPage));
        page = Math.max(0, Math.min(pages - 1, page));
    }

    public void draw(final int x, final int y, final int h, final int mx, final int my) {
        panelX = x;
        panelY = y;
        panelW = currentWidth();
        panelH = Math.max(60, h);
        cellHits.clear();
        hoveredEntry = null;

        Hyb.bevel(panelX, panelY, panelW, panelH, Hyb.FRAME, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);

        if (collapsed) {
            collapseX = panelX + 2;
            collapseY = panelY + 2;
            collapseW = panelW - 4;
            collapseH = 16;
            drawBtn(collapseX, collapseY, collapseW, collapseH, "\u00AB", mx, my);
            return;
        }

        // Header: [»] [<]  1/N  [>]
        collapseX = panelX + 4;
        collapseY = panelY + 2;
        collapseW = 16;
        collapseH = 16;
        drawBtn(collapseX, collapseY, collapseW, collapseH, "\u00BB", mx, my);

        prevX = collapseX + collapseW + 4;
        prevY = collapseY;
        prevW = 16;
        prevH = 16;
        drawBtn(prevX, prevY, prevW, prevH, "<", mx, my);

        nextW = 16;
        nextH = 16;
        nextX = panelX + panelW - nextW - 4;
        nextY = collapseY;
        drawBtn(nextX, nextY, nextW, nextH, ">", mx, my);

        final int gridTop = panelY + HEADER_H + 2;
        final int gridBottom = panelY + panelH - 4;
        final int cols = Math.max(1, (panelW - 8 + GAP) / (CELL + GAP));
        final int rows = Math.max(1, (gridBottom - gridTop + GAP) / (CELL + GAP));
        perPage = cols * rows;
        if (filtered.isEmpty() && query.isEmpty()) refresh();

        final int pages = RecipeIndex.pageCount(filtered.size(), perPage);
        page = Math.max(0, Math.min(pages - 1, page));
        final String pageLabel = (page + 1) + "/" + pages;
        final int midX = (prevX + prevW + nextX) / 2;
        Hyb.textCentered(pageLabel, midX, collapseY + 4, Hyb.INK);

        // Grid cells
        final List<RecipeIndex.ResourceEntry> slice = RecipeIndex.pageSlice(filtered, page, perPage);
        final int startX = panelX + (panelW - (cols * CELL + (cols - 1) * GAP)) / 2;
        for (int i = 0; i < slice.size(); i++) {
            final int col = i % cols;
            final int row = i / cols;
            final int cx = startX + col * (CELL + GAP);
            final int cy = gridTop + row * (CELL + GAP);
            final RecipeIndex.ResourceEntry entry = slice.get(i);
            final boolean hov = mx >= cx && mx < cx + CELL && my >= cy && my < cy + CELL;
            Hyb.rect(cx, cy, CELL, CELL, hov ? Hyb.KEY_HOVER : Hyb.PICTURE);
            Hyb.ring(cx, cy, CELL, CELL, 1, hov ? Hyb.GOLD : Hyb.KEY_EDGE);
            Hyb.icon(Resources.item(entry.key()), Resources.fluid(entry.key()), cx + 1, cy + 1, 16, 0);
            cellHits.add(new CellHit(cx, cy, entry));
            if (hov) hoveredEntry = entry;
        }
    }

    public void drawCanvasSearchBar(final int canvasX, final int canvasW, final int screenH, final int mx, final int my) {
        searchW = Math.min(220, Math.max(120, canvasW - 40));
        searchBoxH = 18;
        searchX = canvasX + (canvasW - searchW) / 2;
        searchY = screenH - 26;
        final boolean hov = inRect(mx, my, searchX, searchY, searchW, searchBoxH);
        Hyb.well(searchX, searchY, searchW, searchBoxH, Hyb.PICTURE, Hyb.SHADOW,
                searchFocused ? Hyb.GOLD : (hov ? Hyb.LIT : Hyb.HIGHLIGHT));
        final String hint = query.isEmpty() && !searchFocused
                ? Lang.tr("planomega.resource.search_hint")
                : query + (searchFocused ? "_" : "");
        Hyb.text(Hyb.fit(hint, searchW - 10), searchX + 5, searchY + 5,
                query.isEmpty() && !searchFocused ? Hyb.MUTED : Hyb.INK);
    }

    public void drawTooltip(final int mx, final int my, final int screenW, final int screenH) {
        if (collapsed || hoveredEntry == null) return;
        final String l1 = hoveredEntry.displayName();
        final String l2 = "@" + hoveredEntry.modId();
        final String l3 = Lang.tr("planomega.resource.tip_actions");
        final int tw = Math.max(Hyb.width(l1), Math.max(Hyb.width(l2), Hyb.width(l3))) + 12;
        final int th = 38;
        final int tx = Math.max(4, Math.min(screenW - tw - 4, mx - tw - 8));
        final int ty = Math.max(4, Math.min(screenH - th - 4, my + 8));
        Hyb.dropShadow(tx, ty, tw, th);
        Hyb.bevel(tx, ty, tw, th, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);
        Hyb.text(l1, tx + 6, ty + 5, Hyb.INK);
        Hyb.text(l2, tx + 6, ty + 16, Hyb.GOLD);
        Hyb.text(l3, tx + 6, ty + 27, Hyb.MUTED);
    }

    public boolean mouseClicked(final double mx, final double my, final int button, final BiConsumer<String, Boolean> onPickResource) {
        if (inRect(mx, my, searchX, searchY, searchW, searchBoxH)) {
            searchFocused = true;
            return true;
        }
        if (mx < panelX || mx >= panelX + panelW || my < panelY || my >= panelY + panelH) {
            searchFocused = false;
            return false;
        }
        if (inRect(mx, my, collapseX, collapseY, collapseW, collapseH)) {
            collapsed = !collapsed;
            searchFocused = false;
            return true;
        }
        if (collapsed) return true;
        if (inRect(mx, my, prevX, prevY, prevW, prevH)) {
            final int pages = RecipeIndex.pageCount(filtered.size(), Math.max(1, perPage));
            page = (page - 1 + pages) % pages;
            return true;
        }
        if (inRect(mx, my, nextX, nextY, nextW, nextH)) {
            final int pages = RecipeIndex.pageCount(filtered.size(), Math.max(1, perPage));
            page = (page + 1) % pages;
            return true;
        }
        searchFocused = false;
        for (final CellHit ch : cellHits) {
            if (ch.contains(mx, my)) {
                onPickResource.accept(ch.entry().key(), button != 1);
                return true;
            }
        }
        return true;
    }

    public boolean mouseScrolled(final double mx, final double my, final double delta) {
        if (collapsed || mx < panelX || mx >= panelX + panelW || my < panelY || my >= panelY + panelH) {
            return false;
        }
        final int pages = RecipeIndex.pageCount(filtered.size(), Math.max(1, perPage));
        if (pages > 1) {
            page = (page + (delta < 0 ? 1 : -1) + pages) % pages;
        }
        return true;
    }

    public boolean keyPressed(final int keyCode, final Consumer<String> onSubmitSearch) {
        if (!isSearchFocused()) return false;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            searchFocused = false;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            searchFocused = false;
            onSubmitSearch.accept(query);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !query.isEmpty()) {
            query = query.substring(0, query.length() - 1);
            page = 0;
            refresh();
            return true;
        }
        return true;
    }

    public boolean charTyped(final char c) {
        if (!isSearchFocused()) return false;
        if (c >= 32 && query.length() < 64) {
            query += c;
            page = 0;
            refresh();
            return true;
        }
        return false;
    }

    private static void drawBtn(final int x, final int y, final int w, final int h, final String label, final int mx, final int my) {
        final boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        Hyb.bevel(x, y, w, h, hov ? Hyb.KEY_HOVER : Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, Hyb.KEY_EDGE, 1);
        Hyb.textCentered(label, x + w / 2, y + 4, Hyb.INK);
    }

    private static boolean inRect(final double mx, final double my, final int x, final int y, final int w, final int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
