package com.typeomega.planomega.integration;

import com.typeomega.planomega.PlanOmega;
import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.integration.emi.EmiLookupHelper;
import com.typeomega.planomega.integration.jei.JeiPlanOmegaPlugin;
import java.util.Optional;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * Reflection-free bridge to optional EMI and JEI integrations.
 */
public final class IntegrationBridge {

    private IntegrationBridge() {}

    public record XeiLookup(
            @Nullable String recipeId,
            @Nullable String resourceKey,
            @Nullable RecipeRef fallbackRecipe) {}

    public static Optional<XeiLookup> readHoveredFromXei(
            final Screen screen, final double mouseX, final double mouseY) {
        if (ModList.get().isLoaded("emi")) {
            try {
                final Optional<XeiLookup> emi = EmiLookupHelper.getHovered(mouseX, mouseY);
                if (emi.isPresent()) return emi;
            } catch (final Throwable t) {
                PlanOmega.LOGGER.debug("EMI hovered lookup failed", t);
            }
        }
        if (ModList.get().isLoaded("jei")) {
            try {
                return JeiPlanOmegaPlugin.getHovered(screen, mouseX, mouseY);
            } catch (final Throwable t) {
                PlanOmega.LOGGER.debug("JEI hovered lookup failed", t);
            }
        }
        return Optional.empty();
    }
}
