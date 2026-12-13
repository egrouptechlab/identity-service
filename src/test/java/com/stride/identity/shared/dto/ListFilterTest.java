package com.stride.identity.shared.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.stride.identity.shared.exception.ValidationException;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@DisplayName("ListFilter: shared paging, sort, date range and prefix search")
class ListFilterTest {

    private static final Map<String, String> SORTS = Map.of("created_at", "createdAt", "name", "name");

    @Test
    @DisplayName("search is a trimmed prefix pattern with LIKE wildcards escaped, or null when blank")
    void searchIsAnEscapedPrefix() {
        assertThat(ListFilter.builder().search("  acme ").build().searchPattern()).isEqualTo("acme%");
        assertThat(ListFilter.builder().search("50%_off[1]\\x").build().searchPattern()).isEqualTo("50\\%\\_off\\[1]\\\\x%");
        assertThat(ListFilter.builder().search("   ").build().searchPattern()).isNull();
        assertThat(ListFilter.builder().build().searchPattern()).isNull();
    }

    @Test
    @DisplayName("the requested sort, then id newest first; the default when none is sent")
    void sortsWithAnIdTieBreak() {
        Pageable named = ListFilter.builder().page(2).pageSize(10).sort("name:asc").build().pageable(SORTS, "created_at:desc");
        Pageable fallback = ListFilter.builder().build().pageable(SORTS, "created_at:desc");

        assertThat(named.getPageNumber()).isEqualTo(1);
        assertThat(named.getPageSize()).isEqualTo(10);
        assertThat(named.getSort()).isEqualTo(Sort.by("name").ascending().and(Sort.by(Sort.Direction.DESC, "id")));
        assertThat(fallback.getSort()).isEqualTo(Sort.by("createdAt").descending().and(Sort.by(Sort.Direction.DESC, "id")));
        assertThat(fallback.getPageSize()).isEqualTo(ListFilter.DEFAULT_PAGE_SIZE);
    }

    @Test
    @DisplayName("an unlisted sort field or direction is a 422 on sort")
    void refusesUnknownSorts() {
        assertThatThrownBy(() -> ListFilter.builder().sort("email:asc").build().pageable(SORTS, "created_at:desc"))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> ListFilter.builder().sort("name:up").build().pageable(SORTS, "created_at:desc"))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> ListFilter.builder().sort("name").build().pageable(SORTS, "created_at:desc"))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("page below 1, page size outside 1..100, or a start after the end is a 422")
    void validatesPagingAndRange() {
        assertThatThrownBy(() -> ListFilter.builder().page(0).build().validate()).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> ListFilter.builder().pageSize(101).build().validate()).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> ListFilter.builder().from(Instant.parse("2026-12-02T00:00:00Z"))
                .to(Instant.parse("2026-12-01T00:00:00Z")).build().validate()).isInstanceOf(ValidationException.class);
        ListFilter.builder().pageSize(100).build().validate();
    }
}
