package com.typeomega.planomega.recipe;

import com.typeomega.planomega.data.RecipeRef;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;

/**
 * Pure-Java searchable index of {@link RecipeRef}s, {@link RecipeMeta}, and {@link ResourceEntry}s.
 */
public final class RecipeIndex {

    public enum MatchMode {
        ANY,
        ALL,
        ONLY
    }

    public record ResourceEntry(String key, String displayName, String modId, boolean fluid) {}

    public record RecipeMeta(
            RecipeRef ref,
            List<String> inputKeys,
            List<String> outputKeys,
            int durationTicks,
            long euPerTick,
            String tier) {}

    private final List<RecipeRef> all;
    private final Map<String, RecipeRef> byId;
    private final Map<String, List<RecipeRef>> byType;
    private final List<RecipeMeta> metas;
    private final List<ResourceEntry> resources;
    private final Map<String, ResourceEntry> resourceByKey;
    private final Map<String, Set<String>> equivalentKeys;
    private final ResourcePostingIndex postingIndex;
    private final String[] resLowerNames;
    private final String[] resLowerKeys;
    private final String[] resLowerMods;

    public RecipeIndex(final List<RecipeRef> refs) {
        this(refs, buildDefaultMetas(refs), List.of(), Map.of());
    }

    private RecipeIndex(
            final List<RecipeRef> refs,
            final List<RecipeMeta> metas,
            final List<ResourceEntry> resources,
            final Map<String, Set<String>> equivalentKeys) {
        this.all = List.copyOf(refs);
        final Map<String, RecipeRef> idMap = new LinkedHashMap<>();
        final Map<String, List<RecipeRef>> typeMap = new LinkedHashMap<>();
        for (final RecipeRef ref : this.all) {
            idMap.putIfAbsent(ref.recipeId(), ref);
            typeMap.computeIfAbsent(ref.recipeTypeId(), k -> new ArrayList<>()).add(ref);
        }
        this.byId = Collections.unmodifiableMap(idMap);
        this.byType = Collections.unmodifiableMap(typeMap);
        this.metas = List.copyOf(metas);
        this.resources = List.copyOf(resources);
        final Map<String, ResourceEntry> rMap = new LinkedHashMap<>();
        for (final ResourceEntry re : this.resources) {
            rMap.putIfAbsent(re.key(), re);
        }
        this.resourceByKey = Collections.unmodifiableMap(rMap);
        this.equivalentKeys = equivalentKeys == null ? Map.of() : Collections.unmodifiableMap(equivalentKeys);
        this.postingIndex = ResourcePostingIndex.build(this.metas);
        this.resLowerNames = new String[this.resources.size()];
        this.resLowerKeys = new String[this.resources.size()];
        this.resLowerMods = new String[this.resources.size()];
        for (int i = 0; i < this.resources.size(); i++) {
            final ResourceEntry re = this.resources.get(i);
            this.resLowerNames[i] = re.displayName().toLowerCase(Locale.ROOT);
            this.resLowerKeys[i] = re.key().toLowerCase(Locale.ROOT);
            this.resLowerMods[i] = re.modId().toLowerCase(Locale.ROOT);
        }
    }

    public static RecipeIndex withMeta(final List<RecipeMeta> metas, final List<ResourceEntry> resources) {
        return withMeta(metas, resources, Map.of());
    }

    public static RecipeIndex withMeta(
            final List<RecipeMeta> metas,
            final List<ResourceEntry> resources,
            final Map<String, Set<String>> equivalentKeys) {
        final List<RecipeRef> refs = new ArrayList<>(metas.size());
        for (final RecipeMeta m : metas) refs.add(m.ref());
        return new RecipeIndex(refs, metas, resources, equivalentKeys);
    }

    public static int preferredModRank(@Nullable final String namespace) {
        if ("gtceu".equals(namespace)) return 0;
        if ("minecraft".equals(namespace)) return 1;
        if ("gtna".equals(namespace)) return 2;
        return 3;
    }

    private static List<RecipeMeta> buildDefaultMetas(final List<RecipeRef> refs) {
        final List<RecipeMeta> out = new ArrayList<>(refs.size());
        for (final RecipeRef ref : refs) {
            out.add(new RecipeMeta(ref, List.of(), List.of(), 20, 0L, "ULV"));
        }
        return out;
    }

    // EN: EMI/JEMI wraps JEI recipe IDs as "jei:/namespace/path"; normalize back to "namespace:path".
    // PT: EMI/JEMI encapsula IDs de receita do JEI como "jei:/namespace/path"; normaliza para "namespace:path".
    // ZH: EMI/JEMI 会把 JEI 配方 ID 包装为 "jei:/namespace/path"，此处还原为 "namespace:path"。
    public static String normalizeRecipeId(@Nullable final String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.startsWith("jei:/")) {
            s = s.substring("jei:/".length());
            final int slash = s.indexOf('/');
            if (slash > 0 && slash < s.length() - 1) {
                s = s.substring(0, slash) + ":" + s.substring(slash + 1);
            }
        } else if (s.startsWith("/")) {
            s = s.substring(1);
        }
        return s;
    }

    @Nullable
    public RecipeRef findById(@Nullable final String recipeId) {
        if (recipeId == null || recipeId.isBlank()) return null;
        final RecipeRef exact = byId.get(recipeId);
        if (exact != null) return exact;
        final String normalized = normalizeRecipeId(recipeId);
        return normalized.isEmpty() ? null : byId.get(normalized);
    }

    public List<RecipeRef> byType(final String recipeTypeId) {
        return byType.getOrDefault(recipeTypeId, List.of());
    }

    public List<RecipeRef> all() {
        return all;
    }

    public List<RecipeMeta> metas() {
        return metas;
    }

    public List<ResourceEntry> resources() {
        return resources;
    }

    public String resourceName(final String key) {
        final ResourceEntry re = resourceByKey.get(key);
        return re != null ? re.displayName() : key;
    }

    public List<ResourceEntry> searchResources(@Nullable final String query) {
        if (query == null || query.isBlank()) return resources;
        final String[] tokens = query.trim().toLowerCase(Locale.ROOT).split("\\s+");
        final List<ResourceEntry> out = new ArrayList<>();
        for (int i = 0; i < resources.size(); i++) {
            final String name = resLowerNames[i];
            final String key = resLowerKeys[i];
            final String mod = resLowerMods[i];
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
            if (ok) out.add(resources.get(i));
        }
        return out;
    }

    public List<RecipeMeta> findProducers(final String resourceKey) {
        return filterRecipes(List.of(), MatchMode.ANY, List.of(resourceKey), MatchMode.ANY, null, null);
    }

    public List<RecipeMeta> findConsumers(final String resourceKey) {
        return filterRecipes(List.of(resourceKey), MatchMode.ANY, List.of(), MatchMode.ANY, null, null);
    }

    public List<RecipeMeta> filterRecipes(
            final List<String> takesKeys,
            final MatchMode takesMode,
            final List<String> makesKeys,
            final MatchMode makesMode,
            @Nullable final String tierFilter,
            @Nullable final String query) {
        final int[] takesCand = postingIndex.candidates(false, takesKeys, takesMode, equivalentKeys);
        if (takesCand != null && takesCand.length == 0) return List.of();
        final int[] makesCand = postingIndex.candidates(true, makesKeys, makesMode, equivalentKeys);
        if (makesCand != null && makesCand.length == 0) return List.of();

        final int[] candidates;
        if (takesCand != null && makesCand != null) {
            candidates = ResourcePostingIndex.intersectSorted(takesCand, makesCand);
            if (candidates.length == 0) return List.of();
        } else {
            candidates = takesCand != null ? takesCand : makesCand;
        }

        // EN: Build ONLY check sets once outside the candidate loop instead of allocating per recipe.
        // PT: Monta os conjuntos do modo ONLY uma única vez fora do loop em vez de alocar por receita.
        // ZH: 在候选循环外仅构建一次 ONLY 校验集合，避免按配方重复分配。
        final Set<String> takesReqSet =
                (takesMode == MatchMode.ONLY && takesKeys != null && !takesKeys.isEmpty())
                        ? new HashSet<>(takesKeys)
                        : null;
        final Set<String> makesReqSet =
                (makesMode == MatchMode.ONLY && makesKeys != null && !makesKeys.isEmpty())
                        ? new HashSet<>(makesKeys)
                        : null;

        final String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        final String[] tokens = q.isEmpty() ? new String[0] : q.split("\\s+");
        final boolean hasTier = tierFilter != null && !tierFilter.isEmpty();

        final List<RecipeMeta> out = new ArrayList<>();
        if (candidates == null) {
            for (final RecipeMeta meta : metas) {
                if (matchesPostCandidate(meta, hasTier, tierFilter, takesReqSet, makesReqSet, tokens)) {
                    out.add(meta);
                }
            }
        } else {
            for (final int ordinal : candidates) {
                final RecipeMeta meta = metas.get(ordinal);
                if (matchesPostCandidate(meta, hasTier, tierFilter, takesReqSet, makesReqSet, tokens)) {
                    out.add(meta);
                }
            }
        }
        return out;
    }

    private boolean matchesPostCandidate(
            final RecipeMeta meta,
            final boolean hasTier,
            @Nullable final String tierFilter,
            @Nullable final Set<String> takesReqSet,
            @Nullable final Set<String> makesReqSet,
            final String[] tokens) {
        if (hasTier && !tierFilter.equalsIgnoreCase(meta.tier())) {
            return false;
        }
        if (takesReqSet != null && !allActualInRequired(meta.inputKeys(), takesReqSet)) {
            return false;
        }
        if (makesReqSet != null && !allActualInRequired(meta.outputKeys(), makesReqSet)) {
            return false;
        }
        return tokens.length == 0 || matchesTokens(meta.ref(), tokens, r -> ioDisplayText(meta));
    }

    private boolean allActualInRequired(final List<String> actual, final Set<String> reqSet) {
        if (actual.isEmpty()) return false;
        for (final String a : actual) {
            if (!containsOrEquivalent(reqSet, a)) return false;
        }
        return true;
    }

    private String ioDisplayText(final RecipeMeta meta) {
        final StringBuilder sb = new StringBuilder();
        for (final String k : meta.inputKeys()) {
            sb.append(resourceName(k)).append(' ').append(k).append(' ');
        }
        for (final String k : meta.outputKeys()) {
            sb.append(resourceName(k)).append(' ').append(k).append(' ');
        }
        return sb.toString();
    }

    private boolean containsOrEquivalent(final Set<String> set, final String key) {
        if (set.contains(key)) return true;
        final Set<String> eqs = equivalentKeys.get(key);
        if (eqs == null || eqs.isEmpty()) return false;
        for (final String eq : eqs) {
            if (set.contains(eq)) return true;
        }
        return false;
    }

    public static Map<String, List<RecipeMeta>> groupByMachine(final List<RecipeMeta> list) {
        final Map<String, List<RecipeMeta>> grouped = new LinkedHashMap<>();
        for (final RecipeMeta m : list) {
            grouped.computeIfAbsent(m.ref().recipeTypeId(), k -> new ArrayList<>()).add(m);
        }
        return grouped;
    }

    public static int pageCount(final int totalItems, final int pageSize) {
        if (totalItems <= 0 || pageSize <= 0) return 1;
        return (totalItems + pageSize - 1) / pageSize;
    }

    public static <T> List<T> pageSlice(final List<T> list, final int page, final int pageSize) {
        if (list.isEmpty() || pageSize <= 0) return List.of();
        final int pages = pageCount(list.size(), pageSize);
        final int clamped = Math.max(0, Math.min(pages - 1, page));
        final int from = clamped * pageSize;
        final int to = Math.min(list.size(), from + pageSize);
        return list.subList(from, to);
    }

    public List<RecipeRef> search(@Nullable final String query, final int limit) {
        return search(query, limit, ref -> "");
    }

    public List<RecipeRef> search(
            @Nullable final String query,
            final int limit,
            final Function<RecipeRef, String> extraNames) {
        if (limit <= 0) return List.of();
        final String trimmed = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            return all.size() <= limit ? all : all.subList(0, limit);
        }
        final String[] tokens = trimmed.split("\\s+");
        final List<RecipeRef> matches = new ArrayList<>(Math.min(limit, 64));
        for (final RecipeRef ref : all) {
            if (matchesTokens(ref, tokens, extraNames)) {
                matches.add(ref);
                if (matches.size() >= limit) break;
            }
        }
        return matches;
    }

    private static boolean matchesTokens(
            final RecipeRef ref, final String[] tokens, final Function<RecipeRef, String> extraNames) {
        final String rid = ref.recipeId().toLowerCase(Locale.ROOT);
        final String rtype = ref.recipeTypeId().toLowerCase(Locale.ROOT);
        final String mname = ref.machineName().toLowerCase(Locale.ROOT);
        String ioNames = null;
        for (final String tok : tokens) {
            if (tok.isEmpty()) continue;
            if (tok.startsWith("@")) {
                final String mod = tok.substring(1);
                if (!mod.isEmpty() && !rid.startsWith(mod + ":") && !rtype.startsWith(mod + ":")) {
                    return false;
                }
                continue;
            }
            if (mname.contains(tok) || rid.contains(tok) || rtype.contains(tok)) {
                continue;
            }
            if (ioNames == null) {
                ioNames = extraNames.apply(ref).toLowerCase(Locale.ROOT);
            }
            if (!ioNames.contains(tok)) {
                return false;
            }
        }
        return true;
    }
}
