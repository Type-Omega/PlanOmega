package com.typeomega.planomega.data.provider;

import java.util.List;

/**
 * GTCEu Modern 7.5.3 heating coil definitions.
 * Source: {@code com.gregtechceu.gtceu.common.block.CoilBlock.CoilType}.
 */
public final class GTCEuCoils {

    public record Coil(String id, String name, int temperature) {}

    public static final List<Coil> ALL = List.of(
            new Coil("cupronickel", "Cupronickel", 1800),
            new Coil("kanthal", "Kanthal", 2700),
            new Coil("nichrome", "Nichrome", 3600),
            new Coil("rtm_alloy", "RTM Alloy", 4500),
            new Coil("hssg", "HSS-G", 5400),
            new Coil("naquadah", "Naquadah", 7200),
            new Coil("trinium", "Trinium", 9001),
            new Coil("tritanium", "Tritanium", 10800));

    private GTCEuCoils() {}
}
