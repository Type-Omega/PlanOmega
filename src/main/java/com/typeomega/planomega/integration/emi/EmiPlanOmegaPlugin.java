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
 * EMI entrypoint adding the {@code P} button on EMI recipe pages to send recipes to PlanOmega.
 */
@EmiEntrypoint
public final class EmiPlanOmegaPlugin implements EmiPlugin {

    @Override
    public void register(final EmiRegistry registry) {
        registry.addRecipeDecorator((recipe, widgets) -> {
            if (recipe == null) return;
            if (recipe.getId() == null && recipe.getBackingRecipe() == null && recipe.getOutputs().isEmpty()) return;
            // EN: Stay strictly inside [0, widgets.getHeight()] so the button never overlaps the next recipe.
            // PT: Mantém estritamente dentro de [0, widgets.getHeight()] para nunca sobrepor a próxima receita.
            // ZH: 严格保持在 [0, widgets.getHeight()] 内，避免遮挡下一条配方。
            final int btnSize = 12;
            final int bx;
            final int by;
            if (widgets.getHeight() >= 42) {
                bx = widgets.getWidth() + 5;
                by = widgets.getHeight() - 26;
            } else {
                bx = widgets.getWidth() + 19;
                by = Math.max(0, widgets.getHeight() - btnSize);
            }
            widgets.add(new SendToPlannerWidget(recipe, new Bounds(bx, by, btnSize, btnSize)));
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
            final int x0 = bounds.x();
            final int y0 = bounds.y();
            final int x1 = bounds.right();
            final int y1 = bounds.bottom();
            // Native Minecraft/EMI beveled button matching Fill Recipe
            gfx.fill(x0, y0, x1, y1, hov ? 0xFFFFFFFF : 0xFF000000);
            gfx.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, hov ? 0xFF9E9E9E : 0xFF8B8B8B);
            gfx.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, hov ? 0xFFFFFFFF : 0xFFC6C6C6);
            gfx.fill(x0 + 1, y0 + 1, x0 + 2, y1 - 1, hov ? 0xFFFFFFFF : 0xFFC6C6C6);
            gfx.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, 0xFF555555);
            gfx.fill(x1 - 2, y0 + 1, x1 - 1, y1 - 1, 0xFF555555);
            final Font font = Minecraft.getInstance().font;
            gfx.drawString(font, "P", x0 + 3, y0 + 2, 0xFFFFFFFF, true);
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
