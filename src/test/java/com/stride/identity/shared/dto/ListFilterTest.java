package com.stride.identity.shared.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.stride.identity.shared.exception.ValidationException;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@DisplayName("ListFilter: shared paging, order, date range and prefix search")
class ListFilterTest {

    @Test
    @DisplayName("search is a trimmed prefix pattern with LIKE wildcards escaped, or null when blank")
    void searchIsAnEscapedPrefix() {
        assertThat(ListFilter.builder().search("  acme ").build().searchPattern()).isEqualTo("acme%");
        assertThat(ListFilter.builder().search("50%_off[1]\\x").build().searchPattern()).isEqualTo("50\\%\\_off\\[1]\\\\x%");
        assertThat(ListFilter.builder().search("   ").build().searchPattern()).isNull();
        assertThat(ListFilter.builder().build().searchPattern()).isNull();
    }

    @Test
    @DisplayName("a page is zero-indexed, in the list's order and then by id newest first")
    void ordersWithAnIdTieBreak() {
        Pageable second = ListFilter.builder().page(2).pageSize(10).build().pageable(Sort.by("createdAt").ascending());

        assertThat(second.getPageNumber()).isEqualTo(1);
        assertThat(second.getPageSize()).isEqualTo(10);
        assertThat(second.getSort()).isEqualTo(Sort.by("createdAt").ascending().and(Sort.by(Sort.Direction.DESC, "id")));
        assertThat(ListFilter.builder().build().pageable(Sort.by("createdAt")).getPageSize()).isEqualTo(ListFilter.DEFAULT_PAGE_SIZE);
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
