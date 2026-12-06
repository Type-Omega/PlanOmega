/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/MachineProfileRegistry.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data;

import java.util.HashMap;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class MachineProfileRegistry {

    private static final Map<String, MachineProfile> profiles = new HashMap<>();

    public static void register(final MachineProfile profile) {
        profiles.put(profile.id(), profile);
    }

    @Nullable
    public static MachineProfile get(final String id) {
        return profiles.get(id);
    }

    @NotNull
    public static String defaultId() {
        return "minecraft";
    }

    public static void reset() {
        profiles.clear();
    }

    private MachineProfileRegistry() {}
}
