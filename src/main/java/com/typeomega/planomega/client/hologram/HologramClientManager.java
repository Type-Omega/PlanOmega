package com.typeomega.planomega.client.hologram;

import com.typeomega.planomega.PlanOmega;
import com.typeomega.planomega.client.PlanOmegaKeybinds;
import com.typeomega.planomega.hologram.HologramPin;
import com.typeomega.planomega.hologram.HologramPinStore;
import com.typeomega.planomega.hologram.PlanHologramMatcher;
import com.typeomega.planomega.integration.gtceu.GTCeuMachineInspector.MachineSnapshot;
import com.typeomega.planomega.integration.gtceu.HologramMachineBridge;
import com.typeomega.planomega.data.flowchart.Graph;
import com.typeomega.planomega.data.flowchart.Node;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Coordinates per-world hologram pin storage, visibility toggles, and machine pin keybinds.
 */
public final class HologramClientManager {

    private static @Nullable HologramPinStore activeStore;
    private static boolean labelsVisible = true;
    private static boolean linksVisible = true;

    private HologramClientManager() {
    }

    public static void registerEvents() {
        MinecraftForge.EVENT_BUS.addListener(HologramClientManager::onLoggingIn);
        MinecraftForge.EVENT_BUS.addListener(HologramClientManager::onLoggingOut);
    }

    public static boolean labelsVisible() {
        return labelsVisible;
    }

    public static boolean linksVisible() {
        return linksVisible;
    }

    public static Path storageDir() {
        return FMLPaths.GAMEDIR.get().resolve("planomega").resolve("holograms");
    }

    public static synchronized @Nullable HologramPinStore getOrLoadStore() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        String worldKey = resolveCurrentWorldKey(mc);
        if (activeStore != null && activeStore.worldKey().equals(worldKey)) {
            return activeStore;
        }
        HologramPinStore store = new HologramPinStore(storageDir(), worldKey);
        try {
            store.load();
        } catch (IOException e) {
            PlanOmega.LOGGER.warn("Failed to load hologram pins for world '{}'", worldKey, e);
        }
        activeStore = store;
        return activeStore;
    }

    public static void handleKeybinds(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            return;
        }

        while (PlanOmegaKeybinds.TOGGLE_HOLOGRAMS.consumeClick()) {
            labelsVisible = !labelsVisible;
            String key = labelsVisible ? "planomega.hologram.msg.labels_shown" : "planomega.hologram.msg.labels_hidden";
            mc.player.displayClientMessage(Component.translatable(key), true);
        }

        while (PlanOmegaKeybinds.TOGGLE_HOLOGRAM_LINKS.consumeClick()) {
            linksVisible = !linksVisible;
            String key = linksVisible ? "planomega.hologram.msg.links_shown" : "planomega.hologram.msg.links_hidden";
            mc.player.displayClientMessage(Component.translatable(key), true);
        }

        while (PlanOmegaKeybinds.PIN_HOLOGRAM.consumeClick()) {
            openPickerForLookedMachine(mc);
        }
    }

    public static void pinMachine(String dimension, BlockPos pos, Graph graph, Node node) {
        HologramPinStore store = getOrLoadStore();
        if (store == null) {
            return;
        }
        HologramPin pin = new HologramPin(
                dimension,
                pos.getX(),
                pos.getY(),
                pos.getZ(),
                graph.slot().toString(),
                node.id.toString(),
                node.machineName,
                node.recipeTypeId
        );
        store.pin(pin);
        saveQuietly(store);
    }

    public static void unpinMachine(String dimension, BlockPos pos) {
        HologramPinStore store = getOrLoadStore();
        if (store == null) {
            return;
        }
        if (store.unpin(dimension, pos.getX(), pos.getY(), pos.getZ())) {
            saveQuietly(store);
        }
    }

    private static void openPickerForLookedMachine(Minecraft mc) {
        if (mc.screen != null || mc.level == null || mc.player == null) {
            return;
        }
        HitResult hit = mc.hitResult;
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            mc.player.displayClientMessage(Component.translatable("planomega.hologram.msg.look_at_machine"), true);
            return;
        }
        BlockPos pos = blockHit.getBlockPos();
        Optional<MachineSnapshot> snapshotOpt = HologramMachineBridge.inspect(mc.level, pos);
        if (snapshotOpt.isEmpty()) {
            mc.player.displayClientMessage(Component.translatable("planomega.hologram.msg.not_gt_machine"), true);
            return;
        }

        MachineSnapshot snapshot = snapshotOpt.get();
        Graph graph = ActivePlanSession.getGraph();
        List<Node> candidates = PlanHologramMatcher.findMatchingNodes(graph, snapshot.recipeTypeIds());
        String dimension = mc.level.dimension().location().toString();
        HologramPinStore store = getOrLoadStore();
        HologramPin existingPin = store != null
                ? store.getPin(dimension, pos.getX(), pos.getY(), pos.getZ()).orElse(null)
                : null;

        mc.setScreen(new HologramPinPickerScreen(dimension, pos, snapshot, graph, candidates, existingPin));
    }

    private static void saveQuietly(HologramPinStore store) {
        try {
            store.save();
        } catch (IOException e) {
            PlanOmega.LOGGER.warn("Failed to save hologram pins", e);
        }
    }

    private static String resolveCurrentWorldKey(Minecraft mc) {
        if (mc.getSingleplayerServer() != null) {
            Path root = mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).normalize();
            Path fileName = root.getFileName();
            String worldName = fileName != null ? fileName.toString() : "singleplayer";
            return HologramPinStore.buildWorldKey(true, worldName);
        }
        if (mc.getCurrentServer() != null) {
            return HologramPinStore.buildWorldKey(false, mc.getCurrentServer().ip);
        }
        return HologramPinStore.buildWorldKey(true, "default");
    }

    private static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        synchronized (HologramClientManager.class) {
            activeStore = null;
        }
        getOrLoadStore();
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        synchronized (HologramClientManager.class) {
            activeStore = null;
        }
        ActivePlanSession.clear();
    }
}
