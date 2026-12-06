/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/Summary.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart;

import com.typeomega.planomega.client.GuiHelper;
import com.typeomega.planomega.data.flowchart.balancer.BalanceResult;
import com.typeomega.planomega.data.flowchart.balancer.BalanceView;
import com.typeomega.planomega.data.flowchart.balancer.Balancer;
import com.typeomega.planomega.data.flowchart.balancer.ChoiceKey;
import com.typeomega.planomega.data.flowchart.balancer.Note;
import com.typeomega.planomega.data.flowchart.balancer.alternatives.Alternatives;
import com.typeomega.planomega.data.properties.ResourceProperty;
import com.typeomega.planomega.data.properties.SummaryProperty;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

public final class Summary extends GraphData {

    public static final String TYPE = "summary";

    public enum Section {
        ALL("planomega.summary.title.summary"),
        OUTPUTS("planomega.summary.title.outputs"),
        INPUTS("planomega.summary.title.inputs"),
        CHOICES("planomega.summary.title.choices"),
        PROPERTIES("planomega.summary.title.properties"),
        MACHINE_COUNTS("planomega.summary.title.machine_counts"),
        MESSAGES("planomega.summary.title.messages"),
        HELP("planomega.summary.title.help");

        public static final Section[] VALUES = Section.values();
        private final String titleKey;

        Section(final String titleKey) {
            this.titleKey = titleKey;
        }

        public String titleKey() {
            return titleKey;
        }
    }

    public enum Mode {
        CYCLES,
        THROUGHPUT
    }

    public enum RateUnit {
        SECONDS("second", 1),
        MINUTES("minute", 60),
        HOURS("hour", 60 * 60),
        DAYS("day", 60 * 60 * 24);

        public static final RateUnit[] VALUES = RateUnit.values();
        public final String langKey;
        public final double secondsPerUnit;

        RateUnit(final String name, final double secondsPerUnit) {
            this.langKey = "planomega.summary.rate." + name;
            this.secondsPerUnit = secondsPerUnit;
        }

        public String suffixKey() {
            return langKey + ".suffix";
        }
    }

    public sealed interface Line<T> permits Line.Measure, Line.Message, Line.Text, Line.Choice, Line.Heading, Line.Totals {
        String displayName();

        record Measure<T>(SummaryProperty<T> label, T resource, float amount) implements Line<T> {
            @Override
            public String displayName() {
                return label.formatDisplayName(resource);
            }

            public String displayAmount(final float value) {
                return label.formatAmount(value);
            }
        }

        record Message(Note note) implements Line<Object> {
            @Override
            public String displayName() {
                return note.render();
            }
        }

        record Text(String text) implements Line<Object> {
            @Override
            public String displayName() {
                return text;
            }
        }

        record Choice(ChoiceKey key, Note label, @Nullable Note reason, boolean active) implements Line<Object> {
            @Override
            public String displayName() {
                return label.render();
            }
        }

        record Heading(Note text) implements Line<Object> {
            @Override
            public String displayName() {
                return text.render();
            }
        }

        record Totals(double operations, int durationTicks) implements Line<Object> {
            @Override
            public String displayName() {
                return "";
            }
        }
    }

    private final transient Map<Section, List<Line<?>>> lines = new EnumMap<>(Section.class);
    private int collapsedSummaryFolds = 0;
    @Nullable
    private transient BalanceResult balance = null;
    private transient boolean choicesComplete = false;
    private transient List<Note> choiceNotes = List.of();
    private ChoiceKey excessChoice;
    private Mode mode = Mode.CYCLES;
    private RateUnit rateUnit = RateUnit.SECONDS;
    private int[] sectionOrder = defaultSectionOrder();
    private transient long settingsVersion = 0;
    private transient long atVersion = -1;
    private transient Graph atGraph = null;
    private transient Mode atMode = null;
    private transient long atSettings = -1;

    public static final int DEFAULT_X = 210;
    public static final int DEFAULT_Y = 46;

    public Summary() {
        super(UUID.randomUUID());
        x = DEFAULT_X;
        y = DEFAULT_Y;
        lines.put(
                Section.HELP,
                new ArrayList<>(
                        List.of(
                                new Line.Text("planomega.summary.help.zoom"),
                                new Line.Text("planomega.summary.help.move"),
                                new Line.Text("planomega.summary.help.nei"),
                                new Line.Text("planomega.summary.help.add_recipe"))));
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Nullable
    public BalanceResult balance() {
        return balance;
    }

    public boolean isChoicesComplete() {
        return choicesComplete;
    }

    public List<Note> getChoiceNotes() {
        return choiceNotes;
    }

    public ChoiceKey getExcessChoice() {
        return excessChoice;
    }

    public void setExcessChoice(final ChoiceKey excessChoice) {
        this.excessChoice = excessChoice;
    }

    public Mode getMode() {
        return mode;
    }

    public void setMode(final Mode mode) {
        this.mode = mode;
        settingsVersion++;
    }

    public RateUnit getRateUnit() {
        return rateUnit;
    }

    public void setRateUnit(final RateUnit rateUnit) {
        this.rateUnit = rateUnit;
        settingsVersion++;
    }

    public void setSectionOrder(final int[] sectionOrder) {
        this.sectionOrder = sectionOrder;
        settingsVersion++;
    }

    public int[] getSectionOrder() {
        final int n = Section.VALUES.length;
        boolean valid = sectionOrder != null && sectionOrder.length == n;
        if (valid) {
            final boolean[] seen = new boolean[n];
            for (final int ordinal : sectionOrder) {
                if (ordinal < 0 || ordinal >= n || seen[ordinal]) {
                    valid = false;
                    break;
                }
                seen[ordinal] = true;
            }
        }
        if (!valid) sectionOrder = defaultSectionOrder();
        return sectionOrder;
    }

    private static int[] defaultSectionOrder() {
        return Arrays.stream(Section.VALUES).mapToInt(Section::ordinal).toArray();
    }

    public long getSettingsVersion() {
        return settingsVersion;
    }

    public List<Line<?>> lines(final Section section) {
        return lines.getOrDefault(section, List.of());
    }

    public int lineCount(final Section section) {
        return section == Section.ALL ? 0 : lines(section).size();
    }

    public long calculatedAt() {
        return atVersion;
    }

    public Mode computedMode() {
        return atMode;
    }

    public boolean isSummaryFold(final Section section) {
        return (collapsedSummaryFolds & (1 << section.ordinal())) != 0;
    }

    public void setSummaryFold(final Section section, final boolean folded) {
        final int bit = 1 << section.ordinal();
        if (folded) collapsedSummaryFolds |= bit;
        else collapsedSummaryFolds &= ~bit;
    }

    private static final SummaryProperty<String> MACHINE_LABEL =
            SummaryProperty.<String>builder("machine_count", "")
                    .displayFormatter(v -> v)
                    .amountFormatter(GuiHelper::formatCount)
                    .build();

    public Summary recompute(final Graph graph) {
        if (atGraph == graph && atVersion >= graph.version() && atMode == mode && atSettings == settingsVersion) {
            return this;
        }
        atGraph = graph;
        atMode = mode;
        atSettings = settingsVersion;
        this.balance = Balancer.balance(graph, graph.getBalanceMode());

        final Map<LineKey, Float> outputs = new HashMap<>();
        final Map<LineKey, Float> inputs = new HashMap<>();
        final Map<LineKey, Float> properties = new HashMap<>();
        final int cycleTicks = cycleTicks(balance, graph);

        for (final Node node : graph.getNodes()) {
            final var nb = balance.nodeBalances().get(node.id);
            if (nb == null) continue;
            final float scale = mode == Mode.THROUGHPUT
                    ? (float) (GuiHelper.TICKS_PER_SECOND / Math.max(1e-9, nb.durationPerOp()))
                    : (float) (cycleTicks / Math.max(1e-9, nb.durationPerOp()));
            accumulate(node.outputs, nb.effectiveOutputs(), scale, outputs);
            accumulate(node.inputs, nb.effectiveInputs(), scale, inputs);
        }

        net(inputs, outputs);
        accumulateProperties(balance, properties);

        setLines(Section.OUTPUTS, sortDesc(flatten(outputs)));
        setLines(Section.INPUTS, sortAsc(flatten(inputs)));
        setLines(Section.PROPERTIES, sortAsc(flatten(properties)));
        final List<Line<?>> machineLines = sortDesc(machineLines(graph));
        if (balance.totalOperations() > 0) {
            machineLines.add(new Line.Totals(balance.totalOperations(), balance.totalDurationTicks()));
        }
        setLines(Section.MACHINE_COUNTS, machineLines);
        setLines(Section.CHOICES, choiceLines(graph));
        setLines(Section.MESSAGES, messageLines());

        atVersion = graph.version();
        return this;
    }

    private static int cycleTicks(final BalanceResult balance, final Graph graph) {
        int maxTicks = 0;
        for (final Node node : graph.getNodes()) {
            final var nb = balance.nodeBalances().get(node.id);
            if (nb != null) maxTicks = Math.max(maxTicks, (int) Math.ceil(nb.durationPerOp()));
        }
        return Math.max(maxTicks, 20);
    }

    private static void accumulate(
            final List<Port<?>> ports,
            final Map<Integer, Float> totals,
            final float scale,
            final Map<LineKey, Float> into) {
        for (int i = 0; i < ports.size(); i++) {
            final Float total = totals.get(i);
            if (total == null || total <= 0) continue;
            into.merge(LineKey.ResourceKey.of(ports.get(i)), total * scale, Float::sum);
        }
    }

    private static void net(final Map<LineKey, Float> inputs, final Map<LineKey, Float> outputs) {
        final Map<LineKey, Float> netInputs = new HashMap<>();
        for (final var entry : inputs.entrySet()) {
            final LineKey key = entry.getKey();
            final float cons = entry.getValue();
            final float prod = outputs.getOrDefault(key, 0f);
            final float eps = Math.max(prod, cons) * 1e-4f;
            if (Math.abs(cons - prod) <= eps) {
                outputs.remove(key);
            } else if (cons > prod) {
                netInputs.put(key, cons - prod);
                outputs.remove(key);
            } else {
                outputs.put(key, prod - cons);
            }
        }
        inputs.clear();
        inputs.putAll(netInputs);
    }

    private static void accumulateProperties(final BalanceResult balance, final Map<LineKey, Float> into) {
        for (final var entry : balance.propertyTotals().entrySet()) {
            if (!(entry.getKey() instanceof SummaryProperty<?> prop)) continue;
            into.merge(new LineKey.PropertyKey(prop), (float) entry.getValue(), Float::sum);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static List<Line<?>> flatten(final Map<LineKey, Float> map) {
        final List<Line<?>> result = new ArrayList<>();
        for (final var entry : map.entrySet()) {
            if (entry.getValue() <= 0) continue;
            final Line<?> line;
            if (entry.getKey() instanceof LineKey.ResourceKey rk) {
                line = rk.toLine(entry.getValue());
            } else if (entry.getKey() instanceof LineKey.PropertyKey pk) {
                line = new Line.Measure(pk.prop(), pk.prop().getDefaultValue(), entry.getValue());
            } else {
                continue;
            }
            result.add(line);
        }
        return result;
    }

    private List<Line<?>> machineLines(final Graph graph) {
        final List<Line<?>> out = new ArrayList<>();
        for (final Node node : graph.getNodes()) {
            final var nb = balance.nodeBalances().get(node.id);
            if (nb == null) continue;
            final double ops = nb.operations();
            if (ops <= 0) continue;
            out.add(new Line.Measure<>(MACHINE_LABEL, node.machineName, (float) ops));
        }
        return out;
    }

    private List<Line<?>> choiceLines(final Graph graph) {
        if (!(balance instanceof final BalanceResult.Solved solved) || solved.alternatives() == null) {
            choicesComplete = false;
            choiceNotes = List.of();
            return List.of();
        }
        final Alternatives alternatives = solved.alternatives();
        choicesComplete = alternatives.complete();
        choiceNotes = alternatives.notes();
        return solved.auto().openGates > 0 ? BalanceView.toLineChoices(graph, alternatives) : List.of();
    }

    private List<Line<?>> messageLines() {
        final List<Line<?>> out = new ArrayList<>();
        for (final Note note : balance.notes()) out.add(new Line.Message(note));
        return out;
    }

    private void setLines(final Section section, final List<Line<?>> sectionLines) {
        lines.computeIfAbsent(section, k -> new ArrayList<>()).clear();
        lines.get(section).addAll(sectionLines);
    }

    @SuppressWarnings("unchecked")
    private static List<Line<?>> sortDesc(final List<Line<?>> lines) {
        lines.sort(
                Comparator.comparingDouble((Line<?> l) -> ((Line.Measure<Object>) l).amount())
                        .reversed()
                        .thenComparing(Line::displayName));
        return lines;
    }

    @SuppressWarnings("unchecked")
    private static List<Line<?>> sortAsc(final List<Line<?>> lines) {
        lines.sort(
                Comparator.comparingDouble((Line<?> l) -> ((Line.Measure<Object>) l).amount())
                        .thenComparing(Line::displayName));
        return lines;
    }

    @SuppressWarnings("rawtypes")
    private sealed interface LineKey permits LineKey.ResourceKey, LineKey.PropertyKey {
        record ResourceKey<T>(ResourceProperty<T> type, T resource) implements LineKey {
            @SuppressWarnings("unchecked")
            static ResourceKey<Object> of(final Port port) {
                return new ResourceKey<>((ResourceProperty<Object>) port.getType(), port.getValue());
            }

            Line<?> toLine(final float amount) {
                return new Line.Measure<>(type, resource, amount);
            }

            @Override
            @SuppressWarnings("unchecked")
            public boolean equals(final Object o) {
                return o instanceof ResourceKey<?> rk
                        && type == rk.type
                        && type.canConnect(resource, (T) rk.resource);
            }

            @Override
            public int hashCode() {
                return type.hashValue(resource);
            }
        }

        record PropertyKey(SummaryProperty<?> prop) implements LineKey {}
    }
}
