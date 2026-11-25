package com.egroup.creawmerl.shared.util;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/** Collection transformations used when batching related-row lookups. */
public final class CollectionUtils {

    private CollectionUtils() {
    }

    /** Extracts distinct non-null values in encounter order without changing the source collection. */
    public static <T, V> List<V> distinctNonNullValues(final Collection<T> rows, final Function<T, V> value) {
        return rows.stream().map(value).filter(Objects::nonNull).distinct().toList();
    }
}
