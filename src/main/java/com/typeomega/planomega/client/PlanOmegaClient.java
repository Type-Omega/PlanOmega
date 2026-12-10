package com.typeomega.planomega.client;

import com.typeomega.planomega.api.RecipePropertyAPI;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Client-only initialization: registers keybindings, client commands, recipe catalog,
 * EMI/JEI hovered lookup shortcut, and factory hologram overlays.
 */
public final class PlanOmegaClient {

    private PlanOmegaClient() {}

    public static void init(final IEventBus modBus) {
        Node.powerBuilder = PowerPorts::build;
        installResourceColors();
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

    private static void installResourceColors() {
        RecipePropertyAPI.fluidColorHook = fs -> {
            if (fs == null || fs.isEmpty()) return -1;
            try {
                final int tint = IClientFluidTypeExtensions.of(fs.getFluid()).getTintColor(fs);
                if ((tint & 0xFF000000) != 0 && (tint & 0x00FFFFFF) != 0x00FFFFFF) {
                    return 0xFF000000 | (tint & 0x00FFFFFF);
                }
            } catch (final Throwable ignored) {}
            final ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fs.getFluid());
            final String path = id != null ? id.getPath() : "";
            if (path.contains("water")) return 0xFF3B82F6;
            if (path.contains("steam")) return 0xFFD4D8E0;
            if (path.equals("air")) return 0xFFB8C8DC;
            return pastelFromHash(id != null ? id.toString().hashCode() : 0);
        };
        RecipePropertyAPI.itemColorHook = st -> {
            if (st == null || st.isEmpty()) return -1;
            final ResourceLocation id = ForgeRegistries.ITEMS.getKey(st.getItem());
            return pastelFromHash(id != null ? id.toString().hashCode() : 0);
        };
    }

    private static int pastelFromHash(final int hash) {
        final float hue = ((hash & 0xFFFF) / 65535f);
        final int rgb = java.awt.Color.HSBtoRGB(hue, 0.58f, 0.92f);
        return 0xFF000000 | (rgb & 0x00FFFFFF);
    }
}
