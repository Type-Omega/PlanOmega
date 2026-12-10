package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.machines.web.Tiers;
import com.typeomega.planomega.recipe.RecipeCatalog;
import com.typeomega.planomega.recipe.RecipeIndex;
import com.typeomega.planomega.recipe.RecipeIndex.MatchMode;
import com.typeomega.planomega.recipe.RecipeIndex.RecipeMeta;
import com.typeomega.planomega.ui.RecipePreviewHelper.DisplayMode;
import com.typeomega.planomega.ui.RecipePreviewHelper.SlotPreview;
import com.typeomega.planomega.ui.theme.Fmt;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.util.Lang;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Multi-tab GTNH Planner 1:1 Recipe Browser modal with machine tabs, 2x2 recipe mini-cards,
 * rate/tier controls, and Takes -> Makes filter chips.
 */
public final class RecipeBrowserModal {

    @FunctionalInterface
    public interface AddCallback {
        void onAdd(RecipeRef ref, @Nullable UUID anchorNodeId, int anchorPortIdx, boolean anchorIsOutput);
    }

    private record Hit(int x, int y, int w, int h, HitAction action) {
        boolean contains(final double mx, final double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    @FunctionalInterface
    private interface HitAction {
        void run(int button);
    }

    private boolean open;
    private String query = "";
    private boolean searchFocused;
    private final List<String> takesKeys = new ArrayList<>();
    private final List<String> makesKeys = new ArrayList<>();
    private MatchMode takesMode = MatchMode.ALL;
    private MatchMode makesMode = MatchMode.ALL;
    @Nullable
    private String tierFilter;
    private DisplayMode displayMode = DisplayMode.RECIPE;

    private List<String> machineTypes = List.of();
    private Map<String, List<RecipeMeta>> grouped = Map.of();
    private int activeTab;
    private int tabScroll;
    private int page;

    @Nullable
    private UUID anchorNodeId;
    private int anchorPortIdx = -1;
    private boolean anchorIsOutput;
    @Nullable
    private UUID replaceNodeId;

    private int modalX, modalY, modalW, modalH;
    private int searchX, searchY, searchW, searchH;
    private final List<Hit> hits = new ArrayList<>();

    public boolean isOpen() {
        return open;
    }

    public void close() {
        open = false;
        searchFocused = false;
        anchorNodeId = null;
        anchorPortIdx = -1;
        replaceNodeId = null;
    }

    @Nullable
    public UUID replaceNodeId() {
        return replaceNodeId;
    }

    public void openForReplace(final UUID nodeId) {
        resetFilters(null, -1, false);
        replaceNodeId = nodeId;
        open = true;
        searchFocused = true;
        refresh();
    }

    public void openEmpty() {
        openWithQuery("");
    }

    public void openWithQuery(final String q) {
        resetFilters(null, -1, false);
        query = q != null ? q : "";
        open = true;
        searchFocused = true;
        refresh();
    }

    public void openProducers(final String resourceKey) {
        resetFilters(null, -1, false);
        if (resourceKey != null && !resourceKey.isEmpty()) makesKeys.add(resourceKey);
        open = true;
        refresh();
    }

    public void openConsumers(final String resourceKey) {
        resetFilters(null, -1, false);
        if (resourceKey != null && !resourceKey.isEmpty()) takesKeys.add(resourceKey);
        open = true;
        refresh();
    }

    public void openFromPort(
            final String resourceKey,
            final boolean isOutput,
            final UUID nodeId,
            final int portIdx,
            final boolean findProducers) {
        resetFilters(nodeId, portIdx, isOutput);
        if (resourceKey != null && !resourceKey.isEmpty()) {
            if (findProducers) makesKeys.add(resourceKey);
            else takesKeys.add(resourceKey);
        }
        open = true;
        refresh();
    }

    public void addFilterResource(final String key, final boolean makes) {
        if (!open || key == null || key.isEmpty()) return;
        final List<String> list = makes ? makesKeys : takesKeys;
        if (!list.contains(key)) {
            list.add(key);
            page = 0;
            refresh();
        }
    }

    private void resetFilters(@Nullable final UUID nodeId, final int portIdx, final boolean isOutput) {
        query = "";
        searchFocused = false;
        takesKeys.clear();
        makesKeys.clear();
        takesMode = MatchMode.ALL;
        makesMode = MatchMode.ALL;
        tierFilter = null;
        activeTab = 0;
        tabScroll = 0;
        page = 0;
        anchorNodeId = nodeId;
        anchorPortIdx = portIdx;
        anchorIsOutput = isOutput;
        replaceNodeId = null;
    }

    private int pageSize() {
        return modalW >= 460 ? 6 : 4;
    }

    private void refresh() {
        RecipeCatalog.ensureBuilt();
        final List<RecipeMeta> filtered = RecipeCatalog.get().index().filterRecipes(
                takesKeys, takesMode, makesKeys, makesMode, tierFilter, query);
        grouped = RecipeIndex.groupByMachine(filtered);
        machineTypes = new ArrayList<>(grouped.keySet());
        activeTab = machineTypes.isEmpty() ? 0 : Math.max(0, Math.min(machineTypes.size() - 1, activeTab));
        tabScroll = Math.max(0, Math.min(Math.max(0, machineTypes.size() - 1), tabScroll));
        final int pages = RecipeIndex.pageCount(currentRecipes().size(), pageSize());
        page = Math.max(0, Math.min(pages - 1, page));
    }

    private List<RecipeMeta> currentRecipes() {
        if (machineTypes.isEmpty() || activeTab < 0 || activeTab >= machineTypes.size()) return List.of();
        return grouped.getOrDefault(machineTypes.get(activeTab), List.of());
    }

    public void draw(final int cx, final int cy, final int cw, final int ch, final int mx, final int my, final AddCallback onAdd) {
        if (!open) return;
        hits.clear();
        modalW = Math.min(500, Math.max(340, cw - 32));
        modalH = Math.min(316, Math.max(250, ch - 68));
        modalX = cx + (cw - modalW) / 2;
        modalY = cy + 30 + Math.max(0, (ch - 68 - modalH) / 2);

        Hyb.dropShadow(modalX, modalY, modalW, modalH);
        Hyb.bevel(modalX, modalY, modalW, modalH, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);

        drawTabsBar(mx, my);
        drawTitleAndPageBar(mx, my);
        drawRecipeGrid(mx, my, onAdd);
        drawControlsBar(mx, my);
        drawTakesMakesBar(mx, my);
    }

    private void drawTabsBar(final int mx, final int my) {
        final int y = modalY + 4;
        final int h = 20;
        final int closeX = modalX + modalW - 22;
        drawBtn(closeX, y, 18, h, "\u00D7", false, mx, my, b -> close());

        int x = modalX + 6;
        if (machineTypes.size() > 1) {
            drawBtn(x, y, 14, h, "<", false, mx, my, b -> {
                if (tabScroll > 0) tabScroll--;
            });
            x += 16;
        }
        final int maxX = closeX - 20;
        for (int i = tabScroll; i < machineTypes.size() && x + 22 <= maxX; i++) {
            final int idx = i;
            final String typeId = machineTypes.get(i);
            final boolean act = idx == activeTab;
            final boolean hov = inRect(mx, my, x, y, 22, h);
            Hyb.bevel(x, y, 22, h, act ? Hyb.NAMEBAR : (hov ? Hyb.KEY_HOVER : Hyb.KEY),
                    act ? Hyb.GOLD : Hyb.KEY_HI, Hyb.KEY_LO, act ? Hyb.GOLD : Hyb.KEY_EDGE, 1);
            Hyb.icon(RecipePreviewHelper.machineIcon(typeId), null, x + 3, y + 2, 16, 0);
            hits.add(new Hit(x, y, 22, h, b -> {
                activeTab = idx;
                page = 0;
            }));
            x += 24;
        }
        if (machineTypes.size() > 1) {
            drawBtn(closeX - 18, y, 14, h, ">", false, mx, my, b -> {
                if (tabScroll + 1 < machineTypes.size()) tabScroll++;
            });
        }
    }

    private void drawTitleAndPageBar(final int mx, final int my) {
        final int y1 = modalY + 27;
        final int w = modalW - 12;
        final int x = modalX + 6;
        Hyb.well(x, y1, w, 16, Hyb.FRAME, Hyb.SHADOW, Hyb.HIGHLIGHT);
        drawBtn(x, y1, 16, 16, "<", false, mx, my, b -> stepMachine(-1));
        drawBtn(x + w - 16, y1, 16, 16, ">", false, mx, my, b -> stepMachine(1));
        final List<RecipeMeta> recs = currentRecipes();
        final String mName = recs.isEmpty() ? Lang.tr("planomega.modal.recipe.empty") : recs.get(0).ref().machineName();
        Hyb.textCentered(Hyb.fit(mName, w - 40), x + w / 2, y1 + 4, Hyb.INK);

        final int y2 = y1 + 18;
        drawBtn(x, y2, 16, 16, "<", false, mx, my, b -> stepPage(-1));
        drawBtn(x + w - 16, y2, 16, 16, ">", false, mx, my, b -> stepPage(1));
        searchX = x + 18;
        searchY = y2;
        searchW = Math.min(200, w / 2 - 10);
        searchH = 16;
        Hyb.well(searchX, searchY, searchW, searchH, Hyb.PICTURE, Hyb.SHADOW, searchFocused ? Hyb.GOLD : Hyb.HIGHLIGHT);
        final String hint = query.isEmpty() && !searchFocused ? Lang.tr("planomega.picker.search_hint") : query + (searchFocused ? "_" : "");
        Hyb.text(Hyb.fit(hint, searchW - 8), searchX + 4, searchY + 4, query.isEmpty() && !searchFocused ? Hyb.MUTED : Hyb.INK);
        hits.add(new Hit(searchX, searchY, searchW, searchH, b -> searchFocused = true));

        final int pages = RecipeIndex.pageCount(recs.size(), pageSize());
        final String pStr = Lang.tr("planomega.browser.page", page + 1, pages);
        Hyb.textRight(pStr, x + w - 20, y2 + 4, Hyb.MUTED);
    }

    private void drawRecipeGrid(final int mx, final int my, final AddCallback onAdd) {
        final int gx = modalX + 8;
        final int gy = modalY + 66;
        final int gw = modalW - 16;
        final int gh = modalH - 146;
        Hyb.well(gx, gy, gw, gh, Hyb.CANVAS, Hyb.SHADOW, Hyb.HIGHLIGHT);

        final int cols = modalW >= 460 ? 3 : 2;
        final List<RecipeMeta> slice = RecipeIndex.pageSlice(currentRecipes(), page, cols * 2);
        final int cardW = (gw - 6 * (cols + 1)) / cols;
        final int cardH = (gh - 18) / 2;
        for (int i = 0; i < slice.size(); i++) {
            final int col = i % cols;
            final int row = i / cols;
            final int cx = gx + 6 + col * (cardW + 6);
            final int cy = gy + 6 + row * (cardH + 6);
            drawMiniCard(slice.get(i), cx, cy, cardW, cardH, mx, my, onAdd);
        }
    }

    private void drawMiniCard(
            final RecipeMeta meta, final int x, final int y, final int w, final int h,
            final int mx, final int my, final AddCallback onAdd) {
        Hyb.bevel(x, y, w, h, Hyb.FRAME, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);
        drawBtn(x + 4, y + 4, 16, 14, "+", false, mx, my, b -> {
            onAdd.onAdd(meta.ref(), anchorNodeId, anchorPortIdx, anchorIsOutput);
            close();
        });
        final String dur = Fmt.compact(meta.durationTicks() / 20.0) + "s";
        Hyb.text(dur, x + 24, y + 7, Hyb.MUTED);
        final int tagW = Hyb.tierTagWidth(meta.tier(), "");
        Hyb.tierTag(meta.tier(), "", x + w - tagW - 4, y + 6);

        final int ioY = y + 22;
        final int colW = (w - 22) / 2;
        final List<SlotPreview> ins = RecipePreviewHelper.inputs(meta);
        for (int i = 0; i < Math.min(2, ins.size()); i++) {
            drawSlotRow(ins.get(i), meta.durationTicks(), x + 4, ioY + i * 18, colW);
        }
        if (meta.euPerTick() > 0) {
            final String eu = "\u26A1 " + Fmt.power(meta.euPerTick());
            Hyb.text(Hyb.fit(eu, colW), x + 4, ioY + Math.min(2, ins.size()) * 18 + 2, Hyb.ENERGY);
        }
        Hyb.textCentered("\u2192", x + w / 2, ioY + 12, Hyb.MUTED);
        final List<SlotPreview> outs = RecipePreviewHelper.outputs(meta);
        for (int i = 0; i < Math.min(2, outs.size()); i++) {
            drawSlotRow(outs.get(i), meta.durationTicks(), x + w / 2 + 7, ioY + i * 18, colW);
        }
    }

    private void drawSlotRow(final SlotPreview s, final int dur, final int x, final int y, final int w) {
        Hyb.icon(s.item(), s.fluid(), x, y, 16, 0);
        final String qty = RecipePreviewHelper.formatQty(s, dur, displayMode);
        Hyb.text(Hyb.fit(qty, w - 18), x + 18, y + 1, Hyb.INK);
        Hyb.text(Hyb.fit(s.name(), w - 18), x + 18, y + 9, Hyb.MUTED);
    }

    private void drawControlsBar(final int mx, final int my) {
        final int y = modalY + modalH - 76;
        int x = modalX + 8;
        final DisplayMode[] modes = DisplayMode.values();
        final String[] labels = {
                Lang.tr("planomega.browser.recipe_unit"),
                Fmt.RateUnit.TICK.suffix,
                Fmt.RateUnit.SECOND.suffix,
                Fmt.RateUnit.MINUTE.suffix,
                Fmt.RateUnit.HOUR.suffix
        };
        for (int i = 0; i < modes.length; i++) {
            final DisplayMode m = modes[i];
            final int bw = Hyb.width(labels[i]) + 10;
            drawBtn(x, y, bw, 16, labels[i], displayMode == m, mx, my, b -> displayMode = m);
            x += bw + 2;
        }
        final String tierLbl = tierFilter == null ? Lang.tr("planomega.browser.all_tiers") : tierFilter;
        final int tw = Math.max(64, Hyb.width(tierLbl) + 12);
        drawBtn(modalX + modalW - tw - 8, y, tw, 16, tierLbl, tierFilter != null, mx, my, b -> {
            if (b == 1) {
                tierFilter = null;
            } else if (tierFilter == null) {
                tierFilter = Tiers.NAMES[0];
            } else {
                final int next = Tiers.index(tierFilter) + 1;
                tierFilter = next >= Tiers.NAMES.length ? null : Tiers.NAMES[next];
            }
            page = 0;
            refresh();
        });
    }

    private void drawTakesMakesBar(final int mx, final int my) {
        final int y = modalY + modalH - 56;
        final int w = (modalW - 34) / 2;
        drawFilterBox(modalX + 8, y, w, 50, Lang.tr("planomega.browser.takes"), takesKeys, takesMode, true, mx, my);
        Hyb.textCentered("\u2192", modalX + modalW / 2, y + 20, Hyb.INK);
        drawFilterBox(modalX + modalW - 8 - w, y, w, 50, Lang.tr("planomega.browser.makes"), makesKeys, makesMode, false, mx, my);
    }

    private void drawFilterBox(
            final int x, final int y, final int w, final int h, final String title,
            final List<String> keys, final MatchMode curMode, final boolean isTakes, final int mx, final int my) {
        Hyb.bevel(x, y, w, h, Hyb.FRAME, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);
        Hyb.text(title, x + 5, y + 5, Hyb.INK);
        int bx = x + w - 4;
        final MatchMode[] modes = MatchMode.values();
        final String[] lbls = {
                Lang.tr("planomega.browser.mode.only"),
                Lang.tr("planomega.browser.mode.all"),
                Lang.tr("planomega.browser.mode.any")
        };
        final MatchMode[] order = { MatchMode.ONLY, MatchMode.ALL, MatchMode.ANY };
        for (int i = 0; i < order.length; i++) {
            final MatchMode m = order[i];
            final int mw = Hyb.width(lbls[i]) + 8;
            bx -= mw;
            drawBtn(bx, y + 2, mw, 14, lbls[i], curMode == m, mx, my, b -> {
                if (isTakes) takesMode = m;
                else makesMode = m;
                page = 0;
                refresh();
            });
            bx -= 2;
        }
        int cy = y + 19;
        final RecipeIndex idx = RecipeCatalog.get().index();
        for (int i = 0; i < Math.min(2, keys.size()); i++) {
            final String key = keys.get(i);
            Hyb.well(x + 4, cy, w - 8, 14, Hyb.PICTURE, Hyb.SHADOW, Hyb.HIGHLIGHT);
            Hyb.icon(Resources.item(key), Resources.fluid(key), x + 5, cy + 1, 12, 0);
            Hyb.text(Hyb.fit(idx.resourceName(key), w - 40), x + 20, cy + 3, Hyb.INK);
            drawBtn(x + w - 18, cy + 1, 12, 12, "\u00D7", false, mx, my, b -> {
                keys.remove(key);
                page = 0;
                refresh();
            });
            cy += 15;
        }
    }

    public boolean mouseClicked(final double mx, final double my, final int button) {
        if (!open) return false;
        searchFocused = false;
        for (int i = hits.size() - 1; i >= 0; i--) {
            final Hit h = hits.get(i);
            if (h.contains(mx, my)) {
                h.action().run(button);
                return true;
            }
        }
        if (!inRect(mx, my, modalX, modalY, modalW, modalH)) {
            close();
        }
        return true;
    }

    public boolean mouseScrolled(final double delta) {
        if (!open) return false;
        stepPage(delta < 0 ? 1 : -1);
        return true;
    }

    public boolean keyPressed(final int keyCode) {
        if (!open) return false;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (searchFocused) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !query.isEmpty()) {
                query = query.substring(0, query.length() - 1);
                page = 0;
                refresh();
            } else if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                searchFocused = false;
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT) stepPage(-1);
        else if (keyCode == GLFW.GLFW_KEY_RIGHT) stepPage(1);
        return true;
    }

    public boolean charTyped(final char c) {
        if (!open || !searchFocused) return false;
        if (c >= 32 && query.length() < 64) {
            query += c;
            page = 0;
            refresh();
            return true;
        }
        return false;
    }

    private void stepMachine(final int dir) {
        if (machineTypes.isEmpty()) return;
        activeTab = (activeTab + dir + machineTypes.size()) % machineTypes.size();
        page = 0;
    }

    private void stepPage(final int dir) {
        final int pages = RecipeIndex.pageCount(currentRecipes().size(), pageSize());
        if (pages > 1) page = (page + dir + pages) % pages;
    }

    private void drawBtn(
            final int x, final int y, final int w, final int h, final String label,
            final boolean active, final int mx, final int my, final HitAction action) {
        final boolean hov = inRect(mx, my, x, y, w, h);
        Hyb.bevel(x, y, w, h, active ? Hyb.NAMEBAR : (hov ? Hyb.KEY_HOVER : Hyb.KEY),
                active ? Hyb.GOLD : Hyb.KEY_HI, Hyb.KEY_LO, active ? Hyb.GOLD : Hyb.KEY_EDGE, 1);
        Hyb.textCentered(label, x + w / 2, y + Math.max(1, (h - 8) / 2), active ? Hyb.GOLD : Hyb.INK);
        hits.add(new Hit(x, y, w, h, action));
    }

    private static boolean inRect(final double mx, final double my, final int x, final int y, final int w, final int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
