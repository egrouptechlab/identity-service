package com.stride.identity.shared.dto;

import java.util.List;
import java.util.Map;

/**
 * Every list `GET`'s `data` shape (psp-platform's `references/api-conventions.md` -> Paged
 * lists). {@code totals} is always a separate query over the whole filtered set, never summed
 * from one page.
 */
public record PagedResponse<T>(List<T> items, int page, int pageSize, long totalItems, int totalPages, Map<String, Long> totals) {

    public static <T> PagedResponse<T> of(final List<T> items, final int page, final int pageSize, final long totalItems,
                                              final Map<String, Long> totals) {
        int totalPages = pageSize <= 0 ? 0 : (int) Math.ceil((double) totalItems / pageSize);
        return new PagedResponse<>(items, page, pageSize, totalItems, totalPages, totals);
    }
}
