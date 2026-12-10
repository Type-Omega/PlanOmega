/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/ui/card/CardModel.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.ui.card;

import com.typeomega.planomega.api.RecipePropertyAPI;
import com.typeomega.planomega.data.Settings;
import com.typeomega.planomega.data.effect.EffectResult;
import com.typeomega.planomega.data.flowchart.Drawer;
import com.typeomega.planomega.data.flowchart.Edge;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.PinRule;
import com.typeomega.planomega.data.flowchart.Port;
import com.typeomega.planomega.data.flowchart.balancer.BalanceResult;
import com.typeomega.planomega.data.flowchart.balancer.Balancer;
import com.typeomega.planomega.data.flowchart.balancer.External;
import com.typeomega.planomega.data.flowchart.balancer.PortRef;
import com.typeomega.planomega.data.flowchart.balancer.UpToLoop;
import com.typeomega.planomega.data.flowchart.balancer.UpToReadout;
import com.typeomega.planomega.data.provider.GTKeys;
import com.typeomega.planomega.data.provider.GTProvider;
import com.typeomega.planomega.integration.gtceu.MachineRegistryHelper;
import com.typeomega.planomega.machines.web.Tiers;
import com.typeomega.planomega.power.PowerModel;
import com.typeomega.planomega.power.PowerRegistry;
import com.typeomega.planomega.power.PowerSource;
import com.typeomega.planomega.power.game.PowerPorts;
import com.typeomega.planomega.ui.Resources;
import com.typeomega.planomega.ui.theme.Fmt;
import com.typeomega.planomega.ui.theme.Hyb;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

public final class CardModel {

    public static final String GT_PROFILE = GTProvider.PROFILE_ID;
    static final double EXTRA_EPS = 1e-6;

    public record PortView(
            int index,
            boolean output,
            @Nullable ItemStack item,
            @Nullable FluidStack fluid,
            String name,
            float chance,
            double perSecond,
            boolean wired,
            String key,
            double extra,
            double targetRate) {

        public double wiredPerSecond() {
            return Math.max(0, perSecond - extra);
        }

        public boolean hasExtra() {
            return extra > EXTRA_EPS;
        }

        public boolean isFluid() {
            return fluid != null && !fluid.isEmpty();
        }

        public boolean isPower() {
            return Resources.isPower(key);
        }

        @Nullable
        public ItemStack lookupStack() {
            return item;
        }
    }

    public record PowerView(@Nullable PowerSource source, @Nullable PowerModel model, List<PowerModel.Stat> stats) {
        public double madePerMachine() {
            return model == null ? 0 : Math.max(0, model.euPerTick());
        }
    }

    public final Node node;
    public final String machineName;
    public final ItemStack machineStack;
    public final boolean gregtech;
    public final String tier;
    public final int amps;
    public final boolean multiblock;
    public final int coilHeat;
    public final boolean usesHeat;
    public final int parallels;
    public final List<PortView> inputs;
    public final List<PortView> outputs;
    public final int durationTicks;
    public final long euPerTick;
    public final long genEuPerTick;
    public final double machines;
    public final boolean pinned;
    public final int circuit;
    public final int recipeHeat;
    @Nullable
    public final String stall;
    @Nullable
    public final PowerView power;
    @Nullable
    public final CardFace.Foot foot;
    public final Map<Integer, CardFace.Tone> inputTones;
    public final Map<Integer, CardFace.Tone> outputTones;
    public final int frameEdgeColor;

    private CardModel(
            final Node node,
            final String machineName,
            final ItemStack machineStack,
            final boolean gregtech,
            final String tier,
            final int amps,
            final boolean multiblock,
            final int coilHeat,
            final boolean usesHeat,
            final int parallels,
            final List<PortView> inputs,
            final List<PortView> outputs,
            final int durationTicks,
            final long euPerTick,
            final long genEuPerTick,
            final double machines,
            final boolean pinned,
            final int circuit,
            final int recipeHeat,
            @Nullable final String stall,
            @Nullable final PowerView power,
            @Nullable final CardFace.Foot foot,
            final Map<Integer, CardFace.Tone> inputTones,
            final Map<Integer, CardFace.Tone> outputTones,
            final int frameEdgeColor) {
        this.node = node;
        this.machineName = machineName;
        this.machineStack = machineStack;
        this.gregtech = gregtech;
        this.tier = tier;
        this.amps = amps;
        this.multiblock = multiblock;
        this.coilHeat = coilHeat;
        this.usesHeat = usesHeat;
        this.parallels = parallels;
        this.inputs = inputs;
        this.outputs = outputs;
        this.durationTicks = durationTicks;
        this.euPerTick = euPerTick;
        this.genEuPerTick = genEuPerTick;
        this.machines = machines;
        this.pinned = pinned;
        this.circuit = circuit;
        this.recipeHeat = recipeHeat;
        this.stall = stall;
        this.power = power;
        this.foot = foot;
        this.inputTones = inputTones;
        this.outputTones = outputTones;
        this.frameEdgeColor = frameEdgeColor;
    }

    public boolean hasStall() {
        return stall != null && !stall.isEmpty();
    }

    public static CardModel build(final Node node, final Graph graph, @Nullable final BalanceResult result) {
        final EffectResult eff = node.machineConfig.computeEffect(node.properties);
        final Balancer.NodeBalance nb = result != null ? result.nodeBalances().get(node.id) : null;
        final double ops = CardRateMath.effectiveMachines(
                node.isPower(),
                eff.stall(),
                nb != null ? nb.operations() : null,
                node.isMachineCountFixed(),
                node.machineConfig.getMachineCount());
        final double craftsPerSec = CardRateMath.craftsPerSecond(
                ops, eff.duration(), eff.throughputFactor(), node.isPower());

        final boolean gt = GT_PROFILE.equals(node.machineConfig.profileId);
        final long baseEut = Math.max(0L, (long) node.properties.getOrDefault(GTKeys.EU_PER_TICK, 0L));
        String tier = node.machineConfig.getString(Settings.VOLTAGE.key());
        if ("OFF".equals(tier) || tier.isEmpty()) {
            tier = gt ? Tiers.forEuT(baseEut) : "LV";
        }
        final int amps = Math.max(1, node.machineConfig.getInt(Settings.AMP.key()));
        final boolean multi = node.machineConfig.getBoolean(Settings.GT_MULTIBLOCK.key());
        final int coilHeat = node.machineConfig.getInt(Settings.MACHINE_HEAT.key());
        final int recipeHeat = (int) node.properties.getOrDefault(GTKeys.COIL_HEAT, 0);
        final int parallels = Math.max(1, node.machineConfig.getInt(Settings.PARALLELS.key()));
        final int circuit = (int) node.properties.getOrDefault(GTKeys.CIRCUIT, -1);

        final List<PortView> ins = new ArrayList<>();
        for (int i = 0; i < node.inputs.size(); i++) {
            ins.add(portView(node, graph, result, i, false, craftsPerSec * eff.inputMultiplier(i)));
        }
        final List<PortView> outs = new ArrayList<>();
        for (int i = 0; i < node.outputs.size(); i++) {
            outs.add(portView(node, graph, result, i, true, craftsPerSec * eff.outputMultiplier(i)));
        }

        PowerView powerView = null;
        if (node.isPower()) {
            final PowerSource src = PowerRegistry.get(node.powerSource);
            final PowerModel pm = node.powerModel;
            final List<PowerModel.Stat> stats = new ArrayList<>();
            if (pm != null) {
                stats.addAll(pm.stats());
                stats.addAll(PowerPorts.unported(pm));
            }
            powerView = new PowerView(src, pm, stats);
        }

        final long baseGenEut = Math.max(0L, (long) node.properties.getOrDefault(GTKeys.GEN_EU_PER_TICK, 0L));
        final long genEuPerTick = baseGenEut > 0 ? baseGenEut * Math.max(1, eff.throughputFactor()) : 0L;

        final PinRule rule = PinRule.of(node);
        UpToReadout upTo = null;
        UpToLoop.Kind loopKind = null;
        if (result instanceof final BalanceResult.Solved solved && solved.auto() != null) {
            for (final UpToReadout ro : solved.auto().upTo()) {
                if (ro.node().equals(node.id)) {
                    upTo = ro;
                    break;
                }
            }
            loopKind = CardFace.loopOf(solved.auto().upToLoops(), node.id);
        }
        final List<CardFace.Forced> forced = new ArrayList<>();
        if (rule == PinRule.EXACT) {
            for (final PortView pv : ins) {
                if (pv.hasExtra()) {
                    forced.add(new CardFace.Forced(
                            pv.name(), Fmt.rate(pv.extra(), Fmt.RateUnit.SECOND, pv.isFluid())));
                }
            }
        }
        final CardFace.Foot foot = CardFace.foot(
                rule,
                node.machineConfig.getMachineCount(),
                upTo,
                forced,
                ref -> portDisplayName(graph, ref),
                id -> {
                    final Node other = graph.nodes.get(id);
                    return other != null ? other.machineName : null;
                },
                Hyb::width,
                loopKind);

        final Map<Integer, CardFace.Tone> inTones = new HashMap<>();
        for (int i = 0; i < ins.size(); i++) {
            final CardFace.Tone tone = CardFace.why(rule, upTo, node.id, false, i);
            if (tone != null) inTones.put(i, tone);
        }
        final Map<Integer, CardFace.Tone> outTones = new HashMap<>();
        for (int i = 0; i < outs.size(); i++) {
            final CardFace.Tone tone = CardFace.why(rule, upTo, node.id, true, i);
            if (tone != null) outTones.put(i, tone);
        }
        final int frameEdgeColor = loopKind != null
                ? CardFace.loopTone(loopKind)
                : CardFace.edge(foot);

        final ItemStack machineStack = resolveMachineIcon(node, tier);
        final String customName = node.machineConfig.getString("machine_name");
        final String displayName = !customName.isEmpty()
                ? customName
                : (node.machineName.isEmpty() ? "Machine" : node.machineName);
        return new CardModel(
                node,
                displayName,
                machineStack,
                gt,
                tier,
                amps,
                multi,
                coilHeat,
                recipeHeat > 0,
                parallels,
                List.copyOf(ins),
                List.copyOf(outs),
                eff.durationTicks(),
                eff.energyPerT(),
                genEuPerTick,
                ops,
                rule != PinRule.ANY,
                circuit,
                recipeHeat,
                eff.stall(),
                powerView,
                foot,
                Map.copyOf(inTones),
                Map.copyOf(outTones),
                frameEdgeColor);
    }

    private static String portDisplayName(final Graph graph, final PortRef ref) {
        final Node n = graph.nodes.get(ref.nodeId());
        if (n == null) return "";
        final var list = ref.input() ? n.inputs : n.outputs;
        if (ref.portIndex() < 0 || ref.portIndex() >= list.size()) return "";
        return list.get(ref.portIndex()).getDisplayName();
    }

    private static PortView portView(
            final Node node,
            final Graph graph,
            @Nullable final BalanceResult result,
            final int index,
            final boolean output,
            final double baseRate) {
        final Port<?> port = (output ? node.outputs : node.inputs).get(index);
        final double perSec = baseRate * port.amount() * port.getChance();
        final boolean wired = isWired(node, graph, index, output);
        double extra = 0;
        if (result instanceof final BalanceResult.Solved solved) {
            final PortRef ref = new PortRef(node.id, index, !output);
            final List<External> exts = output ? solved.auto().gatedSinks : solved.auto().gatedSources;
            for (final External ext : exts) {
                if (ext.port().equals(ref)) {
                    extra += ext.ratePerSecond();
                }
            }
        }
        final ItemStack item = port.getValue() instanceof final ItemStack is ? is : port.getDisplayStack();
        final FluidStack fluid = port.getValue() instanceof final FluidStack fs ? fs : null;
        final double target = (output ? node.targetOutputRates : node.targetInputRates).getOrDefault(index, 0.0);
        return new PortView(
                index,
                output,
                item,
                fluid,
                port.getDisplayName(),
                port.getChance(),
                perSec,
                wired,
                port.key(),
                extra,
                target);
    }

    private static boolean isWired(final Node node, final Graph graph, final int idx, final boolean output) {
        for (final Edge e : graph.getEdges()) {
            if (output && e.sourceNodeId.equals(node.id) && e.sourceOutputIndex == idx) return true;
            if (!output && e.targetNodeId.equals(node.id) && e.targetInputIndex == idx) return true;
        }
        for (final Drawer d : graph.getDrawers()) {
            if (d.holds(node.id, idx, !output)) return true;
        }
        return false;
    }

    private static ItemStack resolveMachineIcon(final Node node, final String tier) {
        final ItemStack exact = MachineRegistryHelper.resolveStack(node.machineConfig.getString("machine_id"));
        if (!exact.isEmpty()) return exact;
        final String type = node.recipeTypeId;
        if (type != null && type.startsWith("gtceu:")) {
            final String path = type.substring("gtceu:".length());
            final String tLower = tier.toLowerCase();
            final String[] candidates = {
                "gtceu:" + tLower + "_" + path,
                "gtceu:" + path,
                "gtceu:electric_" + path,
                "gtceu:primitive_" + path
            };
            for (final String c : candidates) {
                final ResourceLocation rl = ResourceLocation.tryParse(c);
                if (rl != null) {
                    final Item item = ForgeRegistries.ITEMS.getValue(rl);
                    if (item != null && item != Items.AIR) {
                        return new ItemStack(item);
                    }
                }
            }
        }
        return new ItemStack(Items.CRAFTING_TABLE);
    }
}
