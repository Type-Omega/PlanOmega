/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/sound/Sfx.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui.sound;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

public enum Sfx {
    CLICK,
    HOVER,
    WIRE,
    UNWIRE,
    PIN,
    UNPIN,
    ARRANGE,
    SOLVE,
    ERROR,
    OPEN,
    CLOSE;

    public void play() {
        try {
            final var mc = Minecraft.getInstance();
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            }
        } catch (Throwable ignored) {}
    }

    public void play(final float pitch) {
        try {
            final var mc = Minecraft.getInstance();
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
            }
        } catch (Throwable ignored) {}
    }
}
