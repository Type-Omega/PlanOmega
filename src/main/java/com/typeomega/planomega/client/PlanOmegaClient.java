package com.typeomega.planomega.client;

import com.typeomega.planomega.client.hologram.HologramClientManager;
import com.typeomega.planomega.client.hologram.HologramRenderer;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.integration.IntegrationBridge;
import com.typeomega.planomega.integration.PendingRecipeQueue;
import com.typeomega.planomega.power.game.PowerPorts;
import com.typeomega.planomega.recipe.RecipeCatalogManager;
import com.typeomega.planomega.ui.BoardScreen;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * Client-only initialization: registers keybindings, client commands, recipe catalog,
 * EMI/JEI hovered lookup shortcut, and factory hologram overlays.
 */
public final class PlanOmegaClient {

    private PlanOmegaClient() {}

    public static void init(final IEventBus modBus) {
        Node.powerBuilder = PowerPorts::build;
        modBus.addListener(PlanOmegaKeybinds::register);
        MinecraftForge.EVENT_BUS.addListener(PlanOmegaClient::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(PlanOmegaClient::onScreenKeyPressed);
        PlanOmegaCommands.registerEvents();
        RecipeCatalogManager.registerEvents();
        HologramClientManager.registerEvents();
        HologramRenderer.registerEvents();
    }

    private static void onClientTick(final TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        while (PlanOmegaKeybinds.OPEN_PLANNER.consumeClick()) {
            if (!(mc.screen instanceof BoardScreen)) {
                mc.setScreen(new BoardScreen());
            }
        }
        HologramClientManager.handleKeybinds(mc);
    }

    private static void onScreenKeyPressed(final ScreenEvent.KeyPressed.Pre event) {
        if (event.getScreen() instanceof BoardScreen) return;
        if (!PlanOmegaKeybinds.ADD_FROM_XEI.matches(event.getKeyCode(), event.getScanCode())) return;
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        final double mx = mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / Math.max(1, mc.getWindow().getScreenWidth());
        final double my = mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / Math.max(1, mc.getWindow().getScreenHeight());

        final Optional<IntegrationBridge.XeiLookup> lookup = IntegrationBridge.readHoveredFromXei(event.getScreen(), mx, my);
        if (lookup.isPresent()) {
            event.setCanceled(true);
            if (PendingRecipeQueue.enqueueLookup(lookup.get())) {
                mc.setScreen(new BoardScreen());
            } else {
                mc.player.displayClientMessage(Component.translatable("planomega.toast.recipe_not_found"), true);
            }
        }
    }
}
