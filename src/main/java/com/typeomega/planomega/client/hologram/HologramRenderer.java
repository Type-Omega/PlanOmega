package com.typeomega.planomega.client.hologram;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.typeomega.planomega.hologram.HologramPin;
import com.typeomega.planomega.hologram.HologramPinStore;
import com.typeomega.planomega.hologram.HologramStatus;
import com.typeomega.planomega.hologram.HologramStatus.LiveComparison;
import com.typeomega.planomega.hologram.HologramStatus.LiveMachineState;
import com.typeomega.planomega.hologram.PlanHologramMatcher;
import com.typeomega.planomega.hologram.PlanHologramMatcher.PinnedLink;
import com.typeomega.planomega.hologram.PlanHologramMatcher.PlannedNodeRates;
import com.typeomega.planomega.hologram.PlanHologramMatcher.PortRate;
import com.typeomega.planomega.integration.gtceu.GTCeuMachineInspector.MachineSnapshot;
import com.typeomega.planomega.integration.gtceu.HologramMachineBridge;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.Plan;
import com.typeomega.planomega.data.flowchart.balancer.BalanceResult;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Batched 3D world-space renderer for PlanOmega factory hologram labels and animated flow links.
 */
public final class HologramRenderer {

    private static final DecimalFormat RATE_FMT = new DecimalFormat("0.##");
    private static final float LABEL_Y_OFFSET = 1.45f;
    private static final float BASE_PIXEL_SCALE = 0.018f;
    private static final int MAX_RENDERED_PORTS = 2;

    // EN: Reusable per-frame collections to avoid per-label heap allocations during rendering.
    // PT: Coleções reutilizáveis por frame para evitar alocações por rótulo durante a renderização.
    // ZH: 每帧复用的集合，避免在渲染期间为每个标签分配堆内存。
    private static final List<VisibleLabel> VISIBLE_LABELS = new ArrayList<>(64);
    private static final Map<String, VisibleLabel> VISIBLE_BY_POS = new HashMap<>(64);
    private static final Map<String, ItemStack> ITEM_ICON_CACHE = new HashMap<>(128);
    private static final BlockPos.MutableBlockPos MUTABLE_POS = new BlockPos.MutableBlockPos();

    private HologramRenderer() {
    }

    public static void registerEvents() {
        MinecraftForge.EVENT_BUS.addListener(HologramRenderer::onRenderLevelStage);
    }

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (!HologramClientManager.labelsVisible()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null || mc.player == null) {
            return;
        }

        HologramPinStore store = HologramClientManager.getOrLoadStore();
        if (store == null || store.size() == 0) {
            return;
        }

        String dimId = level.dimension().location().toString();
        List<HologramPin> dimPins = store.pinsInDimension(dimId);
        if (dimPins.isEmpty()) {
            return;
        }

        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        Frustum frustum = event.getFrustum();
        double maxRange = HologramConfig.maxRange();
        double maxRangeSq = maxRange * maxRange;
        double fadeStart = maxRange * HologramConfig.fadeStartFraction();
        float scale = (float) (BASE_PIXEL_SCALE * HologramConfig.labelScale());

        Graph graph = ActivePlanSession.getGraph();
        BalanceResult solveResult = ActivePlanSession.getSolveResult();
        List<Graph> allGraphs = Plan.getInstance().getGraphs();
        Map<java.util.UUID, BalanceResult> frameBalances = new HashMap<>();
        frameBalances.put(graph.slot(), solveResult);

        VISIBLE_LABELS.clear();
        VISIBLE_BY_POS.clear();

        for (HologramPin pin : dimPins) {
            MUTABLE_POS.set(pin.x(), pin.y(), pin.z());
            if (!level.isLoaded(MUTABLE_POS)) {
                continue;
            }
            double cx = pin.x() + 0.5;
            double cy = pin.y() + LABEL_Y_OFFSET;
            double cz = pin.z() + 0.5;
            double dx = cx - camPos.x;
            double dy = cy - camPos.y;
            double dz = cz - camPos.z;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq > maxRangeSq) {
                continue;
            }
            if (!frustum.isVisible(new AABB(cx - 1.2, cy - 0.8, cz - 1.2, cx + 1.2, cy + 0.8, cz + 1.2))) {
                continue;
            }

            float alpha = computeDistanceAlpha(Math.sqrt(distSq), fadeStart, maxRange);
            if (alpha <= 0.02f) {
                continue;
            }

            PlanHologramMatcher.ResolvedPin resolved = PlanHologramMatcher.resolvePin(allGraphs, graph, pin);
            if (resolved == null) {
                continue;
            }
            Graph pinGraph = resolved.graph();
            Node node = resolved.node();
            BalanceResult pinBalance = frameBalances.computeIfAbsent(pinGraph.slot(), k -> pinGraph.balance());

            MachineSnapshot snapshot = HologramMachineBridge.inspect(level, MUTABLE_POS).orElse(null);
            LiveMachineState live = snapshot != null ? snapshot.liveState() : null;
            LiveComparison comparison = HologramStatus.evaluate(node, live);
            PlannedNodeRates planned = PlanHologramMatcher.computePlannedRates(pinGraph, pinBalance, node);
            if (planned == null) {
                continue;
            }

            VisibleLabel label = new VisibleLabel(pin, node, planned, comparison, cx, cy, cz, alpha);
            VISIBLE_LABELS.add(label);
            VISIBLE_BY_POS.put(pin.posKey(), label);
        }

        if (VISIBLE_LABELS.isEmpty()) {
            return;
        }

        List<PinnedLink> links = HologramClientManager.linksVisible()
                ? PlanHologramMatcher.resolvePinnedLinks(graph, solveResult, dimPins)
                : List.of();

        PoseStack poseStack = event.getPoseStack();
        Quaternionf camRotation = camera.rotation();

        // EN: Save/set explicit GL state and restore everything before returning to Forge/Embeddium.
        // PT: Define estado GL explícito e restaura tudo antes de retornar ao Forge/Embeddium.
        // ZH: 显式设置 GL 状态并在返回 Forge/Embeddium 前完整恢复。
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        try {
            renderBatchedQuadsAndLinks(poseStack, camPos, camRotation, scale, links);
            renderLabelsTextAndIcons(mc, poseStack, camPos, camRotation, scale, level);
        } finally {
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    private static void renderBatchedQuadsAndLinks(
            PoseStack poseStack,
            Vec3 camPos,
            Quaternionf camRotation,
            float scale,
            List<PinnedLink> links
    ) {
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buffer = tesselator.getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        // 1. Batched label backgrounds and status accent bars
        for (VisibleLabel label : VISIBLE_LABELS) {
            poseStack.pushPose();
            poseStack.translate(label.wx - camPos.x, label.wy - camPos.y, label.wz - camPos.z);
            poseStack.mulPose(camRotation);
            poseStack.scale(-scale, -scale, scale);

            Matrix4f mat = poseStack.last().pose();
            float halfW = 76.0f;
            float halfH = 26.0f;
            int bgAlpha = Math.round(0xCC * label.alpha);
            int bgColor = (bgAlpha << 24) | 0x11161E;
            emitQuad(buffer, mat, -halfW, -halfH, halfW, halfH, 0.0f, bgColor);

            int accentAlpha = Math.round(0xFF * label.alpha);
            int accentRgb = label.comparison.state().argbColor() & 0x00FFFFFF;
            int accentColor = (accentAlpha << 24) | accentRgb;
            emitQuad(buffer, mat, -halfW, -halfH, -halfW + 3.5f, halfH, -0.002f, accentColor);

            poseStack.popPose();
        }

        // 2. Batched animated dashed flow links
        if (!links.isEmpty()) {
            Matrix4f worldMat = poseStack.last().pose();
            double timeSec = (System.currentTimeMillis() % 60_000L) / 1000.0;
            for (PinnedLink link : links) {
                VisibleLabel from = VISIBLE_BY_POS.get(link.fromPin().posKey());
                VisibleLabel to = VISIBLE_BY_POS.get(link.toPin().posKey());
                if (from == null || to == null) {
                    continue;
                }
                float alpha = Math.min(from.alpha, to.alpha);
                int rgb = linkRgb(from.comparison.state(), to.comparison.state());
                emitDashedFlowLink(buffer, worldMat, camPos, from, to, rgb, alpha, timeSec);
            }
        }

        tesselator.end();
    }

    private static void renderLabelsTextAndIcons(
            Minecraft mc,
            PoseStack poseStack,
            Vec3 camPos,
            Quaternionf camRotation,
            float scale,
            Level level
    ) {
        Font font = mc.font;
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        for (VisibleLabel label : VISIBLE_LABELS) {
            poseStack.pushPose();
            poseStack.translate(label.wx - camPos.x, label.wy - camPos.y, label.wz - camPos.z);
            poseStack.mulPose(camRotation);
            poseStack.scale(-scale, -scale, scale);

            Matrix4f mat = poseStack.last().pose();
            int textAlpha = Math.max(4, Math.round(255 * label.alpha));
            int titleColor = (textAlpha << 24) | 0xE6EDF3;
            int subColor = (textAlpha << 24) | 0x9FB0C4;
            int statusColor = (textAlpha << 24) | (label.comparison.state().argbColor() & 0x00FFFFFF);

            // Header: machine count + recipe title
            String header = label.planned.machinesCeil() + "x " + font.plainSubstrByWidth(label.node.machineName, 118);
            font.drawInBatch(header, -68.0f, -21.0f, titleColor, false, mat, bufferSource,
                    Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);

            // Status / live vs planned rate line
            String rateLine = buildRateLine(label);
            font.drawInBatch(font.plainSubstrByWidth(rateLine, 138), -68.0f, -10.0f, statusColor, false, mat, bufferSource,
                    Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);

            // Compact I/O rate summary line
            String ioLine = buildIoSummaryLine(label.planned);
            font.drawInBatch(font.plainSubstrByWidth(ioLine, 138), -68.0f, 1.0f, subColor, false, mat, bufferSource,
                    Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);

            // Output / input item icons along the bottom row
            renderPortIcons(mc, poseStack, bufferSource, level, label);

            poseStack.popPose();
        }

        bufferSource.endBatch();
    }

    private static void renderPortIcons(
            Minecraft mc,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            Level level,
            VisibleLabel label
    ) {
        float iconX = -60.0f;
        int rendered = 0;
        for (PortRate out : label.planned.outputs()) {
            if (rendered >= MAX_RENDERED_PORTS) {
                break;
            }
            if (out.resourceKey().startsWith("item:")) {
                ItemStack stack = com.typeomega.planomega.ui.Resources.item(out.resourceKey());
                if (stack != null && !stack.isEmpty()) {
                    poseStack.pushPose();
                    poseStack.translate(iconX, 17.0f, -0.01f);
                    poseStack.scale(10.0f, -10.0f, 10.0f);
                    mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.GUI, LightTexture.FULL_BRIGHT,
                            OverlayTexture.NO_OVERLAY, poseStack, bufferSource, level, 0);
                    poseStack.popPose();
                    iconX += 14.0f;
                    rendered++;
                }
            }
        }
    }

    private static String buildRateLine(VisibleLabel label) {
        String plannedStr = RATE_FMT.format(label.planned.craftsPerSecond()) + "/s";
        if (!label.comparison.rateSynced() || label.comparison.liveCraftsPerSecond() == null) {
            return Component.translatable("planomega.hologram.rate_not_synced").getString() + " (" + plannedStr + ")";
        }
        String liveStr = RATE_FMT.format(label.comparison.liveCraftsPerSecond()) + "/s";
        return liveStr + " / " + plannedStr;
    }

    private static String buildIoSummaryLine(PlannedNodeRates planned) {
        StringBuilder sb = new StringBuilder();
        if (!planned.inputs().isEmpty()) {
            PortRate in = planned.inputs().get(0);
            sb.append("IN ").append(formatPortRate(in));
        }
        if (!planned.outputs().isEmpty()) {
            if (!sb.isEmpty()) {
                sb.append(" -> ");
            }
            PortRate out = planned.outputs().get(0);
            sb.append("OUT ").append(formatPortRate(out));
        }
        return sb.toString();
    }

    private static String formatPortRate(PortRate port) {
        String unit = port.resourceKey().startsWith("fluid:") ? "mB/s" : "/s";
        return RATE_FMT.format(port.ratePerSecond()) + unit + " " + port.displayName();
    }

    private static void emitDashedFlowLink(
            BufferBuilder buffer,
            Matrix4f mat,
            Vec3 camPos,
            VisibleLabel from,
            VisibleLabel to,
            int rgb,
            float alpha,
            double timeSec
    ) {
        double x1 = from.wx - camPos.x;
        double y1 = from.wy - camPos.y - 0.15;
        double z1 = from.wz - camPos.z;
        double x2 = to.wx - camPos.x;
        double y2 = to.wy - camPos.y - 0.15;
        double z2 = to.wz - camPos.z;

        double dx = x2 - x1;
        double dy = y2 - y1;
        double dz = z2 - z1;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 0.2) {
            return;
        }

        // Perpendicular horizontal ribbon width
        double px = -dz / len * 0.035;
        double pz = dx / len * 0.035;
        if (Math.abs(px) < 1e-4 && Math.abs(pz) < 1e-4) {
            px = 0.035;
        }

        double dashPeriod = 0.75;
        double dashLen = 0.38;
        double scroll = (timeSec * 1.1) % dashPeriod;
        int argb = (Math.round(0xD0 * alpha) << 24) | (rgb & 0x00FFFFFF);

        for (double d = scroll - dashPeriod; d < len; d += dashPeriod) {
            double t0 = Math.max(0.0, d / len);
            double t1 = Math.min(1.0, (d + dashLen) / len);
            if (t1 <= t0) {
                continue;
            }
            float ax = (float) (x1 + dx * t0);
            float ay = (float) (y1 + dy * t0);
            float az = (float) (z1 + dz * t0);
            float bx = (float) (x1 + dx * t1);
            float by = (float) (y1 + dy * t1);
            float bz = (float) (z1 + dz * t1);

            buffer.vertex(mat, (float) (ax - px), ay, (float) (az - pz)).color(argb).endVertex();
            buffer.vertex(mat, (float) (ax + px), ay, (float) (az + pz)).color(argb).endVertex();
            buffer.vertex(mat, (float) (bx + px), by, (float) (bz + pz)).color(argb).endVertex();
            buffer.vertex(mat, (float) (bx - px), by, (float) (bz - pz)).color(argb).endVertex();
        }
    }

    private static void emitQuad(BufferBuilder buffer, Matrix4f mat, float x0, float y0, float x1, float y1, float z, int argb) {
        buffer.vertex(mat, x0, y1, z).color(argb).endVertex();
        buffer.vertex(mat, x1, y1, z).color(argb).endVertex();
        buffer.vertex(mat, x1, y0, z).color(argb).endVertex();
        buffer.vertex(mat, x0, y0, z).color(argb).endVertex();
    }

    private static int linkRgb(HologramStatus.State from, HologramStatus.State to) {
        if (from == HologramStatus.State.MISMATCHED || to == HologramStatus.State.MISMATCHED) {
            return HologramStatus.State.MISMATCHED.argbColor();
        }
        if (from == HologramStatus.State.MATCHED && to == HologramStatus.State.MATCHED) {
            return HologramStatus.State.MATCHED.argbColor();
        }
        return HologramStatus.State.IDLE_OR_BLOCKED.argbColor();
    }

    private static float computeDistanceAlpha(double distance, double fadeStart, double maxRange) {
        if (distance <= fadeStart) {
            return 1.0f;
        }
        if (distance >= maxRange) {
            return 0.0f;
        }
        return (float) (1.0 - (distance - fadeStart) / Math.max(0.01, maxRange - fadeStart));
    }

    private static ItemStack resolveItemStack(String key) {
        return ITEM_ICON_CACHE.computeIfAbsent(key, id -> {
            final ItemStack found = com.typeomega.planomega.ui.Resources.item(id);
            return found != null ? found : ItemStack.EMPTY;
        });
    }

    private record VisibleLabel(
            HologramPin pin,
            Node node,
            PlannedNodeRates planned,
            LiveComparison comparison,
            double wx,
            double wy,
            double wz,
            float alpha
    ) {
    }
}
