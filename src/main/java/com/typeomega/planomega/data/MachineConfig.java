/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/MachineConfig.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data;

import com.typeomega.planomega.data.effect.EffectResult;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.properties.RecipeProperty;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class MachineConfig {

    public String profileId;
    public final Map<String, Object> settings = new HashMap<>();
    public final Map<Integer, Float> inputConsumption = new HashMap<>();
    public final Map<Integer, Float> outputProductivity = new HashMap<>();

    private final Node parentRef;

    public MachineConfig(final Node parentRef) {
        this(parentRef, MachineProfileRegistry.get(MachineProfileRegistry.defaultId()));
    }

    public MachineConfig(final Node parentRef, @Nullable final MachineProfile requested) {
        this.parentRef = parentRef;
        // EN: Fall back to the default profile when a chart was saved with a missing mod or profile id.
        // PT: Volta ao perfil padrão quando um gráfico foi salvo com um mod ou id de perfil ausente.
        // ZH: 当图表保存时使用的模组或配置 ID 缺失时，回退到默认配置。
        final MachineProfile profile = requested != null
                ? requested
                : MachineProfileRegistry.get(MachineProfileRegistry.defaultId());
        if (profile != null) {
            this.profileId = profile.id();
            for (final SettingDef<?> def : profile.settings()) {
                settings.putIfAbsent(def.key, def.defaultValue);
            }
        } else {
            this.profileId = MachineProfileRegistry.defaultId();
        }
        settings.putIfAbsent(Settings.MACHINES.key(), Settings.MACHINES.def().defaultValue);
    }

    @NotNull
    public MachineProfile getProfile() {
        final MachineProfile p = MachineProfileRegistry.get(profileId);
        if (p != null) return p;
        final MachineProfile def = MachineProfileRegistry.get(MachineProfileRegistry.defaultId());
        if (def != null) return def;
        return MachineProfile.builder(MachineProfileRegistry.defaultId(), "Default").build();
    }

    public int getInt(final String key) {
        final Object v = settings.get(key);
        return v instanceof final Number n ? n.intValue() : 0;
    }

    public boolean getBoolean(final String key) {
        final Object v = settings.get(key);
        return v instanceof final Boolean b && b;
    }

    public String getString(final String key) {
        final Object v = settings.get(key);
        return v instanceof final String s ? s : "";
    }

    public void setInt(final String key, final int value) {
        settings.put(key, value);
        parentRef.refresh();
    }

    public void setBoolean(final String key, final boolean value) {
        settings.put(key, value);
        parentRef.refresh();
    }

    public void setString(final String key, final String value) {
        settings.put(key, value);
        parentRef.refresh();
    }

    public void seedRouteDefaults() {
        final RecipeContext ctx = new RecipeContext(parentRef.properties);
        final MachineProfile profile = getProfile();
        final Map<String, Object> defaults = profile.effectComputer().routeDefaults(ctx);
        if (defaults.isEmpty()) return;
        for (final Map.Entry<String, Object> e : defaults.entrySet()) {
            final Object current = settings.get(e.getKey());
            if (current == null) {
                settings.put(e.getKey(), e.getValue());
                continue;
            }
            final Object profileDefault = profile.settings().stream()
                    .filter(def -> def.key.equals(e.getKey()))
                    .map(def -> def.defaultValue)
                    .findFirst()
                    .orElse(null);
            if (profileDefault != null && current.equals(profileDefault)) {
                settings.put(e.getKey(), e.getValue());
            }
        }
    }

    public static BiFunction<Node, MachineConfig, EffectResult> nodeEffect = (node, cfg) -> null;

    @NotNull
    public EffectResult computeEffect(final Map<RecipeProperty<?>, Object> properties) {
        if (parentRef != null) {
            final EffectResult web = nodeEffect.apply(parentRef, this);
            if (web != null) return web;
        }
        final MachineProfile profile = getProfile();
        EffectResult result = profile.effectComputer().compute(settings, new RecipeContext(properties));
        final int tickMod = MachineProfile.getInt(settings, Settings.TICK_MODIFIER.key(), 100);
        if (tickMod > 0 && tickMod != 100) {
            final double factor = 100.0 / tickMod;
            final int newDuration = Math.max(1, (int) Math.round(result.durationTicks() * factor));
            final long newEnergyPerT = Math.round(result.energyPerT() / factor);
            result = new EffectResult(newDuration, newEnergyPerT, result.throughputFactor());
        }
        return result;
    }

    public void copySettingsFrom(final MachineConfig other) {
        final Object count = settings.get(Settings.MACHINES.key());
        settings.clear();
        settings.putAll(other.settings);
        if (count != null) settings.put(Settings.MACHINES.key(), count);
    }

    public int getMachineCount() {
        return getInt(Settings.MACHINES.key());
    }

    public void setMachineCount(final int count) {
        settings.put(Settings.MACHINES.key(), count);
    }

    public float inputMultiplier(final int inputIndex) {
        return inputConsumption.getOrDefault(inputIndex, 1.0f);
    }

    public float outputMultiplier(final int outputIndex) {
        return outputProductivity.getOrDefault(outputIndex, 1.0f);
    }

    public boolean hasAnyBoost() {
        if (!MachineProfileRegistry.defaultId().equals(profileId)) return true;
        final MachineProfile p = getProfile();
        for (final SettingDef<?> def : p.settings()) {
            final Object val = settings.get(def.key);
            if (val != null && !val.equals(def.defaultValue)) return true;
        }
        return !inputConsumption.isEmpty() || !outputProductivity.isEmpty();
    }
}
