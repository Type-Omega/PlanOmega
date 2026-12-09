package com.typeomega.planomega.integration.jei;

import com.typeomega.planomega.PlanOmega;
import com.typeomega.planomega.integration.IntegrationBridge.XeiLookup;
import com.typeomega.planomega.integration.PendingRecipeQueue;
import com.typeomega.planomega.ui.BoardScreen;
import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * JEI plugin for Plan Omega, capturing {@link IJeiRuntime} for hovered lookups.
 */
@JeiPlugin
public final class JeiPlanOmegaPlugin implements IModPlugin {

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(PlanOmega.MOD_ID, "jei_plugin");
    private static volatile @Nullable IJeiRuntime jeiRuntime;
    private static volatile boolean eventsRegistered = false;
    private static volatile @Nullable XeiLookup lastHoveredLookup;

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void onRuntimeAvailable(final IJeiRuntime runtime) {
        jeiRuntime = runtime;
        if (!eventsRegistered) {
            eventsRegistered = true;
            MinecraftForge.EVENT_BUS.addListener(JeiPlanOmegaPlugin::onScreenInit);
            MinecraftForge.EVENT_BUS.addListener(JeiPlanOmegaPlugin::onScreenRender);
        }
    }

    private static void onScreenRender(final ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof IRecipesGui)) return;
        getHovered(event.getScreen(), event.getMouseX(), event.getMouseY())
                .ifPresent(lookup -> lastHoveredLookup = lookup);
    }

    private static void onScreenInit(final ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof IRecipesGui)) return;
        final Screen screen = event.getScreen();
        final Button btn = Button.builder(Component.literal("+"), b -> {
            final Minecraft mc = Minecraft.getInstance();
            final double mx = mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / Math.max(1, mc.getWindow().getScreenWidth());
            final double my = mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / Math.max(1, mc.getWindow().getScreenHeight());
            final XeiLookup lookup = getHovered(screen, mx, my).orElse(lastHoveredLookup);
            if (lookup != null && PendingRecipeQueue.enqueueLookup(lookup)) {
                mc.setScreen(new BoardScreen());
            } else if (mc.player != null) {
                mc.player.displayClientMessage(Component.translatable("planomega.toast.recipe_not_found"), true);
            }
        }).bounds(screen.width - 22, 6, 16, 16).build();
        event.addListener(btn);
    }

    public static Optional<XeiLookup> getHovered(final Screen screen, final double mouseX, final double mouseY) {
        final IJeiRuntime rt = jeiRuntime;
        if (rt == null) return Optional.empty();
        final var ingOpt = rt.getIngredientListOverlay().getIngredientUnderMouse();
        if (ingOpt.isPresent()) {
            return Optional.ofNullable(toLookup(ingOpt.get()));
        }
        return Optional.empty();
    }

    @Nullable
    private static XeiLookup toLookup(final ITypedIngredient<?> typed) {
        final var itemOpt = typed.getItemStack();
        if (itemOpt.isPresent() && !itemOpt.get().isEmpty()) {
            final ResourceLocation id = ForgeRegistries.ITEMS.getKey(itemOpt.get().getItem());
            if (id != null) return new XeiLookup(null, "item:" + id, null);
        }
        final var fluidOpt = typed.getIngredient(ForgeTypes.FLUID_STACK);
        if (fluidOpt.isPresent() && !fluidOpt.get().isEmpty()) {
            final FluidStack fs = fluidOpt.get();
            final ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fs.getFluid());
            if (id != null) return new XeiLookup(null, "fluid:" + id, null);
        }
        return null;
    }
}
