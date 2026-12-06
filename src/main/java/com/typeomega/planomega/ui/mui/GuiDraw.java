package com.typeomega.planomega.ui.mui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * Immediate-mode 1.20.1 {@link GuiGraphics} drawing layer mirroring ModularUI2's {@code GuiDraw} API
 * so ported GTNH Planner widgets draw identically without rewriting every call site.
 */
public final class GuiDraw {

    @Nullable
    private static GuiGraphics current;

    private GuiDraw() {}

    public static void begin(final GuiGraphics graphics) {
        current = graphics;
    }

    public static void end() {
        current = null;
    }

    public static GuiGraphics graphics() {
        if (current == null) {
            throw new IllegalStateException("GuiDraw.graphics() called outside render");
        }
        return current;
    }

    public static void drawRect(final float x, final float y, final float w, final float h, final int color) {
        if (current == null || w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        final int x0 = Math.round(x);
        final int y0 = Math.round(y);
        final int x1 = Math.round(x + w);
        final int y1 = Math.round(y + h);
        if (x1 > x0 && y1 > y0) {
            current.fill(x0, y0, x1, y1, color);
        }
    }

    public static void drawText(
            final String text, final float x, final float y, final float scale, final int color, final boolean shadow) {
        if (current == null || text == null || text.isEmpty()) return;
        final Font font = Minecraft.getInstance().font;
        final PoseStack pose = current.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        if (scale != 1.0f) {
            pose.scale(scale, scale, 1.0f);
        }
        current.drawString(font, text, 0, 0, color, shadow);
        pose.popPose();
    }

    public static void drawItem(final ItemStack stack, final int x, final int y, final float w, final float h) {
        if (current == null || stack == null || stack.isEmpty()) return;
        final PoseStack pose = current.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        if (w != 16f || h != 16f) {
            pose.scale(w / 16f, h / 16f, 1.0f);
        }
        current.renderItem(stack, 0, 0);
        pose.popPose();
    }

    public static void drawFluidTexture(
            final FluidStack fluid, final float x, final float y, final float w, final float h) {
        if (current == null || fluid == null || fluid.isEmpty()) return;
        final IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fluid.getFluid());
        final ResourceLocation tex = ext.getStillTexture(fluid);
        if (tex == null) return;
        final TextureAtlasSprite sprite =
                Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(tex);
        final int tint = ext.getTintColor(fluid);
        final float a = ((tint >>> 24) & 0xFF) / 255f;
        final float r = ((tint >>> 16) & 0xFF) / 255f;
        final float g = ((tint >>> 8) & 0xFF) / 255f;
        final float b = (tint & 0xFF) / 255f;
        RenderSystem.setShaderColor(r, g, b, a > 0 ? a : 1.0f);
        current.blit(Math.round(x), Math.round(y), 0, Math.round(w), Math.round(h), sprite);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    public static void enableScissor(final int x, final int y, final int w, final int h) {
        if (current != null) {
            current.enableScissor(x, y, x + w, y + h);
        }
    }

    public static void disableScissor() {
        if (current != null) {
            current.disableScissor();
        }
    }
}
