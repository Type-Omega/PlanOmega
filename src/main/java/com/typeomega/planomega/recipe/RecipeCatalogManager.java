package com.typeomega.planomega.recipe;

import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.Plan;
import com.typeomega.planomega.power.game.PowerPorts;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RecipesUpdatedEvent;
import net.minecraftforge.common.MinecraftForge;

/**
 * Keeps {@link RecipeCatalog} synchronized with the active client {@code RecipeManager}
 * and wires {@link Node#recipeResolver}.
 */
public final class RecipeCatalogManager {

    private RecipeCatalogManager() {}

    public static void registerEvents() {
        Node.powerBuilder = PowerPorts::build;
        Node.recipeResolver = id -> {
            RecipeCatalog.ensureBuilt();
            return RecipeCatalog.get().findById(id);
        };
        MinecraftForge.EVENT_BUS.addListener((RecipesUpdatedEvent event) -> {
            RecipeCatalog.rebuild(event.getRecipeManager());
            Plan.refreshLoadedNodes();
        });
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            Plan.unloadPlan();
            RecipeCatalog.rebuild(null);
        });
    }

    public static void rebuildFromClient() {
        final var mc = Minecraft.getInstance();
        if (mc.level != null) {
            RecipeCatalog.rebuild(mc.level.getRecipeManager());
        }
    }
}
