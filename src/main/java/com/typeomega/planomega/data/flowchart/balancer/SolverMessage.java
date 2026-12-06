/*
 * Ported from GTNH Planner: src/main/java/com/gtnhplanner/data/flowchart/balancer/SolverMessage.java
 * Copyright (c) GTNH Planner contributors — MIT License (see THIRD_PARTY_NOTICES.md)
 */
package com.typeomega.planomega.data.flowchart.balancer;

import java.util.Locale;

import com.typeomega.planomega.data.flowchart.Drawer;
import com.typeomega.planomega.util.Lang;

/**
 * The single authority for what the balancer says. Every note, error, preference name, rank reason
 * and boundary label is one constant here - the {@link Severity} the panel colours it by and the key
 * it is localized under (resolved with {@link StatCollector} by {@link #render}). A concrete
 * utterance is a {@link Note} built with {@link #toNote}: the constant names WHAT was said, the
 * arguments carry the runtime data (machine names, ingredients, rates) it was said about.
 */
public enum SolverMessage {

    // -----------------------------------------------------------------------------------------
    // Failures - why a solve produced no point
    // -----------------------------------------------------------------------------------------
    NO_PIN(Severity.INFO, "planomega.solver.no_pin"),
    EMPTY_GRAPH(Severity.ERROR, "planomega.solver.empty_graph"),
    BALANCE_FAILED(Severity.ERROR, "planomega.solver.balance_failed"),
    VALIDATION_FAILED(Severity.ERROR, "planomega.solver.validation_failed"),

    // -----------------------------------------------------------------------------------------
    // Wiring diagnostics - smells the solver raises against the chart as drawn
    // -----------------------------------------------------------------------------------------
    WIRING_IMPORT(Severity.INFO, "planomega.solver.wiring_import"),
    WIRING_UNLINKED(Severity.WARN, "planomega.solver.wiring_unlinked"),
    OVERSHOOTS_TARGET(Severity.WARN, "planomega.solver.overshoots_target"),

    // -----------------------------------------------------------------------------------------
    // The alternatives search - the honesty notes a truncated or overridden answer owes the reader
    // -----------------------------------------------------------------------------------------
    SHOWING_CLOSEST(Severity.INFO, "planomega.solver.showing_closest"),
    STOPPED_EARLY(Severity.INFO, "planomega.solver.stopped_early"),
    CHOICE_NO_LONGER_FITS(Severity.WARN, "planomega.solver.choice_no_longer_fits"),
    CHOICE_NEEDS_MORE_GATES(Severity.WARN, "planomega.solver.choice_needs_more_gates"),

    // -----------------------------------------------------------------------------------------
    // Pipeline diagnostics - the solver explaining a rejection or a conflict
    // -----------------------------------------------------------------------------------------
    PIN_CONFLICT(Severity.ERROR, "planomega.solver.pins_conflict"),
    /** One pin a conflict had to drop. Args: machine name, the pin kind (a nested PIN_* note). */
    PIN_DROPPED(Severity.INFO, "planomega.solver.pin_dropped"),
    STAGE_FAILED(Severity.ERROR, "planomega.solver.stage_failed"),
    MACHINES_CANNOT_RUN(Severity.ERROR, "planomega.solver.machines_cannot_run"),
    SOLVER_BUDGET(Severity.ERROR, "planomega.solver.budget"),
    SOLVER_UNSATISFIABLE(Severity.ERROR, "planomega.solver.unsatisfiable"),
    SOLVER_NO_SOLUTION(Severity.ERROR, "planomega.solver.no_solution"),
    SOLVER_NOT_CONSERVING(Severity.ERROR, "planomega.solver.not_conserving"),
    SOLVER_NEGATIVE_EXTENT(Severity.ERROR, "planomega.solver.negative_extent"),
    SOLVER_NEGATIVE_FLOW(Severity.ERROR, "planomega.solver.negative_flow"),
    SOLVER_INEXACT_RESIDUAL(Severity.ERROR, "planomega.solver.inexact_residual"),
    SOLVER_UNDER_SUPPLY(Severity.ERROR, "planomega.solver.under_supply"),
    /** A worker-thread solve threw; the argument is the exception's own message. */
    SOLVE_CRASHED(Severity.ERROR, "planomega.solver.solve_crashed"),

    // -----------------------------------------------------------------------------------------
    // Drawers - rules the plan cannot keep, and why
    // -----------------------------------------------------------------------------------------
    /** Args: drawer label, the rule (a nested RULE_* note), the rate asked for, the rate reachable. */
    DRAWER_UNMET(Severity.WARN, "planomega.solver.drawer_unmet"),
    /** Args: drawer label, what holds it back (a nested LIMIT_* note). One note per limit. */
    DRAWER_LIMITED_BY(Severity.INFO, "planomega.solver.drawer_limited_by"),
    /** Args: drawer label. The drawer asks for flow but is linked to nothing that carries any. */
    DRAWER_NOT_CONNECTED(Severity.WARN, "planomega.solver.drawer_not_connected"),
    /** Args: drawer label. OUTPUT / INPUT count unwired links only; this drawer has none. */
    DRAWER_WIRED_IGNORED(Severity.WARN, "planomega.solver.drawer_wired_ignored"),
    /** No args. Nothing sets the plan's size: the only drawer rules are upper limits. */
    DRAWER_ONLY_UPPER_BOUNDS(Severity.INFO, "planomega.solver.drawer_only_upper_bounds"),
    /** Args: machine name, the pin kind (a nested PIN_* note). */
    LIMIT_PIN(Severity.INFO, "planomega.solver.limit_pin"),
    /** Args: drawer label. */
    LIMIT_DRAWER(Severity.INFO, "planomega.solver.limit_drawer"),
    /** Args: machine group capacity. */
    LIMIT_GROUP(Severity.INFO, "planomega.solver.limit_group"),
    RULE_ANY(Severity.INFO, "planomega.solver.rule_any"),
    RULE_AT_LEAST(Severity.INFO, "planomega.solver.rule_at_least"),
    RULE_EXACTLY(Severity.INFO, "planomega.solver.rule_exactly"),
    RULE_AT_MOST(Severity.INFO, "planomega.solver.rule_at_most"),

    // -----------------------------------------------------------------------------------------
    // Names - pin kinds and the preferences that rank answers
    // -----------------------------------------------------------------------------------------
    PIN_EXTENT(Severity.INFO, "planomega.solver.pin_extent"),
    PIN_TARGET(Severity.INFO, "planomega.solver.pin_target"),
    PIN_COUNT(Severity.INFO, "planomega.solver.pin_count"),
    /** An Up to count: what holds a drawer back when its machines cannot do more (docs/design/up-to.md). */
    PIN_UP_TO(Severity.INFO, "planomega.solver.pin_up_to"),
    PREF_LEAST_BUYING(Severity.INFO, "planomega.solver.pref_least_buying"),
    PREF_LEAST_SELLING(Severity.INFO, "planomega.solver.pref_least_selling"),
    PREF_LEAST_FLOW(Severity.INFO, "planomega.solver.pref_least_flow"),

    // -----------------------------------------------------------------------------------------
    // Rank reasons - why an answer is not the default
    // -----------------------------------------------------------------------------------------
    REASON_EQUALLY_VALID(Severity.INFO, "planomega.solver.reason_equally_valid"),
    REASON_BUYS_MORE(Severity.INFO, "planomega.solver.reason_buys_more"),
    REASON_SELLS_MORE(Severity.INFO, "planomega.solver.reason_sells_more"),
    REASON_MOVES_MORE(Severity.INFO, "planomega.solver.reason_moves_more"),
    REASON_MOVES_LESS(Severity.INFO, "planomega.solver.reason_moves_less"),

    // -----------------------------------------------------------------------------------------
    // Boundary labels - what crosses the chart's edge
    // -----------------------------------------------------------------------------------------
    BOUNDARY_EXCESS(Severity.INFO, "planomega.solver.boundary_excess"),
    BOUNDARY_ADD(Severity.INFO, "planomega.solver.boundary_add"),
    BOUNDARY_FLOW(Severity.INFO, "planomega.solver.boundary_flow"),
    BOUNDARY_NOTHING(Severity.INFO, "planomega.solver.boundary_nothing");

    private final Severity severity;
    private final String key;

    SolverMessage(final Severity severity, final String key) {
        this.severity = severity;
        this.key = key;
    }

    public Severity severity() {
        return severity;
    }

    /** The {@code planomega.solver.*} language-file key. */
    public String key() {
        return key;
    }

    /** The name of a drawer rule, as a message so it localizes with the note it sits in. */
    public static SolverMessage ruleName(final Drawer.Rule rule) {
        return switch (rule) {
            case ANY -> RULE_ANY;
            case AT_LEAST -> RULE_AT_LEAST;
            case EXACTLY -> RULE_EXACTLY;
            case AT_MOST -> RULE_AT_MOST;
        };
    }

    /** One utterance of this message: the constant plus the data it was said about. */
    public Note toNote(final Object... args) {
        return new Note(this, args);
    }

    /**
     * The sentence through the language file, with {@code args} spliced into it. A missing
     * translation resolves to the bare key rather than to a crash. GUI only - this needs a live
     * {@link StatCollector}.
     */
    public String render(final Object... args) {
        return Lang.tr(key, args);
    }

    /** The key itself, Minecraft-free: the pipeline, profiler, logs and tests use this identity. */
    public String describe() {
        return key;
    }
}
