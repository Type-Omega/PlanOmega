package com.typeomega.planomega.harness;

import com.typeomega.planomega.data.MachineProfileRegistry;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.provider.DefaultProvider;

public final class GtnhFlowLoader {

    public static final String[] CORPUS = {};

    private GtnhFlowLoader() {}

    public static void ensureDefaultMachineProfile() {
        if (MachineProfileRegistry.get(MachineProfileRegistry.defaultId()) == null) {
            DefaultProvider.INSTANCE.register();
        }
    }

    public static Loaded load(final String name) {
        throw new UnsupportedOperationException("gtnh-flow YAML charts not bundled: " + name);
    }

    public record Loaded(Graph graph) {}
}
