package com.typeomega.planomega;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.management.ThreadMXBean;
import com.typeomega.planomega.data.RecipeRef;
import com.typeomega.planomega.recipe.RecipeIndex;
import com.typeomega.planomega.recipe.RecipeIndex.MatchMode;
import com.typeomega.planomega.recipe.RecipeIndex.RecipeMeta;
import com.typeomega.planomega.recipe.RecipeIndex.ResourceEntry;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

final class RecipeIndexBenchmarkAndRealCatalogTest {

    private static final ThreadMXBean THREAD_MX =
            (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final boolean ALLOC_SUPPORTED =
            THREAD_MX.isThreadAllocatedMemorySupported() && THREAD_MX.isThreadAllocatedMemoryEnabled();

    @Test
    void benchmarkLinearVsInvertedIndexOn60kRecipes() {
        final int recipeCount = 60_000;
        final int resourceCount = 15_000;
        final List<ResourceEntry> resources = new ArrayList<>(resourceCount);
        for (int i = 0; i < resourceCount; i++) {
            resources.add(new ResourceEntry(
                    "item:mod:res_" + i,
                    "Resource " + i + " Ingot",
                    (i % 2 == 0) ? "gtceu" : "minecraft",
                    false));
        }

        final List<RecipeMeta> metas = new ArrayList<>(recipeCount);
        for (int i = 0; i < recipeCount; i++) {
            final String in1 = "item:mod:res_" + (i % 500);
            final String out1 = "item:mod:res_" + (i % 200);
            metas.add(new RecipeMeta(
                    new RecipeRef("gtceu:rec_" + i, "gtceu:assembler", "Assembler"),
                    List.of(in1, "fluid:minecraft:water"),
                    List.of(out1),
                    40,
                    30L,
                    (i % 3 == 0) ? "LV" : "MV"));
        }

        final RecipeIndex idx = RecipeIndex.withMeta(metas, resources);

        compareOp(
                "BENCH_PLANOMEGA_60K",
                "findProducers",
                () -> linearFilter(metas, List.of(), MatchMode.ANY, List.of("item:mod:res_42"), MatchMode.ANY, null),
                () -> idx.findProducers("item:mod:res_42"),
                true);

        compareOp(
                "BENCH_PLANOMEGA_60K",
                "findConsumers",
                () -> linearFilter(metas, List.of("item:mod:res_42"), MatchMode.ANY, List.of(), MatchMode.ANY, null),
                () -> idx.findConsumers("item:mod:res_42"),
                true);

        compareOp(
                "BENCH_PLANOMEGA_60K",
                "filter_ANY",
                () -> linearFilter(
                        metas,
                        List.of("item:mod:res_10", "item:mod:res_20"),
                        MatchMode.ANY,
                        List.of(),
                        MatchMode.ANY,
                        null),
                () -> idx.filterRecipes(
                        List.of("item:mod:res_10", "item:mod:res_20"),
                        MatchMode.ANY,
                        List.of(),
                        MatchMode.ANY,
                        null,
                        null),
                true);

        compareOp(
                "BENCH_PLANOMEGA_60K",
                "filter_ALL",
                () -> linearFilter(
                        metas,
                        List.of("item:mod:res_42", "fluid:minecraft:water"),
                        MatchMode.ALL,
                        List.of(),
                        MatchMode.ANY,
                        null),
                () -> idx.filterRecipes(
                        List.of("item:mod:res_42", "fluid:minecraft:water"),
                        MatchMode.ALL,
                        List.of(),
                        MatchMode.ANY,
                        null,
                        null),
                true);

        compareOp(
                "BENCH_PLANOMEGA_60K",
                "filter_ONLY",
                () -> linearFilter(
                        metas,
                        List.of(),
                        MatchMode.ANY,
                        List.of("item:mod:res_42"),
                        MatchMode.ONLY,
                        "LV"),
                () -> idx.filterRecipes(
                        List.of(),
                        MatchMode.ANY,
                        List.of("item:mod:res_42"),
                        MatchMode.ONLY,
                        "LV",
                        null),
                true);

        compareOp(
                "BENCH_PLANOMEGA_60K",
                "searchResources",
                () -> linearSearchResources(resources, "@gtceu 42"),
                () -> idx.searchResources("@gtceu 42"),
                false);
    }

    @Test
    void realPackCatalogParityAndBenchmark() throws Exception {
        final Path exportPath = Path.of("/home/raishxn/MineProjects/GTIA/modpack/manifest/registry/pack/recipes.jsonl.gz");
        Assumptions.assumeTrue(Files.exists(exportPath), "Real pack export not present");

        final List<RecipeMeta> metas = new ArrayList<>(62_000);
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new GZIPInputStream(Files.newInputStream(exportPath)), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                final JsonObject obj = JsonParser.parseString(line).getAsJsonObject();
                final String id = obj.get("id").getAsString();
                final String type = obj.get("type").getAsString();
                final int dur = obj.has("duration") ? obj.get("duration").getAsInt() : 20;
                final List<String> inKeys = extractKeys(obj.getAsJsonArray("in"));
                final List<String> outKeys = extractKeys(obj.getAsJsonArray("out"));
                metas.add(new RecipeMeta(new RecipeRef(id, type, type), inKeys, outKeys, dur, 30L, "LV"));
            }
        }
        assertTrue(metas.size() > 50_000, "Expected >50k real recipes, got " + metas.size());

        final long t0 = System.nanoTime();
        final RecipeIndex idx = RecipeIndex.withMeta(metas, List.of());
        final long buildMs = (System.nanoTime() - t0) / 1_000_000L;
        System.out.printf(Locale.ROOT, "BENCH_PLANOMEGA_REAL build recipes=%d build_ms=%d%n", metas.size(), buildMs);

        compareOp(
                "BENCH_PLANOMEGA_REAL",
                "producers_water",
                () -> linearFilter(metas, List.of(), MatchMode.ANY, List.of("fluid:minecraft:water"), MatchMode.ANY, null),
                () -> idx.findProducers("fluid:minecraft:water"),
                true);

        compareOp(
                "BENCH_PLANOMEGA_REAL",
                "consumers_lubricant",
                () -> linearFilter(metas, List.of("fluid:gtceu:lubricant"), MatchMode.ANY, List.of(), MatchMode.ANY, null),
                () -> idx.findConsumers("fluid:gtceu:lubricant"),
                true);

        compareOp(
                "BENCH_PLANOMEGA_REAL",
                "producers_iron_plate",
                () -> linearFilter(metas, List.of(), MatchMode.ANY, List.of("item:gtceu:iron_plate"), MatchMode.ANY, null),
                () -> idx.findProducers("item:gtceu:iron_plate"),
                true);

        compareOp(
                "BENCH_PLANOMEGA_REAL",
                "only_iron_plate",
                () -> linearFilter(metas, List.of(), MatchMode.ANY, List.of("item:gtceu:iron_plate"), MatchMode.ONLY, null),
                () -> idx.filterRecipes(List.of(), MatchMode.ANY, List.of("item:gtceu:iron_plate"), MatchMode.ONLY, null, null),
                true);
    }

    private static List<String> extractKeys(final JsonArray arr) {
        if (arr == null || arr.isEmpty()) return List.of();
        final List<String> keys = new ArrayList<>(arr.size());
        for (final JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            final JsonObject entry = el.getAsJsonObject();
            if (entry.has("item") && entry.get("item").isJsonArray()) {
                for (final JsonElement idEl : entry.getAsJsonArray("item")) {
                    keys.add("item:" + idEl.getAsString());
                }
            }
            if (entry.has("fluid") && entry.get("fluid").isJsonArray()) {
                for (final JsonElement idEl : entry.getAsJsonArray("fluid")) {
                    keys.add("fluid:" + idEl.getAsString());
                }
            }
        }
        return keys;
    }

    private static <T> void compareOp(
            final String tag,
            final String opName,
            final Supplier<List<T>> baseline,
            final Supplier<List<T>> optimized,
            final boolean assertSpeedup) {
        final List<T> expected = baseline.get();
        final List<T> actual = optimized.get();
        assertEquals(expected, actual, "Parity mismatch on " + opName);

        final int warmup = 15;
        final int iters = 40;
        for (int i = 0; i < warmup; i++) {
            baseline.get();
            optimized.get();
        }

        final long[] baseTimes = new long[iters];
        final long[] optTimes = new long[iters];
        long baseBytes = 0;
        long optBytes = 0;
        final long tid = Thread.currentThread().getId();

        for (int i = 0; i < iters; i++) {
            final long bAlloc0 = ALLOC_SUPPORTED ? THREAD_MX.getThreadAllocatedBytes(tid) : 0;
            final long t0 = System.nanoTime();
            baseline.get();
            baseTimes[i] = System.nanoTime() - t0;
            baseBytes += ALLOC_SUPPORTED ? (THREAD_MX.getThreadAllocatedBytes(tid) - bAlloc0) : 0;

            final long oAlloc0 = ALLOC_SUPPORTED ? THREAD_MX.getThreadAllocatedBytes(tid) : 0;
            final long t1 = System.nanoTime();
            optimized.get();
            optTimes[i] = System.nanoTime() - t1;
            optBytes += ALLOC_SUPPORTED ? (THREAD_MX.getThreadAllocatedBytes(tid) - oAlloc0) : 0;
        }

        Arrays.sort(baseTimes);
        Arrays.sort(optTimes);
        final long baseMed = baseTimes[iters / 2];
        final long optMed = optTimes[iters / 2];
        final long baseP95 = baseTimes[(int) (iters * 0.95)];
        final long optP95 = optTimes[(int) (iters * 0.95)];
        final double speedup = optMed > 0 ? (double) baseMed / optMed : 0.0;

        System.out.printf(
                Locale.ROOT,
                "%s op=%s base_med_ns=%d opt_med_ns=%d speedup=%.1fx base_p95_ns=%d opt_p95_ns=%d base_bytes=%d opt_bytes=%d%n",
                tag,
                opName,
                baseMed,
                optMed,
                speedup,
                baseP95,
                optP95,
                baseBytes / iters,
                optBytes / iters);

        if (assertSpeedup) {
            assertTrue(optMed < baseMed, "Expected inverted index to be faster on " + opName);
        }
    }

    private static List<RecipeMeta> linearFilter(
            final List<RecipeMeta> metas,
            final List<String> takes,
            final MatchMode tMode,
            final List<String> makes,
            final MatchMode mMode,
            final String tier) {
        final List<RecipeMeta> out = new ArrayList<>();
        for (final RecipeMeta m : metas) {
            if (tier != null && !tier.equalsIgnoreCase(m.tier())) continue;
            if (!linearMatches(m.inputKeys(), takes, tMode)) continue;
            if (!linearMatches(m.outputKeys(), makes, mMode)) continue;
            out.add(m);
        }
        return out;
    }

    private static boolean linearMatches(
            final List<String> actual, final List<String> required, final MatchMode mode) {
        if (required.isEmpty()) return true;
        if (actual.isEmpty()) return false;
        final Set<String> actualSet = new LinkedHashSet<>(actual);
        return switch (mode) {
            case ANY -> required.stream().anyMatch(actualSet::contains);
            case ALL -> required.stream().allMatch(actualSet::contains);
            case ONLY -> {
                if (!required.stream().allMatch(actualSet::contains)) yield false;
                final Set<String> reqSet = new LinkedHashSet<>(required);
                yield actualSet.stream().allMatch(reqSet::contains);
            }
        };
    }

    private static List<ResourceEntry> linearSearchResources(
            final List<ResourceEntry> resources, final String query) {
        final String[] tokens = query.trim().toLowerCase(Locale.ROOT).split("\\s+");
        final List<ResourceEntry> out = new ArrayList<>();
        for (final ResourceEntry re : resources) {
            final String name = re.displayName().toLowerCase(Locale.ROOT);
            final String key = re.key().toLowerCase(Locale.ROOT);
            final String mod = re.modId().toLowerCase(Locale.ROOT);
            boolean ok = true;
            for (final String tok : tokens) {
                if (tok.isEmpty()) continue;
                if (tok.startsWith("@")) {
                    final String m = tok.substring(1);
                    if (!m.isEmpty() && !mod.contains(m)) {
                        ok = false;
                        break;
                    }
                } else if (!name.contains(tok) && !key.contains(tok)) {
                    ok = false;
                    break;
                }
            }
            if (ok) out.add(re);
        }
        return out;
    }
}
