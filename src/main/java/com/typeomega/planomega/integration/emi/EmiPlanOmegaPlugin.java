package com.typeomega.planomega.integration.emi;

import com.typeomega.planomega.integration.IntegrationBridge.XeiLookup;
import com.typeomega.planomega.integration.PendingRecipeQueue;
import com.typeomega.planomega.ui.BoardScreen;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.Widget;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * EMI entrypoint adding the {@code +} button on EMI recipe pages to send recipes to PlanOmega.
 */
@EmiEntrypoint
public final class EmiPlanOmegaPlugin implements EmiPlugin {

    @Override
    public void register(final EmiRegistry registry) {
        registry.addRecipeDecorator((recipe, widgets) -> {
            if (recipe == null) return;
            if (recipe.getId() == null && recipe.getBackingRecipe() == null && recipe.getOutputs().isEmpty()) return;
            final int btnSize = 12;
            final int bx = Math.max(0, widgets.getWidth() - btnSize - 2);
            widgets.add(new SendToPlannerWidget(recipe, new Bounds(bx, 2, btnSize, btnSize)));
        });
    }

    private static final class SendToPlannerWidget extends Widget {
        private final EmiRecipe recipe;
        private final Bounds bounds;

        private SendToPlannerWidget(final EmiRecipe recipe, final Bounds bounds) {
            this.recipe = recipe;
            this.bounds = bounds;
        }

        @Override
        public Bounds getBounds() {
            return bounds;
        }

        @Override
        public void render(final GuiGraphics gfx, final int mouseX, final int mouseY, final float delta) {
            final boolean hov = bounds.contains(mouseX, mouseY);
            gfx.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(), hov ? 0xE03C3E45 : 0xC026282D);
            gfx.renderOutline(bounds.x(), bounds.y(), bounds.width(), bounds.height(), hov ? 0xFFFFD257 : 0xFF52545C);
            final Font font = Minecraft.getInstance().font;
            gfx.drawString(font, "+", bounds.x() + 3, bounds.y() + 2, hov ? 0xFFFFD257 : 0xFFE8E9EE, false);
        }

        @Override
        public List<ClientTooltipComponent> getTooltip(final int mouseX, final int mouseY) {
            return List.of(ClientTooltipComponent.create(
                    Component.translatable("planomega.emi.add_recipe").getVisualOrderText()));
        }

        @Override
        public boolean mouseClicked(final int mouseX, final int mouseY, final int button) {
            if (button != 0 || !bounds.contains(mouseX, mouseY)) return false;
            boolean enqueued = PendingRecipeQueue.enqueueRecipe(recipe.getBackingRecipe());
            if (!enqueued && recipe.getId() != null) {
                enqueued = PendingRecipeQueue.enqueueById(recipe.getId().toString());
            }
            if (!enqueued && !recipe.getOutputs().isEmpty()) {
                final String rk = firstOutputKey(recipe.getOutputs().get(0));
                if (rk != null) {
                    enqueued = PendingRecipeQueue.enqueueLookup(new XeiLookup(null, rk, null));
                }
            }
            final Minecraft mc = Minecraft.getInstance();
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            if (enqueued) {
                mc.setScreen(new BoardScreen());
            } else if (mc.player != null) {
                mc.player.displayClientMessage(Component.translatable("planomega.toast.recipe_not_found"), true);
            }
            return true;
        }

        private static String firstOutputKey(final EmiStack stack) {
            final Object key = stack.getKey();
            if (key instanceof final Fluid fluid) {
                final ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fluid);
                return id != null ? "fluid:" + id : null;
            }
            final ItemStack is = stack.getItemStack();
            if (!is.isEmpty()) {
                final ResourceLocation id = ForgeRegistries.ITEMS.getKey(is.getItem());
                return id != null ? "item:" + id : null;
            }
            return null;
        }
    }
}
