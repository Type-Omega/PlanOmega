package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.provider.GTCEuCoils;
import com.typeomega.planomega.data.provider.GTKeys;
import com.typeomega.planomega.integration.gtna.GTNAIntegration;
import com.typeomega.planomega.integration.gtna.SteamMachineConfig;
import com.typeomega.planomega.power.PowerRegistry;
import com.typeomega.planomega.power.PowerSetting;
import com.typeomega.planomega.power.PowerSource;
import com.typeomega.planomega.power.game.PowerPorts;
import com.typeomega.planomega.ui.card.CardLayout;
import com.typeomega.planomega.ui.theme.Hyb;
import com.typeomega.planomega.util.Lang;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * Machine configuration dropdown overlay for recipe and power nodes.
 */
public final class MachineDropdown {

    private record Entry(String label, boolean active, Runnable action) {}

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(final double mx, final double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    @Nullable
    private UUID nodeId;
    private final List<Hit> hits = new ArrayList<>();

    public boolean isOpen() {
        return nodeId != null;
    }

    public void open(final UUID nodeId) {
        this.nodeId = nodeId;
    }

    public void close() {
        this.nodeId = null;
        this.hits.clear();
    }

    public void draw(
            final BoardSession session,
            final int cx,
            final int cy,
            final int cw,
            final int ch,
            final float zoom,
            final float panX,
            final float panY,
            final int mx,
            final int my) {
        hits.clear();
        if (nodeId == null) return;
        final Node n = session.graph().nodes.get(nodeId);
        if (n == null) return;
        final List<Entry> entries = buildEntries(session, n);
        if (entries.isEmpty()) return;

        final int sx = Math.round(cx + cw / 2f + panX + (n.x + 62) * zoom);
        final int sy = Math.round(cy + ch / 2f + panY + (n.y + CardLayout.HEADER) * zoom);
        final int bw = 176;
        final int rowH = 15;
        final int bh = entries.size() * rowH + 6;
        final int clampedX = Math.max(cx + 4, Math.min(cx + cw - bw - 4, sx));
        final int clampedY = Math.max(cy + 4, Math.min(cy + ch - bh - 4, sy));
        Hyb.dropShadow(clampedX, clampedY, bw, bh);
        Hyb.bevel(clampedX, clampedY, bw, bh, Hyb.MENU, Hyb.HIGHLIGHT, Hyb.SHADOW, Hyb.KEY_EDGE, 1);

        for (int i = 0; i < entries.size(); i++) {
            final Entry e = entries.get(i);
            final int ry = clampedY + 3 + i * rowH;
            final boolean hov = mx >= clampedX + 2 && mx < clampedX + bw - 2 && my >= ry && my < ry + rowH;
            if (hov) {
                Hyb.rect(clampedX + 2, ry, bw - 4, rowH, Hyb.KEY_HOVER);
            }
            Hyb.text(Hyb.fit(e.label(), bw - 12), clampedX + 6, ry + 3, e.active() ? Hyb.GOLD : Hyb.INK);
            hits.add(new Hit(clampedX + 2, ry, bw - 4, rowH, e.action()));
        }
    }

    public boolean mouseClicked(final double mx, final double my) {
        if (nodeId == null) return false;
        for (final Hit hit : hits) {
            if (hit.contains(mx, my)) {
                hit.action().run();
                close();
                return true;
            }
        }
        close();
        return false;
    }

    private static List<Entry> buildEntries(final BoardSession session, final Node n) {
        final List<Entry> entries = new ArrayList<>();
        if (n.isPower()) {
            final PowerSource src = PowerRegistry.get(n.powerSource);
            if (src != null) {
                for (final PowerSetting setting : src.settings()) {
                    if (setting instanceof final PowerSetting.Select sel && !sel.options().isEmpty()) {
                        final String cur = n.powerSettings.getOrDefault(sel.id(), sel.defaultKey());
                        for (final PowerSetting.Option opt : sel.options()) {
                            if (entries.size() >= 14) break;
                            entries.add(new Entry(
                                    sel.label() + ": " + opt.label(),
                                    opt.key().equals(cur),
                                    () -> session.edit(() -> {
                                        n.powerSettings.put(sel.id(), opt.key());
                                        PowerPorts.build(n);
                                    })));
                        }
                    } else if (setting instanceof final PowerSetting.Toggle tog) {
                        final boolean cur = Boolean.parseBoolean(
                                n.powerSettings.getOrDefault(tog.id(), String.valueOf(tog.defaultOn())));
                        entries.add(new Entry(
                                tog.label() + ": " + Lang.tr(cur ? "planomega.toggle.on" : "planomega.toggle.off"),
                                cur,
                                () -> session.edit(() -> {
                                    n.powerSettings.put(tog.id(), String.valueOf(!cur));
                                    PowerPorts.build(n);
                                })));
                    }
                }
            }
            return entries;
        }

        final boolean isMulti = n.machineConfig.getBoolean(Settings.GT_MULTIBLOCK.key());
        final int curParallels = n.machineConfig.getInt(Settings.PARALLELS.key());
        final int curHeat = n.machineConfig.getInt(Settings.MACHINE_HEAT.key());
        final int recipeHeat = (int) n.properties.getOrDefault(GTKeys.COIL_HEAT, 0);

        entries.add(new Entry(Lang.tr("planomega.machine.singleblock"), !isMulti && curParallels <= 1, () -> session.edit(() -> {
            n.machineConfig.settings.put(Settings.GT_MULTIBLOCK.key(), false);
            n.machineConfig.settings.put(Settings.PARALLELS.key(), 1);
            n.machineConfig.settings.put(Settings.SPEED.key(), 100);
            n.machineConfig.settings.put(Settings.MACHINE_HEAT.key(), 0);
            SteamMachineConfig.clear(n.machineConfig.settings);
        })));
        entries.add(new Entry(Lang.tr("planomega.machine.multiblock"), isMulti && curParallels <= 1 && curHeat == 0, () -> session.edit(() -> {
            n.machineConfig.settings.put(Settings.GT_MULTIBLOCK.key(), true);
            n.machineConfig.settings.put(Settings.PARALLELS.key(), 1);
            n.machineConfig.settings.put(Settings.SPEED.key(), 100);
            SteamMachineConfig.clear(n.machineConfig.settings);
        })));
        for (final int p : new int[] { 4, 16, 64, 256 }) {
            entries.add(new Entry(Lang.tr("planomega.machine.parallel", p), isMulti && curParallels == p, () -> session.edit(() -> {
                n.machineConfig.settings.put(Settings.GT_MULTIBLOCK.key(), true);
                n.machineConfig.settings.put(Settings.PARALLELS.key(), p);
                n.machineConfig.settings.put(Settings.SPEED.key(), 100);
                SteamMachineConfig.clear(n.machineConfig.settings);
            })));
        }
        final GTNAIntegration.SteamSpec steamSpec = GTNAIntegration.findSteamSpec(n.recipeTypeId);
        if (steamSpec != null) {
            final int curLevel = n.machineConfig.getInt(Settings.STEAM_LEVEL.key());
            for (final int casing : new int[] { GTNAIntegration.BRONZE, GTNAIntegration.STEEL }) {
                final GTNAIntegration.Level lv = steamSpec.level(casing);
                entries.add(new Entry(
                        Lang.tr(casing == GTNAIntegration.STEEL ? "planomega.machine.steam_steel"
                                : "planomega.machine.steam_bronze", lv.parallel()),
                        curLevel == casing,
                        () -> session.edit(() -> SteamMachineConfig.apply(n.machineConfig.settings, lv, casing))));
            }
            if (curLevel > 0 && steamSpec.overclock()) {
                final int curOc = n.machineConfig.getInt(Settings.STEAM_OC.key());
                for (int oc = 0; oc <= 4; oc++) {
                    final int o = oc;
                    entries.add(new Entry(Lang.tr("planomega.machine.steam_overclock", oc), curOc == oc, () -> session.edit(() ->
                            n.machineConfig.settings.put(Settings.STEAM_OC.key(), o))));
                }
            }
        }
        if (recipeHeat > 0) {
            for (final GTCEuCoils.Coil coil : GTCEuCoils.ALL) {
                entries.add(new Entry(
                        coil.name() + " (" + coil.temperature() + "K)",
                        curHeat == coil.temperature(),
                        () -> session.edit(() -> {
                            n.machineConfig.settings.put(Settings.GT_MULTIBLOCK.key(), true);
                            n.machineConfig.settings.put(Settings.MACHINE_HEAT.key(), coil.temperature());
                        })));
            }
        }
        return entries;
    }
}
