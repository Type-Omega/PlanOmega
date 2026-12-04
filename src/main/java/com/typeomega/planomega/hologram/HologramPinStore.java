package com.typeomega.planomega.hologram;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.typeomega.planomega.PlanOmega;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Client-side per-world/server persistence for pinned factory hologram machines.
 */
public final class HologramPinStore {

    private static final int SCHEMA_VERSION = 1;
    private static final int MAX_KEY_LENGTH = 80;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path storageDir;
    private final String worldKey;
    private final Map<String, HologramPin> pinsByPosKey = new LinkedHashMap<>();

    public HologramPinStore(Path storageDir, String worldKey) {
        this.storageDir = Objects.requireNonNull(storageDir, "storageDir").normalize();
        this.worldKey = sanitizeWorldKey(worldKey);
    }

    public String worldKey() {
        return worldKey;
    }

    public Path filePath() {
        return storageDir.resolve(worldKey + ".json").normalize();
    }

    public static String buildWorldKey(boolean singleplayer, @Nullable String rawIdentifier) {
        String prefix = singleplayer ? "sp_" : "mp_";
        String id = rawIdentifier == null || rawIdentifier.isBlank() ? "default" : rawIdentifier;
        return sanitizeWorldKey(prefix + id);
    }

    public static String sanitizeWorldKey(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return "default";
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(lower.length());
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_') {
                sb.append(c);
            } else if (c == '.' || c == ':' || c == '/' || c == '\\' || c == ' ') {
                sb.append('_');
            }
        }
        String cleaned = sb.toString().replaceAll("_+", "_");
        if (cleaned.startsWith("_")) {
            cleaned = cleaned.substring(1);
        }
        if (cleaned.endsWith("_")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        if (cleaned.isEmpty()) {
            return "default";
        }
        return cleaned.length() > MAX_KEY_LENGTH ? cleaned.substring(0, MAX_KEY_LENGTH) : cleaned;
    }

    public synchronized void pin(HologramPin pin) {
        Objects.requireNonNull(pin, "pin");
        pinsByPosKey.put(pin.posKey(), pin);
    }

    public synchronized boolean unpin(String dimension, int x, int y, int z) {
        return pinsByPosKey.remove(HologramPin.posKey(dimension, x, y, z)) != null;
    }

    public synchronized Optional<HologramPin> getPin(String dimension, int x, int y, int z) {
        return Optional.ofNullable(pinsByPosKey.get(HologramPin.posKey(dimension, x, y, z)));
    }

    public synchronized List<HologramPin> pinsInDimension(String dimension) {
        if (dimension == null || dimension.isBlank()) {
            return List.of();
        }
        List<HologramPin> result = new ArrayList<>();
        for (HologramPin pin : pinsByPosKey.values()) {
            if (dimension.equals(pin.dimension())) {
                result.add(pin);
            }
        }
        return result;
    }

    public synchronized Collection<HologramPin> allPins() {
        return Collections.unmodifiableList(new ArrayList<>(pinsByPosKey.values()));
    }

    public synchronized int size() {
        return pinsByPosKey.size();
    }

    public synchronized void clear() {
        pinsByPosKey.clear();
    }

    public synchronized void save() throws IOException {
        Path target = filePath();
        if (!target.startsWith(storageDir)) {
            throw new IOException("Unsafe hologram pin path: " + target);
        }
        Files.createDirectories(storageDir);

        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        root.addProperty("worldKey", worldKey);

        JsonArray array = new JsonArray();
        for (HologramPin pin : pinsByPosKey.values()) {
            JsonObject obj = new JsonObject();
            obj.addProperty("dimension", pin.dimension());
            obj.addProperty("x", pin.x());
            obj.addProperty("y", pin.y());
            obj.addProperty("z", pin.z());
            obj.addProperty("planId", pin.planId());
            obj.addProperty("nodeId", pin.nodeId());
            if (pin.cachedNodeTitle() != null) {
                obj.addProperty("cachedNodeTitle", pin.cachedNodeTitle());
            }
            if (pin.cachedRecipeTypeId() != null) {
                obj.addProperty("cachedRecipeTypeId", pin.cachedRecipeTypeId());
            }
            array.add(obj);
        }
        root.add("pins", array);

        Files.writeString(target, GSON.toJson(root), StandardCharsets.UTF_8);
    }

    public synchronized void load() throws IOException {
        pinsByPosKey.clear();
        Path target = filePath();
        if (!Files.isRegularFile(target)) {
            return;
        }
        String raw = Files.readString(target, StandardCharsets.UTF_8);
        JsonElement parsed = JsonParser.parseString(raw);
        if (parsed == null || !parsed.isJsonObject()) {
            return;
        }
        JsonObject root = parsed.getAsJsonObject();
        JsonArray array = root.getAsJsonArray("pins");
        if (array == null) {
            return;
        }
        for (JsonElement elem : array) {
            if (!elem.isJsonObject()) {
                continue;
            }
            JsonObject obj = elem.getAsJsonObject();
            String dimension = readString(obj, "dimension");
            String planId = readString(obj, "planId");
            String nodeId = readString(obj, "nodeId");
            if (dimension == null || planId == null || nodeId == null || !obj.has("x") || !obj.has("y") || !obj.has("z")) {
                continue;
            }
            try {
                HologramPin pin = new HologramPin(
                        dimension,
                        obj.get("x").getAsInt(),
                        obj.get("y").getAsInt(),
                        obj.get("z").getAsInt(),
                        planId,
                        nodeId,
                        readString(obj, "cachedNodeTitle"),
                        readString(obj, "cachedRecipeTypeId")
                );
                pinsByPosKey.put(pin.posKey(), pin);
            } catch (RuntimeException e) {
                PlanOmega.LOGGER.debug("Skipping invalid hologram pin entry", e);
            }
        }
    }

    private static @Nullable String readString(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return null;
        }
        return obj.get(key).getAsString();
    }
}
