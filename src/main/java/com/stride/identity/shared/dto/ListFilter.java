package com.stride.identity.shared.dto;

import com.stride.identity.shared.exception.ValidationException;
import java.time.Instant;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Paging, creation-date range and search shared by every list route. A list adds only the
 * filters its indexes serve (ids and statuses) in a subclass.
 *
 * <p>{@code search} is a prefix match ({@code term%}) on one or two indexed columns per list, never
 * {@code %term%}, so the database can seek instead of scanning. It is compared without
 * {@code lower()}: SQL Server's default collation is case-insensitive, and wrapping the column
 * would stop the index being used.</p>
 */
@Getter
@SuperBuilder
public class ListFilter {

    public static final int MAX_PAGE_SIZE = 100;
    public static final int DEFAULT_PAGE_SIZE = 25;
    /** The character that escapes {@code %}, {@code _} and itself in {@link #searchPattern()}. */
    public static final char LIKE_ESCAPE = '\\';

    @Builder.Default
    private final int page = 1;
    @Builder.Default
    private final int pageSize = DEFAULT_PAGE_SIZE;
    /** Created at or after this instant. */
    private final Instant from;
    /** Created before this instant. */
    private final Instant to;
    private final String search;

    /** 422 for a page below 1, a page size outside 1..{@value #MAX_PAGE_SIZE}, or {@code from} after {@code to}. */
    public void validate() {
        if (page < 1) {
            throw ValidationException.field("page", "Page must be 1 or more.");
        }
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw ValidationException.field("pageSize", "Page size must be from 1 to " + MAX_PAGE_SIZE + ".");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw ValidationException.field("from", "The start is after the end.");
        }
    }

    /** {@code term%} with LIKE wildcards in the term escaped, or {@code null} when there is no search. */
    public String searchPattern() {
        if (search == null || search.isBlank()) {
            return null;
        }
        StringBuilder pattern = new StringBuilder();
        for (char c : search.trim().toCharArray()) {
            if (c == '%' || c == '_' || c == '[' || c == LIKE_ESCAPE) {
                pattern.append(LIKE_ESCAPE);
            }
            pattern.append(c);
        }
        return pattern.append('%').toString();
    }

    /**
     * This page in the list's fixed order and then by id, newest first, so rows with equal sort
     * values keep a stable order across pages.
     */
    public Pageable pageable(Sort order) {
        return PageRequest.of(page - 1, pageSize, order.and(Sort.by(Sort.Direction.DESC, "id")));
    }
}
