package com.stride.identity.shared.dto;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;

/** Projection: how many rows have one status, for a list's {@code totals}. */
public interface StatusCount {

    String getStatus();

    long getTotal();

    /** Status -> count, sorted by status; a row with no status is left out. */
    static Map<String, Long> toTotals(final Collection<? extends StatusCount> counts) {
        Map<String, Long> totals = new TreeMap<>();
        counts.stream().filter(count -> count.getStatus() != null)
                .forEach(count -> totals.merge(count.getStatus(), count.getTotal(), Long::sum));
        return totals;
    }
}
