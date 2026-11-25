package com.egroup.creawmerl.shared.util;

import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Small helpers for building lookup maps from query results. */
public final class MapUtils {

    private MapUtils() {
    }

    /** The rows keyed by {@code key}, e.g. {@code indexBy(roles, Role::getId)}. */
    public static <K, T> Map<K, T> indexBy(final Collection<T> rows, final Function<T, K> key) {
        return rows.stream().collect(Collectors.toMap(key, Function.identity()));
    }

    /** The value for {@code key}, or {@code null} when {@code key} is {@code null}: a nullable link ({@code Map.of()} rejects a null key). */
    public static <K, V> V getOrNull(final Map<K, V> map, final K key) {
        return key == null ? null : map.get(key);
    }
}
