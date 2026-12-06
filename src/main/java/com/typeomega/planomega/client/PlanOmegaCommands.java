package com.typeomega.planomega.client;

import com.mojang.brigadier.Command;
import com.typeomega.planomega.api.RecipePropertyAPI;
import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.flowchart.Drawer;
import com.typeomega.planomega.data.flowchart.Edge;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.PinRule;
import com.typeomega.planomega.data.flowchart.Plan;
import com.typeomega.planomega.data.flowchart.Port;
import com.typeomega.planomega.data.provider.GTKeys;
import com.typeomega.planomega.data.provider.GTProvider;
import com.typeomega.planomega.recipe.RecipeCatalog;
import com.typeomega.planomega.ui.BoardScreen;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Client-side {@code /planomega} commands: {@code /planomega open} and {@code /planomega dev ...}.
 */
public final class PlanOmegaCommands {

    private PlanOmegaCommands() {}

    public static void registerEvents() {
        MinecraftForge.EVENT_BUS.addListener(PlanOmegaCommands::onRegisterCommands);
    }

    private static void onRegisterCommands(final RegisterClientCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("planomega")
                        .then(Commands.literal("open").executes(ctx -> {
                            Minecraft.getInstance().tell(() -> Minecraft.getInstance().setScreen(new BoardScreen()));
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(Commands.literal("dev")
                                .then(Commands.literal("demo").executes(ctx -> {
                                    Minecraft.getInstance().tell(() -> {
                                        buildDemoLine();
                                        final BoardScreen screen = new BoardScreen();
                                        screen.setSuppressAutoHover(true);
                                        Minecraft.getInstance().setScreen(screen);
                                        screen.fitView();
                                    });
                                    return Command.SINGLE_SUCCESS;
                                }))
                                .then(Commands.literal("hover").executes(ctx -> {
                                    Minecraft.getInstance().tell(() -> {
                                        if (Minecraft.getInstance().screen instanceof final BoardScreen bs) {
                                            bs.hoverFirstNode();
                                        }
                                    });
                                    return Command.SINGLE_SUCCESS;
                                }))
                                .then(Commands.literal("dropdown").executes(ctx -> {
                                    Minecraft.getInstance().tell(() -> {
                                        if (Minecraft.getInstance().screen instanceof final BoardScreen bs) {
                                            bs.openDropdownForFirstNode();
                                        }
                                    });
                                    return Command.SINGLE_SUCCESS;
                                }))));
    }

    /**
     * Builds the reference Wood Tar -> Distillation Tower -> Creosote/Phenol/Benzene/Toluene;
     * Benzene -> Gas Turbine line matching GTNH Planner's reference screenshot.
     */
    public static void buildDemoLine() {
        RecipeCatalog.ensureBuilt();
        final Graph g = Plan.getActiveGraph();
        g.nodes.clear();
        g.edges.clear();
        g.drawers.clear();
        g.notes.clear();
        g.boardGroups.clear();

        // Try live GTCEu recipes first; fall back to synthetic reference nodes if pack recipes differ.
        final RecipeRef dtRef = findRef("gtceu:distillation_tower", "wood_tar");
        final Node dt = dtRef != null ? new Node(dtRef, -260, -140) : syntheticDistillationTower(-260, -140);
        dt.machineConfig.settings.put(Settings.VOLTAGE.key(), "HV");
        dt.machineConfig.settings.put(Settings.AMP.key(), 1);
        PinRule.set(dt, PinRule.EXACT, 1);

        final RecipeRef gtRef = findRef("gtceu:gas_turbine", "benzene");
        final Node turbine = gtRef != null ? new Node(gtRef, 200, -140) : syntheticGasTurbine(200, -140);
        turbine.machineConfig.settings.put(Settings.VOLTAGE.key(), "HV");
        turbine.machineConfig.settings.put(Settings.AMP.key(), 1);

        g.addNode(dt);
        g.addNode(turbine);

        // Wire Benzene output -> Gas Turbine input
        final int benzeneOut = findFluidPort(dt.outputs, "benzene", 2);
        final int benzeneIn = findFluidPort(turbine.inputs, "benzene", 0);
        if (benzeneOut >= 0 && benzeneIn >= 0) {
            g.addEdge(new Edge(UUID.randomUUID(), dt.id, turbine.id, benzeneOut, benzeneIn));
        }

        // Drawers for Phenol (+50 L/s) and Toluene (+50 L/s)
        final int phenolOut = findFluidPort(dt.outputs, "phenol", 1);
        if (phenolOut >= 0) {
            final Drawer phenol = new Drawer(Drawer.Kind.PRODUCT, dt.outputs.get(phenolOut).key());
            phenol.setLabel("Phenol");
            phenol.setX(180);
            phenol.setY(20);
            phenol.setTarget(Drawer.Rule.AT_LEAST, 50);
            phenol.addLink(new Drawer.Link(dt.id, phenolOut));
            g.addDrawer(phenol);
        }
        final int tolueneOut = findFluidPort(dt.outputs, "toluene", 3);
        if (tolueneOut >= 0) {
            final Drawer toluene = new Drawer(Drawer.Kind.PRODUCT, dt.outputs.get(tolueneOut).key());
            toluene.setLabel("Toluene");
            toluene.setX(180);
            toluene.setY(100);
            toluene.setTarget(Drawer.Rule.AT_LEAST, 50);
            toluene.addLink(new Drawer.Link(dt.id, tolueneOut));
            g.addDrawer(toluene);
        }
        g.touch();
    }

    private static RecipeRef findRef(final String typeId, final String keyword) {
        for (final RecipeRef ref : RecipeCatalog.get().byType(typeId)) {
            if (ref.recipeId().contains(keyword)) return ref;
        }
        return null;
    }

    private static int findFluidPort(final java.util.List<Port<?>> ports, final String needle, final int fallback) {
        for (int i = 0; i < ports.size(); i++) {
            if (ports.get(i).key().contains(needle)) return i;
        }
        return fallback < ports.size() ? fallback : -1;
    }

    private static Node syntheticDistillationTower(final int x, final int y) {
        final Node n = new Node(UUID.randomUUID(), x, y);
        n.machineName = "Distillation Tower";
        n.recipeTypeId = "gtceu:distillation_tower";
        n.machineConfig.profileId = GTProvider.PROFILE_ID;
        n.properties.put(RecipePropertyAPI.DURATION_TICKS, 40);
        n.properties.put(GTKeys.EU_PER_TICK, 240L);
        n.properties.put(GTKeys.CIRCUIT, 2);
        n.inputs.add(fluidPort("gtceu:wood_tar", 1000));
        n.outputs.add(fluidPort("gtceu:creosote", 250));
        n.outputs.add(fluidPort("gtceu:phenol", 100));
        n.outputs.add(fluidPort("gtceu:benzene", 400));
        n.outputs.add(fluidPort("gtceu:toluene", 100));
        n.outputs.add(fluidPort("gtceu:dimethylbenzene", 150));
        return n;
    }

    private static Node syntheticGasTurbine(final int x, final int y) {
        final Node n = new Node(UUID.randomUUID(), x, y);
        n.machineName = "Gas Turbine";
        n.recipeTypeId = "gtceu:gas_turbine";
        n.machineConfig.profileId = GTProvider.PROFILE_ID;
        n.properties.put(RecipePropertyAPI.DURATION_TICKS, 20);
        n.properties.put(GTKeys.EU_PER_TICK, 0L);
        n.inputs.add(fluidPort("gtceu:benzene", 200));
        return n;
    }

    private static Port<FluidStack> fluidPort(final String fluidId, final int amount) {
        final ResourceLocation rl = ResourceLocation.tryParse(fluidId);
        Fluid f = rl != null ? ForgeRegistries.FLUIDS.getValue(rl) : null;
        if (f == null || f == Fluids.EMPTY) f = Fluids.WATER;
        return new Port<>(RecipePropertyAPI.FLUID, new FluidStack(f, amount), 1.0f);
    }
}
