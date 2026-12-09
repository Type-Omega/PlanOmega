package com.typeomega.planomega.recipe;

import com.typeomega.planomega.data.RecipeRef;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;

/**
 * Pure-Java searchable index of {@link RecipeRef}s (ID normalization, lookup, and {@code @mod} search).
 */
public final class RecipeIndex {

    private final List<RecipeRef> all;
    private final Map<String, RecipeRef> byId;
    private final Map<String, List<RecipeRef>> byType;

    public RecipeIndex(final List<RecipeRef> refs) {
        this.all = List.copyOf(refs);
        final Map<String, RecipeRef> idMap = new LinkedHashMap<>();
        final Map<String, List<RecipeRef>> typeMap = new LinkedHashMap<>();
        for (final RecipeRef ref : this.all) {
            idMap.putIfAbsent(ref.recipeId(), ref);
            typeMap.computeIfAbsent(ref.recipeTypeId(), k -> new ArrayList<>()).add(ref);
        }
        this.byId = Collections.unmodifiableMap(idMap);
        this.byType = Collections.unmodifiableMap(typeMap);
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
