package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.recipe.RecipeCatalog;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.util.Lang;
import java.util.List;
import java.util.function.Consumer;
import org.lwjgl.glfw.GLFW;

/**
 * Compact modal recipe search and selection overlay inside {@link BoardScreen}.
 */
public final class RecipePicker {

    private static final int BOX_W = 380;
    private static final int ROW_H = 22;
    private static final int VISIBLE_ROWS = 10;
    private static final int MAX_RESULTS = 80;

    private boolean open;
    private String query = "";
    private List<RecipeRef> results = List.of();
    private int selectedIndex = 0;
    private int scroll = 0;

    private int panelX, panelY, panelW, panelH;

    public boolean isOpen() {
        return open;
    }

    public void open() {
        open("");
    }

    public void open(final String initialQuery) {
        open = true;
        query = initialQuery != null ? initialQuery : "";
        selectedIndex = 0;
        scroll = 0;
        refreshResults();
    }

    public void close() {
        open = false;
    }

    private void refreshResults() {
        RecipeCatalog.ensureBuilt();
        results = RecipeCatalog.get().search(query, MAX_RESULTS);
        selectedIndex = results.isEmpty() ? -1 : 0;
        scroll = 0;
    }

    public void draw(final int cx, final int cy, final int cw, final int ch, final int mx, final int my) {
        if (!open) return;
        panelW = Math.min(BOX_W, Math.max(220, cw - 24));
        panelH = 54 + VISIBLE_ROWS * ROW_H + 18;
        panelX = cx + (cw - panelW) / 2;
        panelY = cy + Math.max(12, (ch - panelH) / 2);

        Hyb.dropShadow(panelX, panelY, panelW, panelH);
        Hyb.bevel(panelX, panelY, panelW, panelH, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);

        Hyb.text(Lang.tr("planomega.modal.recipe.title"), panelX + 8, panelY + 7, Hyb.GOLD);

        // Search box
        final int searchX = panelX + 8;
        final int searchY = panelY + 21;
        final int searchW = panelW - 16;
        final int searchH = 18;
        Hyb.well(searchX, searchY, searchW, searchH, Hyb.PICTURE, Hyb.SHADOW, Hyb.HIGHLIGHT);
        final String displayQuery = query.isEmpty() ? Lang.tr("planomega.picker.search_hint") : query + "_";
        Hyb.text(Hyb.fit(displayQuery, searchW - 10), searchX + 5, searchY + 5, query.isEmpty() ? Hyb.MUTED : Hyb.INK);

        final int listY = panelY + 44;
        if (results.isEmpty()) {
            Hyb.text(Lang.tr("planomega.modal.recipe.empty"), panelX + 10, listY + 10, Hyb.MUTED);
        } else {
            final int maxRows = Math.min(VISIBLE_ROWS, results.size() - scroll);
            for (int i = 0; i < maxRows; i++) {
                final int idx = scroll + i;
                final RecipeRef ref = results.get(idx);
                final int ry = listY + i * ROW_H;
                final boolean hov = mx >= panelX + 6 && mx < panelX + panelW - 6 && my >= ry && my < ry + ROW_H;
                if (idx == selectedIndex || hov) {
                    Hyb.rect(panelX + 6, ry, panelW - 12, ROW_H - 1, idx == selectedIndex ? Hyb.NAMEBAR : Hyb.KEY_HOVER);
                }
                Hyb.text(Hyb.fit(ref.machineName(), panelW - 20), panelX + 10, ry + 2, idx == selectedIndex ? Hyb.GOLD : Hyb.INK);
                Hyb.text(Hyb.fit(ref.recipeId(), panelW - 20), panelX + 10, ry + 11, Hyb.MUTED);
            }
        }

        Hyb.text(Lang.tr("planomega.modal.recipe.nav_hint"), panelX + 8, panelY + panelH - 13, Hyb.MUTED);
    }

    public boolean mouseClicked(final double mx, final double my, final int button, final Consumer<RecipeRef> onSelect) {
        if (!open) return false;
        if (mx < panelX || mx >= panelX + panelW || my < panelY || my >= panelY + panelH) {
            close();
            return true;
        }
        if (button != 0) return true;
        final int listY = panelY + 44;
        final int maxRows = Math.min(VISIBLE_ROWS, results.size() - scroll);
        for (int i = 0; i < maxRows; i++) {
            final int ry = listY + i * ROW_H;
            if (mx >= panelX + 6 && mx < panelX + panelW - 6 && my >= ry && my < ry + ROW_H) {
                final RecipeRef ref = results.get(scroll + i);
                close();
                onSelect.accept(ref);
                return true;
            }
        }
        return true;
    }

    public boolean mouseScrolled(final double delta) {
        if (!open) return false;
        if (results.size() > VISIBLE_ROWS) {
            final int maxScroll = results.size() - VISIBLE_ROWS;
            scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.signum(delta)));
        }
        return true;
    }

    public boolean keyPressed(final int keyCode, final Consumer<RecipeRef> onSelect) {
        if (!open) return false;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (!query.isEmpty()) {
                query = query.substring(0, query.length() - 1);
                refreshResults();
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DOWN && !results.isEmpty()) {
            selectedIndex = Math.min(results.size() - 1, selectedIndex + 1);
            if (selectedIndex >= scroll + VISIBLE_ROWS) scroll = selectedIndex - VISIBLE_ROWS + 1;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_UP && !results.isEmpty()) {
            selectedIndex = Math.max(0, selectedIndex - 1);
            if (selectedIndex < scroll) scroll = selectedIndex;
            return true;
        }
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)
                && selectedIndex >= 0 && selectedIndex < results.size()) {
            final RecipeRef chosen = results.get(selectedIndex);
            close();
            onSelect.accept(chosen);
            return true;
        }
        return true;
    }

    public boolean charTyped(final char codePoint) {
        if (!open) return false;
        if (!Character.isISOControl(codePoint)) {
            query += codePoint;
            refreshResults();
        }
        return true;
    }
}
