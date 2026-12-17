package com.typeomega.planomega.recipe;

import com.typeomega.planomega.recipe.RecipeIndex.MatchMode;
import com.typeomega.planomega.recipe.RecipeIndex.RecipeMeta;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/**
 * Package-private inverted index mapping resource keys to strictly increasing {@link RecipeMeta} ordinals.
 */
final class ResourcePostingIndex {

    static final int[] EMPTY = new int[0];

    private final Map<String, int[]> inputPostings;
    private final Map<String, int[]> outputPostings;

    private ResourcePostingIndex(final Map<String, int[]> inputPostings, final Map<String, int[]> outputPostings) {
        this.inputPostings = inputPostings;
        this.outputPostings = outputPostings;
    }

    static ResourcePostingIndex build(final List<RecipeMeta> metas) {
        final Map<String, List<Integer>> inTmp = new HashMap<>();
        final Map<String, List<Integer>> outTmp = new HashMap<>();
        final Set<String> seen = new HashSet<>();

        for (int ordinal = 0; ordinal < metas.size(); ordinal++) {
            final RecipeMeta meta = metas.get(ordinal);
            addUnique(meta.inputKeys(), ordinal, inTmp, seen);
            addUnique(meta.outputKeys(), ordinal, outTmp, seen);
        }

        return new ResourcePostingIndex(toIntArrays(inTmp), toIntArrays(outTmp));
    }

    private static void addUnique(
            final List<String> keys,
            final int ordinal,
            final Map<String, List<Integer>> target,
            final Set<String> seen) {
        if (keys.isEmpty()) return;
        seen.clear();
        for (final String k : keys) {
            if (seen.add(k)) {
                target.computeIfAbsent(k, ignored -> new ArrayList<>()).add(ordinal);
            }
        }
    }

    private static Map<String, int[]> toIntArrays(final Map<String, List<Integer>> raw) {
        if (raw.isEmpty()) return Map.of();
        final Map<String, int[]> out = new HashMap<>(raw.size() * 2);
        for (final var entry : raw.entrySet()) {
            final List<Integer> list = entry.getValue();
            final int[] arr = new int[list.size()];
            for (int i = 0; i < list.size(); i++) {
                arr[i] = list.get(i);
            }
            out.put(entry.getKey(), arr);
        }
        return Collections.unmodifiableMap(out);
    }

    /**
     * Returns sorted candidate ordinals matching {@code required} under {@code mode}, or {@code null} when
     * {@code required} is empty (no restriction on this side).
     */
    @Nullable
    int[] candidates(
            final boolean outputs,
            final List<String> required,
            final MatchMode mode,
            final Map<String, Set<String>> equivalentKeys) {
        if (required == null || required.isEmpty()) return null;
        final Map<String, int[]> postings = outputs ? outputPostings : inputPostings;

        // EN: Each required key k matches {k} ∪ equivalentKeys.get(k); preserving this union keeps parity
        //     with linear containsOrEquivalent even when equivalentKeys is asymmetric.
        // PT: Cada chave k casa com {k} ∪ equivalentKeys.get(k); preservar essa união mantém paridade
        //     com containsOrEquivalent linear mesmo quando equivalentKeys é assimétrico.
        // ZH: 每个键 k 匹配 {k} ∪ equivalentKeys.get(k)；保留该并集即使在 equivalentKeys 不对称时也能与线性匹配一致。
        if (mode == MatchMode.ANY) {
            final List<int[]> parts = new ArrayList<>(required.size());
            for (final String k : required) {
                final int[] expanded = expandKey(postings, k, equivalentKeys);
                if (expanded.length > 0) parts.add(expanded);
            }
            return unionSorted(parts);
        }

        // ALL and ONLY both require every key in `required` to be present.
        final List<int[]> perKey = new ArrayList<>(required.size());
        for (final String k : required) {
            final int[] expanded = expandKey(postings, k, equivalentKeys);
            if (expanded.length == 0) return EMPTY;
            perKey.add(expanded);
        }
        if (perKey.size() == 1) return perKey.get(0);

        // EN: Intersect from smallest posting list first to minimize work.
        // PT: Intersecta a partir da menor lista primeiro para minimizar trabalho.
        // ZH: 从最短的倒排列表开始求交集以减少扫描量。
        perKey.sort(Comparator.comparingInt(a -> a.length));
        int[] acc = perKey.get(0);
        for (int i = 1; i < perKey.size(); i++) {
            acc = intersectSorted(acc, perKey.get(i));
            if (acc.length == 0) return EMPTY;
        }
        return acc;
    }

    private static int[] expandKey(
            final Map<String, int[]> postings, final String key, final Map<String, Set<String>> equivalentKeys) {
        final int[] direct = postings.get(key);
        final Set<String> eqs = equivalentKeys.get(key);
        if (eqs == null || eqs.isEmpty()) {
            return direct != null ? direct : EMPTY;
        }
        final List<int[]> parts = new ArrayList<>(1 + eqs.size());
        if (direct != null) parts.add(direct);
        for (final String eq : eqs) {
            final int[] arr = postings.get(eq);
            if (arr != null) parts.add(arr);
        }
        return unionSorted(parts);
    }

    static int[] unionSorted(final List<int[]> arrays) {
        if (arrays.isEmpty()) return EMPTY;
        if (arrays.size() == 1) return arrays.get(0);
        int[] acc = arrays.get(0);
        for (int i = 1; i < arrays.size(); i++) {
            acc = unionTwoSorted(acc, arrays.get(i));
        }
        return acc;
    }

    private static int[] unionTwoSorted(final int[] a, final int[] b) {
        if (a.length == 0) return b;
        if (b.length == 0) return a;
        final int[] out = new int[a.length + b.length];
        int i = 0, j = 0, k = 0;
        while (i < a.length && j < b.length) {
            final int va = a[i];
            final int vb = b[j];
            if (va < vb) {
                out[k++] = va;
                i++;
            } else if (vb < va) {
                out[k++] = vb;
                j++;
            } else {
                out[k++] = va;
                i++;
                j++;
            }
        }
        while (i < a.length) out[k++] = a[i++];
        while (j < b.length) out[k++] = b[j++];
        return k == out.length ? out : Arrays.copyOf(out, k);
    }

    static int[] intersectSorted(final int[] a, final int[] b) {
        if (a.length == 0 || b.length == 0) return EMPTY;
        final int[] out = new int[Math.min(a.length, b.length)];
        int i = 0, j = 0, k = 0;
        while (i < a.length && j < b.length) {
            final int va = a[i];
            final int vb = b[j];
            if (va < vb) {
                i++;
            } else if (vb < va) {
                j++;
            } else {
                out[k++] = va;
                i++;
                j++;
            }
        }
        return k == out.length ? out : Arrays.copyOf(out, k);
    }
}
