package com.egroup.creawmerl.shared.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Locale;

/** Common paging and name-search parameters for query-bound filter POJOs. */
@Getter
@Setter
public class PagedFiltersDto {

    public static final int MAX_PAGE = 1_000_000;
    public static final int MAX_PAGE_SIZE = 100;
    public static final int DEFAULT_PAGE_SIZE = 20;

    @Min(value = 1, message = UserMessages.PAGE_OUT_OF_RANGE)
    @Max(value = MAX_PAGE, message = UserMessages.PAGE_OUT_OF_RANGE)
    private Integer page = 1;

    @Min(value = 1, message = UserMessages.PAGE_SIZE_OUT_OF_RANGE)
    @Max(value = MAX_PAGE_SIZE, message = UserMessages.PAGE_SIZE_OUT_OF_RANGE)
    private Integer pageSize;

    private String search;

    @Getter(lombok.AccessLevel.NONE)
    @Setter(lombok.AccessLevel.NONE)
    private final Integer defaultPageSize;

    public PagedFiltersDto() {
        this(DEFAULT_PAGE_SIZE);
    }

    /** Audit lists default to 25; assignee lists deliberately leave the size unspecified. */
    protected PagedFiltersDto(final Integer defaultPageSize) {
        this.defaultPageSize = defaultPageSize;
        this.pageSize = defaultPageSize;
    }

    public PagedFiltersDto(final Integer page, final Integer pageSize, final String search) {
        this();
        setPage(page);
        setPageSize(pageSize);
        setSearch(search);
    }

    public void setPage(final Integer page) {
        this.page = page == null ? 1 : page;
    }

    public void setPageSize(final Integer pageSize) {
        this.pageSize = pageSize == null ? defaultPageSize : pageSize;
    }

    public void setSearch(final String search) {
        this.search = search == null || search.isBlank() ? null : search.trim();
    }

    public Pageable toPageable() {
        return PageRequest.of(page - 1, pageSize, Sort.by("id"));
    }

    public String searchPattern() {
        return search == null ? null : "%" + search.toLowerCase(Locale.ROOT) + "%";
    }

    public boolean hasSearch() {
        return search != null;
    }
}
