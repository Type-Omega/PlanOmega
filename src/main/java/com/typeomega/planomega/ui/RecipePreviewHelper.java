package com.typeomega.planomega.ui;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.typeomega.planomega.recipe.RecipeIndex;
import com.typeomega.planomega.ui.theme.Fmt;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Extracts item/fluid preview slots and machine tab icons for {@link RecipeBrowserModal}.
 */
public final class RecipePreviewHelper {

    public enum DisplayMode {
        RECIPE,
        TICK,
        SECOND,
        MINUTE,
        HOUR
    }

    public record SlotPreview(@Nullable ItemStack item, @Nullable FluidStack fluid, double amount, String name) {}

    private RecipePreviewHelper() {}

    public static List<SlotPreview> inputs(final RecipeIndex.RecipeMeta meta) {
        final List<SlotPreview> out = new ArrayList<>();
        final Recipe<?> r = meta.ref().recipe();
        if (r instanceof final GTRecipe gt) {
            collectGtItems(gt.getInputContents(ItemRecipeCapability.CAP), out);
            collectGtFluids(gt.getInputContents(FluidRecipeCapability.CAP), out);
        } else if (r != null) {
            for (final Ingredient ing : r.getIngredients()) {
                final ItemStack[] st = ing.getItems();
                if (st.length > 0 && !st[0].isEmpty()) {
                    out.add(new SlotPreview(st[0], null, Math.max(1, st[0].getCount()), st[0].getHoverName().getString()));
                }
            }
        }
        if (out.isEmpty()) fallbackKeys(meta.inputKeys(), out);
        return out;
    }

    public static List<SlotPreview> outputs(final RecipeIndex.RecipeMeta meta) {
        final List<SlotPreview> out = new ArrayList<>();
        final Recipe<?> r = meta.ref().recipe();
        if (r instanceof final GTRecipe gt) {
            collectGtItems(gt.getOutputContents(ItemRecipeCapability.CAP), out);
            collectGtFluids(gt.getOutputContents(FluidRecipeCapability.CAP), out);
        } else if (r != null) {
            try {
                final var mc = Minecraft.getInstance();
                if (mc.level != null) {
                    final ItemStack res = r.getResultItem(mc.level.registryAccess());
                    if (!res.isEmpty()) {
                        out.add(new SlotPreview(res, null, Math.max(1, res.getCount()), res.getHoverName().getString()));
                    }
                }
            } catch (final Throwable ignored) {}
        }
        if (out.isEmpty()) fallbackKeys(meta.outputKeys(), out);
        return out;
    }

    private static void collectGtItems(final List<Content> contents, final List<SlotPreview> out) {
        for (final Content c : contents) {
            if (c.content instanceof final Ingredient ing) {
                final ItemStack[] st = ing.getItems();
                if (st.length > 0 && !st[0].isEmpty()) {
                    out.add(new SlotPreview(st[0], null, Math.max(1, st[0].getCount()), st[0].getHoverName().getString()));
                }
            }
        }
    }

    private static void collectGtFluids(final List<Content> contents, final List<SlotPreview> out) {
        for (final Content c : contents) {
            if (c.content instanceof final FluidIngredient fi) {
                final FluidStack[] st = fi.getStacks();
                if (st.length > 0 && !st[0].isEmpty()) {
                    out.add(new SlotPreview(null, st[0], Math.max(1, st[0].getAmount()), st[0].getDisplayName().getString()));
                }
            }
        }
    }

    private static void fallbackKeys(final List<String> keys, final List<SlotPreview> out) {
        for (final String k : keys) {
            final ItemStack item = Resources.item(k);
            final FluidStack fluid = Resources.fluid(k);
            out.add(new SlotPreview(item, fluid, fluid != null ? 144 : 1, Resources.name(k)));
        }
    }

    public static ItemStack machineIcon(final String recipeTypeId) {
        if ("minecraft:smelting".equals(recipeTypeId)) return new ItemStack(Items.FURNACE);
        if ("minecraft:crafting".equals(recipeTypeId)) return new ItemStack(Items.CRAFTING_TABLE);
        final int colon = recipeTypeId.indexOf(':');
        final String ns = colon > 0 ? recipeTypeId.substring(0, colon) : "gtceu";
        final String path = colon > 0 ? recipeTypeId.substring(colon + 1) : recipeTypeId;
        final String[] candidates = {
                ns + ":" + path,
                ns + ":lv_" + path,
                ns + ":mv_" + path,
                ns + ":hv_" + path,
                ns + ":electric_" + path,
                "gtceu:lv_" + path
        };
        for (final String cand : candidates) {
            final ResourceLocation rl = ResourceLocation.tryParse(cand);
            if (rl == null) continue;
            final Item item = ForgeRegistries.ITEMS.getValue(rl);
            if (item != null && item != Items.AIR) return new ItemStack(item);
        }
        return new ItemStack(Items.CRAFTING_TABLE);
    }

    public static String formatQty(final SlotPreview s, final int durationTicks, final DisplayMode mode) {
        final boolean fluid = s.fluid() != null;
        if (mode == DisplayMode.RECIPE) {
            return fluid ? Fmt.compact(s.amount()) + "L" : "\u00D7" + Fmt.compact(s.amount());
        }
        final double perSec = s.amount() * 20.0 / Math.max(1, durationTicks);
        final Fmt.RateUnit unit = switch (mode) {
            case TICK -> Fmt.RateUnit.TICK;
            case SECOND -> Fmt.RateUnit.SECOND;
            case MINUTE -> Fmt.RateUnit.MINUTE;
            case HOUR -> Fmt.RateUnit.HOUR;
            case RECIPE -> Fmt.RateUnit.SECOND;
        };
        return Fmt.rate(perSec, unit, fluid);
    }
}
