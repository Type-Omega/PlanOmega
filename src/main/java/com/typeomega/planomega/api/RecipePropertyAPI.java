/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/api/RecipePropertyAPI.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.api;

import com.typeomega.planomega.client.GuiHelper;
import com.typeomega.planomega.data.properties.PropertyProvider;
import com.typeomega.planomega.data.properties.RecipeProperty;
import com.typeomega.planomega.data.properties.ResourceProperty;
import com.typeomega.planomega.data.provider.DefaultProvider;
import com.typeomega.planomega.power.Energy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class RecipePropertyAPI {

    private static final Map<String, PropertyProvider> extractors = new LinkedHashMap<>();

    // EN: Pluggable color/display hooks so headless tests never touch client OpenGL/textures.
    // PT: Ganchos plugáveis de cor/exibição para que testes headless não toquem OpenGL/texturas do cliente.
    // ZH: 可插拔的颜色与显示钩子，确保无头测试不会触及客户端 OpenGL 或纹理。
    public static ToIntFunction<ItemStack> itemColorHook = stack -> -1;
    public static ToIntFunction<FluidStack> fluidColorHook = fs -> -1;
    public static Function<FluidStack, @Nullable ItemStack> fluidDisplayHook = fs -> null;

    public static final RecipeProperty<Integer> DURATION_TICKS =
            RecipeProperty.<Integer>builder("duration_ticks", 0).build();

    public static final ResourceProperty<ItemStack> ITEM = ResourceProperty.<ItemStack>builder("item", ItemStack.EMPTY)
            .displayFormatter(stack -> stack.isEmpty() ? "" : stack.getHoverName().getString())
            .amountFormatter(GuiHelper::formatRate)
            .amountExtractor(ItemStack::getCount)
            .amountUpdater(ItemStack::setCount)
            .connectionChecker(RecipePropertyAPI::itemsMatch)
            .sameChecker((a, b) -> !a.isEmpty() && ItemStack.isSameItemSameTags(a, b))
            .hashCodeExtractor(s -> s.isEmpty() ? 0 : s.getItem().hashCode())
            .keyExtractor(RecipePropertyAPI::itemKey)
            .copier(ItemStack::copy)
            .displayStackProvider(stack -> stack)
            .colorProvider(stack -> itemColorHook.applyAsInt(stack))
            .pinInputColor(0xDC6464C8)
            .pinOutputColor(0xDC64C864)
            .arrowColor(0xDCC88C3C)
            .build();

    public static final ResourceProperty<FluidStack> FLUID =
            ResourceProperty.<FluidStack>builder("fluid", FluidStack.EMPTY)
                    .displayFormatter(fs -> fs.isEmpty() ? "" : fs.getDisplayName().getString())
                    .amountFormatter(amount -> {
                        if (amount >= 1000f) {
                            return GuiHelper.trimTrailingZeros(GuiHelper.formatRate(amount / 1000f)) + "B";
                        }
                        return GuiHelper.trimTrailingZeros(GuiHelper.formatRate(amount)) + "mB";
                    })
                    .amountExtractor(FluidStack::getAmount)
                    .amountUpdater(FluidStack::setAmount)
                    .connectionChecker(RecipePropertyAPI::fluidsMatch)
                    .hashCodeExtractor(fs -> fs.isEmpty() ? 0 : fs.getFluid().hashCode())
                    .keyExtractor(RecipePropertyAPI::fluidKey)
                    .copier(FluidStack::copy)
                    .displayStackProvider(fs -> fluidDisplayHook.apply(fs))
                    .colorProvider(fs -> fluidColorHook.applyAsInt(fs))
                    .pinInputColor(0xDC3C64C8)
                    .pinOutputColor(0xDC3C8CC8)
                    .arrowColor(0xDC3C8CC8)
                    .build();

    public static final ResourceProperty<Energy> POWER = ResourceProperty.<Energy>builder("power", new Energy(0))
            .displayFormatter(e -> Energy.NAME)
            .amountFormatter(perSecond -> GuiHelper.formatRate(perSecond / 20f) + " EU/t")
            .amountExtractor(e -> (int) Math.min(Integer.MAX_VALUE, Math.round(e.perCraft)))
            .amountUpdater((e, amount) -> e.perCraft = amount)
            .connectionChecker((a, b) -> true)
            .hashCodeExtractor(e -> Energy.KEY.hashCode())
            .colorProvider(e -> Energy.AMBER)
            .pinInputColor(0xFF000000 | Energy.AMBER)
            .pinOutputColor(0xFF000000 | Energy.AMBER)
            .arrowColor(0xFF000000 | Energy.AMBER)
            .build();

    private static String itemKey(final ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "item:minecraft:air";
        final ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return "item:" + (id != null ? id.toString() : "unknown");
    }

    private static String fluidKey(final FluidStack fs) {
        if (fs == null || fs.isEmpty()) return "fluid:empty";
        final ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fs.getFluid());
        return "fluid:" + (id != null ? id.toString() : "unknown");
    }

    @SuppressWarnings("deprecation")
    private static boolean fluidsMatch(final FluidStack a, final FluidStack b) {
        if (a.isEmpty() || b.isEmpty()) return false;
        if (a.isFluidEqual(b)) return true;
        return a.getFluid().builtInRegistryHolder().tags()
                .anyMatch(tag -> b.getFluid().builtInRegistryHolder().is(tag));
    }

    private static boolean itemsMatch(final ItemStack a, final ItemStack b) {
        if (a.isEmpty() || b.isEmpty()) return false;
        if (ItemStack.isSameItem(a, b)) return true;
        // EN: Match shared item tags (1.20.1 equivalent of OreDictionary) so tag-equivalent items can wire.
        // PT: Combina tags compartilhadas (equivalente 1.20.1 ao OreDictionary) para itens equivalentes conectarem.
        // ZH: 匹配共享物品标签（1.20.1 中等价于 OreDictionary），使标签等价的物品可以连线。
        return a.getTags().anyMatch(tag -> b.is(tag));
    }

    public static void registerExtractor(final String recipeTypeId, final PropertyProvider extractor) {
        extractors.put(recipeTypeId, extractor);
    }

    @NotNull
    public static List<PropertyProvider> getExtractors(final String recipeTypeId) {
        final PropertyProvider specific = extractors.get(recipeTypeId);
        if (specific != null) {
            return List.of(specific, DefaultProvider.INSTANCE);
        }
        return new ArrayList<>(List.of(DefaultProvider.INSTANCE));
    }

    @NotNull
    public static PropertyProvider getExtractor(final String recipeTypeId) {
        final PropertyProvider specific = extractors.get(recipeTypeId);
        return specific != null ? specific : DefaultProvider.INSTANCE;
    }

    public static void reset() {
        extractors.clear();
    }

    private RecipePropertyAPI() {}
}
