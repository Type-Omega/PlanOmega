package com.typeomega.planomega.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

/**
 * Client keybindings for Plan Omega.
 */
public final class PlanOmegaKeybinds {

    public static final String CATEGORY = "key.categories.planomega";
    public static final KeyMapping OPEN_PLANNER = new KeyMapping(
            "key.planomega.open_planner",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F8,
            CATEGORY
    );

    public static final KeyMapping ADD_FROM_XEI = new KeyMapping(
            "key.planomega.add_from_xei",
            KeyConflictContext.GUI,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F9,
            CATEGORY
    );

    public static final KeyMapping PIN_HOLOGRAM = new KeyMapping(
            "key.planomega.pin_hologram",
            KeyConflictContext.IN_GAME,
            KeyModifier.SHIFT,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_H,
            CATEGORY
    );

    public static final KeyMapping TOGGLE_HOLOGRAMS = new KeyMapping(
            "key.planomega.toggle_holograms",
            KeyConflictContext.IN_GAME,
            KeyModifier.NONE,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_L,
            CATEGORY
    );

    public static final KeyMapping TOGGLE_HOLOGRAM_LINKS = new KeyMapping(
            "key.planomega.toggle_hologram_links",
            KeyConflictContext.IN_GAME,
            KeyModifier.SHIFT,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_L,
            CATEGORY
    );

    private PlanOmegaKeybinds() {
    }

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(OPEN_PLANNER);
        event.register(ADD_FROM_XEI);
        event.register(PIN_HOLOGRAM);
        event.register(TOGGLE_HOLOGRAMS);
        event.register(TOGGLE_HOLOGRAM_LINKS);
    }
}
