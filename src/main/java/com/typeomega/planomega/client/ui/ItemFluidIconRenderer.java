package com.typeomega.planomega.client.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.typeomega.planomega.model.ResourceKey;
import com.typeomega.planomega.model.ResourceKind;
import com.typeomega.planomega.model.VoltageTier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.tags.ITag;
import net.minecraftforge.registries.tags.ITagManager;
import org.jetbrains.annotations.Nullable;

import java.awt.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Renders cached {@link ItemStack} icons, fluid color swatches, and cycling {@link ResourceKind#TAG}
 * representative icons for {@link ResourceKey} entries.
 */
public final class ItemFluidIconRenderer {

    private static final Map<String, ItemStack> ITEM_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Fluid> FLUID_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Integer> FLUID_COLOR_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Integer> RESOURCE_COLOR_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, List<ItemStack>> TAG_ITEM_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, List<Integer>> TAG_FLUID_COLOR_CACHE = new ConcurrentHashMap<>();

    private ItemFluidIconRenderer() {
    }

    public static void clearCache() {
        ITEM_CACHE.clear();
        FLUID_CACHE.clear();
        FLUID_COLOR_CACHE.clear();
        RESOURCE_COLOR_CACHE.clear();
        TAG_ITEM_CACHE.clear();
        TAG_FLUID_COLOR_CACHE.clear();
    }

    public static void render(GuiGraphics gfx, ResourceKey key, int x, int y, int size) {
        if (key.kind() == ResourceKind.FLUID) {
            renderFluid(gfx, key.id(), x, y, size);
            return;
        }
        if (key.kind() == ResourceKind.ENERGY) {
            gfx.fill(x + 1, y + 1, x + size - 1, y + size - 1, ResourceKind.ENERGY.color());
            return;
        }
        if (key.kind() == ResourceKind.TAG) {
            renderTag(gfx, key.id(), x, y, size);
            return;
        }

        ItemStack stack = resolveItemStack(key.id());
        if (stack.isEmpty()) {
            gfx.fill(x + 1, y + 1, x + size - 1, y + size - 1, key.kind().color());
            return;
        }

        renderItemStack(gfx, stack, x, y, size);
    }

    /**
     * Renders a machine definition's item icon, falling back to a tier-colored badge when
     * no concrete machine item is registered.
     */
    public static void renderMachineIcon(
            GuiGraphics gfx,
            @Nullable String machineId,
            int tier,
            int x,
            int y,
            int size
    ) {
        if (machineId != null && !machineId.isBlank()) {
            ItemStack stack = resolveItemStack(machineId);
            if (!stack.isEmpty()) {
                renderItemStack(gfx, stack, x, y, size);
                return;
            }
        }
        int tierColor = Theme.gtTierBg(tier);
        gfx.fill(x, y, x + size, y + size, 0xFF14161A);
        gfx.fill(x + 1, y + 1, x + size - 1, y + size - 1, Theme.withAlpha(tierColor, 0x55));
        gfx.fill(x + 3, y + 3, x + size - 3, y + size - 3, tierColor);
    }

    /**
     * Renders a machine's 3D isometric block/controller model in the card's center well,
     * with a soft drop shadow and a 3D isometric tier-cube fallback when unregistered.
     *
     * // EN: 3D isometric machine model renderer for the card center well.
     * // PT: Renderizador 3D isométrico do modelo de máquina para o poço central do cartão.
     * // ZH: 用于卡片中心槽的 3D 等距机器方块模型渲染器。
     */
    public static void renderIsometricMachine(
            GuiGraphics gfx,
            @Nullable String machineId,
            int tier,
            int x,
            int y,
            int size
    ) {
        // Soft drop shadow beneath the 3D machine
        gfx.fill(x + 8, y + size - 10, x + size - 8, y + size - 2, 0x48000000);
        gfx.fill(x + 14, y + size - 12, x + size - 14, y + size, 0x30000000);

        if (machineId != null && !machineId.isBlank()) {
            ItemStack stack = resolveItemStack(machineId);
            if (!stack.isEmpty()) {
                renderItemStack(gfx, stack, x, y, size);
                return;
            }
        }
        // Fallback: crisp isometric 3D machine casing in the GT tier color
        int base = Theme.gtTierBg(tier);
        int topCol = Theme.mix(0xFFFFFFFF, base, 0.25f);
        int leftCol = Theme.mix(0xFF000000, base, 0.15f);
        int rightCol = Theme.mix(0xFF000000, base, 0.42f);
        int cx = x + size / 2;
        int cy = y + size / 2;
        int r = Math.max(12, size / 3);
        // Top diamond
        for (int dy = -r / 2; dy <= r / 2; dy++) {
            int halfW = r - Math.abs(dy) * 2;
            if (halfW > 0) {
                gfx.fill(cx - halfW, cy - r / 2 + dy, cx + halfW, cy - r / 2 + dy + 1, topCol);
            }
        }
        // Left & right faces
        for (int row = 0; row < r; row++) {
            int yTop = cy + row;
            gfx.fill(cx - r, yTop - r / 2 + (row * r / (2 * r)), cx, yTop + 1, leftCol);
            gfx.fill(cx, yTop - r / 2 + (row * r / (2 * r)), cx + r, yTop + 1, rightCol);
        }
        // Front vent / screen accent
        gfx.fill(cx - r + 4, cy + 2, cx - 4, cy + r / 2 + 2, 0xFF1A1C20);
        gfx.fill(cx - r + 5, cy + 3, cx - 5, cy + r / 2 + 1, Theme.ACCENT_TEAL);
    }

    /**
     * Returns a distinct, readable ARGB wire color per item or per fluid.
     */
    public static int resolveResourceColor(ResourceKey key) {
        if (key == null) {
            return ResourceKind.ITEM.color();
        }
        return RESOURCE_COLOR_CACHE.computeIfAbsent(key.canonicalId(), k -> {
            if (key.kind() == ResourceKind.ENERGY) {
                return ResourceKind.ENERGY.color();
            }
            if (key.kind() == ResourceKind.FLUID) {
                int fluidColor = resolveFluidColor(key.id());
                if (fluidColor != ResourceKind.FLUID.color()) {
                    return boostBrightness(fluidColor, 0.72f);
                }
            }
            // Golden-ratio HSB hue distribution so every item/fluid gets a distinct wire color
            int hash = key.canonicalId().hashCode();
            float hue = ((hash * 0.618033988749895f) % 1.0f + 1.0f) % 1.0f;
            float sat = key.kind() == ResourceKind.FLUID ? 0.68f : 0.62f;
            float bri = 0.88f;
            int rgb = Color.HSBtoRGB(hue, sat, bri);
            return 0xFF000000 | (rgb & 0x00FFFFFF);
        });
    }

    private static int boostBrightness(int argb, float minBri) {
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        float[] hsb = Color.RGBtoHSB(r, g, b, null);
        if (hsb[2] < minBri) {
            hsb[2] = minBri;
        }
        if (hsb[1] < 0.35f) {
            hsb[1] = 0.45f;
        }
        return 0xFF000000 | (Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) & 0x00FFFFFF);
    }

    private static void renderFluid(GuiGraphics gfx, String fluidId, int x, int y, int size) {
        Fluid fluid = resolveFluid(fluidId);
        if (fluid != null && fluid != Fluids.EMPTY) {
            try {
                IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fluid);
                ResourceLocation still = ext.getStillTexture();
                if (still != null) {
                    Minecraft mc = Minecraft.getInstance();
                    TextureAtlasSprite sprite = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(still);
                    if (sprite != null) {
                        int tint = ext.getTintColor();
                        float a = ((tint >>> 24) & 0xFF) / 255.0f;
                        if (a <= 0.01f) {
                            a = 1.0f;
                        }
                        float r = ((tint >>> 16) & 0xFF) / 255.0f;
                        float g = ((tint >>> 8) & 0xFF) / 255.0f;
                        float b = (tint & 0xFF) / 255.0f;
                        RenderSystem.setShaderTexture(0, InventoryMenu.BLOCK_ATLAS);
                        RenderSystem.setShaderColor(r, g, b, a);
                        gfx.blit(x, y, 0, size, size, sprite);
                        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
                        return;
                    }
                }
            } catch (Throwable ignored) {
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            }
        }
        renderFluidSwatch(gfx, resolveFluidColor(fluidId), x, y, size);
    }

    private static void renderTag(GuiGraphics gfx, String tagId, int x, int y, int size) {
        List<ItemStack> itemReps = resolveTagItems(tagId);
        if (!itemReps.isEmpty()) {
            int idx = (int) ((System.currentTimeMillis() / 1000L) % itemReps.size());
            renderItemStack(gfx, itemReps.get(idx), x, y, size);
            return;
        }

        List<Integer> fluidColors = resolveTagFluidColors(tagId);
        if (!fluidColors.isEmpty()) {
            int idx = (int) ((System.currentTimeMillis() / 1000L) % fluidColors.size());
            renderFluidSwatch(gfx, fluidColors.get(idx), x, y, size);
            return;
        }

        gfx.fill(x + 1, y + 1, x + size - 1, y + size - 1, ResourceKind.TAG.color());
    }

    private static void renderItemStack(GuiGraphics gfx, ItemStack stack, int x, int y, int size) {
        PoseStack pose = gfx.pose();
        pose.pushPose();
        pose.translate(x, y, 0f);
        float scale = size / 16.0f;
        pose.scale(scale, scale, 1.0f);
        gfx.renderFakeItem(stack, 0, 0);
        pose.popPose();
    }

    private static void renderFluidSwatch(GuiGraphics gfx, int color, int x, int y, int size) {
        gfx.fill(x, y, x + size, y + size, 0xFF0B121B);
        gfx.fill(x + 1, y + 1, x + size - 1, y + size - 1, color);
        gfx.fill(x + 2, y + 2, x + size / 2, y + size / 2, 0x44FFFFFF);
    }

    private static List<ItemStack> resolveTagItems(String tagId) {
        List<ItemStack> cached = TAG_ITEM_CACHE.get(tagId);
        if (cached != null) {
            return cached;
        }
        ResourceLocation rl = ResourceLocation.tryParse(tagId);
        ITagManager<Item> tags = ForgeRegistries.ITEMS.tags();
        if (rl == null || tags == null) {
            return List.of();
        }
        ITag<Item> tag = tags.getTag(ItemTags.create(rl));
        if (tag.isEmpty()) {
            return List.of();
        }
        List<ItemStack> list = new ArrayList<>();
        for (Item item : tag) {
            if (item != null && item != Items.AIR) {
                list.add(new ItemStack(item));
                if (list.size() >= 16) {
                    break;
                }
            }
        }
        if (!list.isEmpty()) {
            List<ItemStack> immutable = List.copyOf(list);
            TAG_ITEM_CACHE.put(tagId, immutable);
            return immutable;
        }
        return List.of();
    }

    private static List<Integer> resolveTagFluidColors(String tagId) {
        List<Integer> cached = TAG_FLUID_COLOR_CACHE.get(tagId);
        if (cached != null) {
            return cached;
        }
        ResourceLocation rl = ResourceLocation.tryParse(tagId);
        ITagManager<Fluid> tags = ForgeRegistries.FLUIDS.tags();
        if (rl == null || tags == null) {
            return List.of();
        }
        ITag<Fluid> tag = tags.getTag(FluidTags.create(rl));
        if (tag.isEmpty()) {
            return List.of();
        }
        List<Integer> list = new ArrayList<>();
        for (Fluid fluid : tag) {
            if (fluid != null && fluid != Fluids.EMPTY) {
                list.add(fluidColorOf(fluid));
                if (list.size() >= 16) {
                    break;
                }
            }
        }
        if (!list.isEmpty()) {
            List<Integer> immutable = List.copyOf(list);
            TAG_FLUID_COLOR_CACHE.put(tagId, immutable);
            return immutable;
        }
        return List.of();
    }

    public static ItemStack resolveItemStack(String id) {
        return ITEM_CACHE.computeIfAbsent(id, raw -> {
            ResourceLocation rl = ResourceLocation.tryParse(raw);
            if (rl == null) {
                return ItemStack.EMPTY;
            }
            Item item = ForgeRegistries.ITEMS.getValue(rl);
            if (item == null || item == Items.AIR) {
                return ItemStack.EMPTY;
            }
            return new ItemStack(item);
        });
    }

    public static @Nullable Fluid resolveFluid(String id) {
        Fluid cached = FLUID_CACHE.get(id);
        if (cached != null) {
            return cached;
        }
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) {
            return null;
        }
        Fluid fluid = ForgeRegistries.FLUIDS.getValue(rl);
        if (fluid != null && fluid != Fluids.EMPTY) {
            FLUID_CACHE.put(id, fluid);
            return fluid;
        }
        return null;
    }

    private static int resolveFluidColor(String id) {
        return FLUID_COLOR_CACHE.computeIfAbsent(id, raw -> {
            ResourceLocation rl = ResourceLocation.tryParse(raw);
            if (rl == null) {
                return ResourceKind.FLUID.color();
            }
            Fluid fluid = ForgeRegistries.FLUIDS.getValue(rl);
            if (fluid == null || fluid == Fluids.EMPTY) {
                return ResourceKind.FLUID.color();
            }
            return fluidColorOf(fluid);
        });
    }

    private static int fluidColorOf(Fluid fluid) {
        int tint = IClientFluidTypeExtensions.of(fluid).getTintColor();
        if ((tint & 0x00FFFFFF) == 0 || (tint & 0xFF000000) == 0) {
            return ResourceKind.FLUID.color();
        }
        return 0xFF000000 | (tint & 0x00FFFFFF);
    }
}
