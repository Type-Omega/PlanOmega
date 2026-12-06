/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/Settings.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data;

import java.util.List;
import java.util.function.BiFunction;
import org.jetbrains.annotations.NotNull;

public enum Settings {

    // ── int settings ──
    DURATION_TICKS("duration_ticks", 0, 0, 1_000_000, (v, c) -> v > 0 ? v + "t" : null),
    AMP("amp", 1, 1, 16_777_216, (v, c) -> "A" + v),
    SPEED("speed", 100, 10, 10_000, (v, c) -> "\u23F1" + v + "%"),
    TICK_MODIFIER("tick_modifier", 100, 10, 10_000, (v, c) -> "\u23E9" + v + "%"),
    PARALLELS("parallels", 1, 1, 4096, (v, c) -> "\u2225" + v),
    MACHINES("machines", 1, 1, 4096, (v, c) -> "\u00D7" + v),

    MACHINE_HEAT("machine_heat", 0, 0, 100_000, (v, c) -> "M" + v),
    RECIPE_HEAT("recipe_heat", 0, 0, 100_000, (v, c) -> "R" + v),
    HEAT_DISCOUNT_MULT("heat_discount_mult", 100, 0, 200),

    EUT_DISCOUNT("eut_discount", 0, 0, 100, (v, c) -> "D" + v + "%"),
    EUT_INCREASE_PER_OC("eut_increase_per_oc", 400, 100, 1000, (v, c) -> "EU\u00D7" + (v / 100)),
    DURATION_DECREASE_PER_OC("duration_decrease_per_oc", 200, 100, 1000, (v, c) -> "Spd\u00D7" + (v / 100)),
    MAX_OVERCLOCKS("max_overclocks", 0, 0, 64, (v, c) -> "OC" + v),
    MAX_REGULAR_OC("max_regular_oc", 0, 0, 64, (v, c) -> "Rg" + v),
    MAX_TIER_SKIPS("max_tier_skips", 0, 0, 10, (v, c) -> "Sk" + v),

    FUEL_EFFICIENCY("fuel_efficiency", 100, 1, 1000),

    ENERGY_PER_TICK("energy_per_tick", 10, 1, 10_000),
    RF_PER_TICK("rf_per_tick", 80, 1, 10_000),
    INPUTS_PER_TICK("inputs_per_tick", 1, 1, 10_000),

    STEAM_EUT_DISCOUNT("steam_eut_discount", 100, 1, 10_000, (v, c) -> "\u2622" + v + "%"),
    STEAM_DURATION_MODIFIER("steam_duration_modifier", 100, 1, 10_000, (v, c) -> "\u23F1" + v + "%"),
    // EN: GTNA large steam machine (set from LargeSteamSpecs by the machine menu): casing level 1 bronze, 2 steel;
    // EN: time in basis points, EU/t in percent (per parallel), recipe tier cap, steam overclock 0-4.
    // PT: Máquina grande a vapor do GTNA (vinda do LargeSteamSpecs pelo menu): nível 1 bronze, 2 aço; tempo em
    // PT: pontos-base, EU/t em porcento (por paralelo), teto de tier da receita, overclock a vapor 0-4.
    // ZH: GTNA 大型蒸汽机器（由菜单从 LargeSteamSpecs 设置）：1 青铜、2 钢；时间以万分比、EU/t 以百分比（每并行），
    // ZH: 配方等级上限，蒸汽超频 0-4。
    STEAM_LEVEL("steam_level", 0, 0, 2, (v, c) -> v == 1 ? "Bronze" : v == 2 ? "Steel" : null),
    STEAM_DURATION_BP("steam_duration_bp", 10_000, 1, 1_000_000),
    STEAM_EU_PCT("steam_eu_pct", 100, 1, 1_000_000),
    STEAM_MAX_TIER("steam_max_tier", 14, 0, 14),
    STEAM_OC("steam_oc", 0, 0, 4, (v, c) -> v > 0 ? "SOC" + v : null),

    // ── bool settings ──
    PERFECT_OC("perfect_oc", false, (v, c) -> v ? "P" : null),
    HEAT_OC("heat_oc", true, (v, c) -> v ? "H" : null),
    HEAT_DISCOUNT("heat_discount", false, (v, c) -> v ? "D" : null),
    LASER_OC("laser_oc", false, (v, c) -> v ? "L" : null),
    UNLIMITED_SKIPS("unlimited_skips", false, (v, c) -> v ? "\u221ET" : null),
    NO_OVERCLOCK("no_overclock", false, (v, c) -> v ? "NO" : null),
    GT_MULTIBLOCK("gt_multiblock", false, (v, c) -> v ? "M" : null),

    // ── enum-type settings ──
    VOLTAGE(
            "voltage",
            "OFF",
            List.of("OFF", "ULV", "LV", "MV", "HV", "EV", "IV", "LuV", "ZPM", "UV", "UHV", "UEV", "UIV", "UXV", "OpV", "MAX"),
            (v, c) -> {
                if ("OFF".equals(v)) return null;
                return c.getBoolean(PERFECT_OC.key()) ? v + "P" : v;
            }),
    BURNABLE_OVERRIDE("burnable_override", "OFF", List.of("OFF", "IN", "OUT"), (v, c) -> null);

    private final SettingDef<?> def;

    Settings(final String key, final int defaultValue, final int min, final int max) {
        this.def = SettingDef.intDef(key, defaultValue, min, max);
    }

    Settings(
            final String key,
            final int defaultValue,
            final int min,
            final int max,
            final BiFunction<Integer, MachineConfig, String> badgeFn) {
        this.def = SettingDef.intDef(key, defaultValue, min, max, badgeFn);
    }

    Settings(final String key, final boolean defaultValue, final BiFunction<Boolean, MachineConfig, String> badgeFn) {
        this.def = SettingDef.boolDef(key, defaultValue, badgeFn);
    }

    Settings(
            final String key,
            final String defaultValue,
            final List<String> options,
            final BiFunction<String, MachineConfig, String> badgeFn) {
        this.def = SettingDef.enumDef(key, defaultValue, options, badgeFn);
    }

    @NotNull
    public SettingDef<?> def() {
        return def;
    }

    @NotNull
    public String key() {
        return def.key;
    }
}
