/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/Node.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import com.typeomega.planomega.api.RecipePropertyAPI;
import com.typeomega.planomega.data.MachineConfig;
import com.typeomega.planomega.data.MachineProfileRegistry;
import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.data.properties.PropertyProvider;
import com.typeomega.planomega.data.properties.RecipeProperty;
import com.typeomega.planomega.data.provider.DefaultProvider;
import com.typeomega.planomega.power.PowerModel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class Node {

    public UUID id;
    public int x;
    public int y;
    @Nullable
    public UUID group;

    public final List<Port<?>> inputs = new ArrayList<>();
    public final List<Port<?>> outputs = new ArrayList<>();

    public String machineName = "";
    public String recipeId = "";
    public String recipeTypeId = "";

    public final MachineConfig machineConfig;
    public final Map<RecipeProperty<?>, Object> properties = new HashMap<>();

    private boolean machineCountFixed;
    private boolean machineCountExact;

    public final Map<Integer, Double> targetOutputRates = new LinkedHashMap<>();
    public final Map<Integer, Double> targetInputRates = new LinkedHashMap<>();
    public final Map<Integer, String> inputPicks = new TreeMap<>();

    @Nullable
    public String powerSource;
    public final Map<String, String> powerSettings = new LinkedHashMap<>();
    @Nullable
    public transient PowerModel powerModel;

    public final List<int[]> worldLinks = new ArrayList<>();

    @Nullable
    private transient RecipeRef madeFrom;
    @Nullable
    private transient PropertyProvider extractor;
    private transient List<PropertyProvider> availableExtractors = List.of();
    private int extractorIndex;

    public static Consumer<Node> powerBuilder = node -> {};
    public static Consumer<Node> afterRefresh = node -> {};
    public static java.util.function.Function<String, @Nullable RecipeRef> recipeResolver = id -> null;

    public Node(final RecipeRef ref, final int x, final int y) {
        this.id = UUID.randomUUID();
        this.x = x;
        this.y = y;
        this.machineName = ref.machineName().trim();
        this.recipeId = ref.recipeId();
        this.recipeTypeId = ref.recipeTypeId();
        this.madeFrom = ref;

        this.availableExtractors = RecipePropertyAPI.getExtractors(ref.recipeTypeId());
        this.extractorIndex = 0;
        this.extractor = availableExtractors.isEmpty() ? DefaultProvider.INSTANCE : pickBestExtractor(ref);

        final String pid = this.extractor.getProfileId(ref);
        if (pid != null && !MachineProfileRegistry.defaultId().equals(pid)) {
            this.machineConfig = new MachineConfig(this, MachineProfileRegistry.get(pid));
        } else {
            this.machineConfig = new MachineConfig(this);
        }

        refresh();
        machineConfig.seedRouteDefaults();
    }

    public Node(final UUID id, final int x, final int y) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.machineConfig = new MachineConfig(this);
    }

    public boolean isPower() {
        return powerSource != null;
    }

    public static Node power(final String sourceId, final Map<String, String> settings, final int x, final int y) {
        final Node node = new Node(UUID.randomUUID(), x, y);
        node.powerSource = sourceId;
        node.powerSettings.putAll(settings);
        node.refresh();
        return node;
    }

    public boolean isMachineCountFixed() {
        return machineCountFixed && !"fluid-tank".equals(powerSource);
    }

    public void setMachineCountFixed(final boolean fixed) {
        machineCountFixed = fixed;
        if (!fixed) machineCountExact = false;
    }

    public boolean isMachineCountExact() {
        return machineCountExact && isMachineCountFixed();
    }

    public void setMachineCountExact(final boolean exact) {
        this.machineCountExact = exact;
    }

    @Nullable
    public PropertyProvider getExtractor() {
        return extractor;
    }

    public List<PropertyProvider> getAvailableExtractors() {
        return availableExtractors;
    }

    public int getExtractorIndex() {
        return extractorIndex;
    }

    public void setExtractorIndex(final int extractorIndex) {
        this.extractorIndex = extractorIndex;
    }

    public void refresh() {
        if (powerSource != null) {
            powerBuilder.accept(this);
            return;
        }
        if (extractor == null) return;
        final RecipeRef ref = madeFrom != null ? madeFrom : recipeResolver.apply(recipeId);
        if (ref == null) return;

        inputs.clear();
        outputs.clear();
        properties.clear();

        final Map<RecipeProperty<?>, Object> props = extractor.extract(this, ref);
        if (props != null && !props.isEmpty()) {
            this.properties.putAll(props);
        }

        readAlternatives(ref);
        deduplicate(inputs, false);
        deduplicate(outputs, true);
        applyPicks();
        afterRefresh.accept(this);
    }

    private void readAlternatives(final RecipeRef ref) {
        final List<List<ItemStack>> slots = ref.itemSlotAlternatives();
        if (slots == null || slots.isEmpty()) return;
        for (final Port<?> port : inputs) {
            if (!(port.getValue() instanceof final ItemStack own) || own.isEmpty()) continue;
            for (final List<ItemStack> slot : slots) {
                if (slot == null || slot.size() < 2 || !holds(slot, own)) continue;
                final List<ItemStack> items = new ArrayList<>();
                items.add(own.copy());
                for (final ItemStack s : slot) {
                    if (s == null || s.isEmpty()) continue;
                    boolean seen = false;
                    for (final ItemStack had : items) {
                        seen |= ItemStack.isSameItemSameTags(had, s);
                    }
                    if (!seen) items.add(s.copy());
                }
                if (items.size() > 1) setAlternatives(port, items);
                break;
            }
        }
    }

    private static boolean holds(final List<ItemStack> slot, final ItemStack item) {
        for (final ItemStack s : slot) {
            if (s != null && !s.isEmpty() && ItemStack.isSameItem(s, item)) return true;
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static void setAlternatives(final Port<?> port, final List<ItemStack> items) {
        ((Port<ItemStack>) port).setAlternatives(items);
    }

    public void applyPicks() {
        for (int i = 0; i < inputs.size(); i++) {
            final Port<?> port = inputs.get(i);
            if (!port.hasChoices()) continue;
            final String want = inputPicks.get(i);
            final Object to = want == null ? port.own() : port.alternative(want);
            if (to != null && !port.keyOf(to).equals(port.key())) {
                inputs.set(i, port.withAlternative(to));
            }
        }
    }

    public boolean pickInput(final int index, @Nullable final String key) {
        if (index < 0 || index >= inputs.size()) return false;
        final Port<?> port = inputs.get(index);
        if (!port.hasChoices()) return false;
        final Object to = key == null ? port.own() : port.alternative(key);
        if (to == null) return false;
        if (port.keyOf(to).equals(port.keyOf(port.own()))) inputPicks.remove(index);
        else inputPicks.put(index, port.keyOf(to));
        if (port.keyOf(to).equals(port.key())) return false;
        applyPicks();
        return true;
    }

    static void deduplicate(final List<Port<?>> ports, final boolean same) {
        final List<Port<?>> aggregate = new ArrayList<>(ports);
        for (int i = 0; i < aggregate.size(); i++) {
            for (int j = i + 1; j < aggregate.size(); j++) {
                if (same ? aggregate.get(i).same(aggregate.get(j)) : aggregate.get(i).canConnect(aggregate.get(j))) {
                    aggregate.get(i).merge(aggregate.get(j));
                    aggregate.remove(j);
                    j--;
                }
            }
        }
        ports.clear();
        ports.addAll(aggregate);
    }

    public void remake(final RecipeRef ref) {
        this.recipeId = ref.recipeId();
        this.recipeTypeId = ref.recipeTypeId();
        this.machineName = ref.machineName().trim();
        this.madeFrom = ref;
        this.availableExtractors = RecipePropertyAPI.getExtractors(ref.recipeTypeId());
        this.extractorIndex = 0;
        this.extractor = availableExtractors.isEmpty() ? DefaultProvider.INSTANCE : pickBestExtractor(ref);
        this.inputPicks.clear();
        refresh();
    }

    private PropertyProvider pickBestExtractor(final RecipeRef ref) {
        for (final PropertyProvider p : availableExtractors) {
            if (p.canCraft(ref)) return p;
        }
        return availableExtractors.get(0);
    }

    public int getRecipeDuration() {
        return (int) properties.getOrDefault(RecipePropertyAPI.DURATION_TICKS, 0);
    }

    public void initExtractor() {
        final RecipeRef ref = recipeResolver.apply(recipeId);
        if (ref == null) {
            this.extractor = null;
            this.availableExtractors = List.of();
            return;
        }
        this.madeFrom = ref;
        this.availableExtractors = RecipePropertyAPI.getExtractors(ref.recipeTypeId());
        if (this.extractorIndex >= this.availableExtractors.size()) {
            this.extractorIndex = 0;
        }
        this.extractor = this.availableExtractors.isEmpty()
                ? DefaultProvider.INSTANCE
                : this.availableExtractors.get(this.extractorIndex);
    }
}
