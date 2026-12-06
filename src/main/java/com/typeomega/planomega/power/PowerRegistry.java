/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/power/PowerRegistry.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.power;

import com.typeomega.planomega.power.sources.Engines;
import com.typeomega.planomega.power.sources.Singleblocks;
import com.typeomega.planomega.power.sources.SteamMakers;
import com.typeomega.planomega.power.sources.Turbines;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

public final class PowerRegistry {

    private static volatile List<PowerSource> allSources = buildAll();
    private static volatile Map<String, PowerSource> byId = index(allSources);

    private static List<PowerSource> buildAll() {
        final List<PowerSource> out = new ArrayList<>();
        out.add(CustomRate.SOURCE);
        out.add(FluidTank.SOURCE);
        out.addAll(Singleblocks.sources());
        out.addAll(Engines.sources());
        out.addAll(SteamMakers.sources());
        out.addAll(Turbines.sources());
        return List.copyOf(out);
    }

    public static synchronized void rebuild() {
        final List<PowerSource> next = buildAll();
        allSources = next;
        byId = index(next);
    }

    public static List<PowerSource> sources() {
        return allSources;
    }

    private static Map<String, PowerSource> index(final List<PowerSource> list) {
        final Map<String, PowerSource> map = new LinkedHashMap<>();
        for (final PowerSource s : list) map.put(s.id(), s);
        return Map.copyOf(map);
    }

    private PowerRegistry() {}

    public static List<PowerSource> all() {
        return allSources;
    }

    public static List<PowerSource> generators() {
        return allSources.stream().filter(s -> s.group() != PowerGroup.OTHER).toList();
    }

    public static List<PowerSource> others() {
        return List.of(CustomRate.SOURCE, FluidTank.SOURCE);
    }

    @Nullable
    public static PowerSource get(final String id) {
        return byId.get(id);
    }
}
