package com.egroup.creawmerl.shared.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/** The {@code data} of every list {@code GET} (portal contract, Paged lists). {@code page} is 1-based. */
public record PaginatedResponseDto<T>(List<T> items, int page, int pageSize, long totalItems, int totalPages) {

    /** A contract page from a Spring Data page (0-based), converting each row. */
    public static <E, T> PaginatedResponseDto<T> from(final Page<E> page, final Function<E, T> mapper) {
        return new PaginatedResponseDto<>(page.getContent().stream().map(mapper).toList(),
                page.getNumber() + 1, page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    /** Page {@code page} (1-based) of a list already in memory; without a {@code pageSize} the whole list is one page. */
    public static <T> PaginatedResponseDto<T> of(final List<T> all, final int page, final Integer pageSize) {
        int size = pageSize == null ? Math.max(1, all.size()) : pageSize;
        int totalPages = (int) Math.ceil(all.size() / (double) size);
        List<T> items = all.stream().skip((long) (page - 1) * size).limit(size).toList();
        return new PaginatedResponseDto<>(items, page, size, all.size(), totalPages);
    }
}
