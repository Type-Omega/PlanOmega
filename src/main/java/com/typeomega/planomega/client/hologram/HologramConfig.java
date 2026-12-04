package com.typeomega.planomega.client.hologram;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Client-side configuration for the PlanOmega factory hologram overlay.
 */
public final class HologramConfig {

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue MAX_RANGE;
    public static final ForgeConfigSpec.DoubleValue LABEL_SCALE;
    public static final ForgeConfigSpec.DoubleValue FADE_START_FRACTION;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("factoryHologram");

        MAX_RANGE = builder
                .comment("Maximum render distance (in blocks) for factory hologram labels and links.")
                .defineInRange("maxRange", 48.0, 8.0, 256.0);

        LABEL_SCALE = builder
                .comment("Scale multiplier for floating factory hologram labels.")
                .defineInRange("labelScale", 1.0, 0.25, 4.0);

        FADE_START_FRACTION = builder
                .comment("Fraction of maxRange where labels begin fading out (e.g. 0.75 = 75% of maxRange).")
                .defineInRange("fadeStartFraction", 0.75, 0.1, 1.0);

        builder.pop();
        SPEC = builder.build();
    }

    private HologramConfig() {
    }

    public static double maxRange() {
        return MAX_RANGE.get();
    }

    public static double labelScale() {
        return LABEL_SCALE.get();
    }

    public static double fadeStartFraction() {
        return FADE_START_FRACTION.get();
    }
}
