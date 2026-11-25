package com.egroup.creawmerl.platform.audit.dto;

import com.egroup.creawmerl.platform.audit.write.AuditAction;
import com.egroup.creawmerl.platform.audit.write.AuditSource;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.BindParam;

import java.time.LocalDate;
import java.beans.ConstructorProperties;

/**
 * The filters and sort order of the audit-log list ({@code GET /audit-logs}), with the portal
 * contract's names: {@code page},
 * {@code pageSize} (≤ 100, default 25), {@code search}, {@code source}, {@code module} (entity
 * type), {@code action}, {@code performed_by}, {@code targetId}, {@code from}/{@code to}
 * ({@code YYYY-MM-DD}), {@code sortBy} ({@code id} or {@code performed_at}) and {@code sortOrder}.
 */
@Getter
@Setter
public class AuditLogFiltersDto extends PagedFiltersDto {

    /** The portal contract's default for the audit log, larger than other lists. */
    public static final int DEFAULT_PAGE_SIZE = 25;

    private AuditSource source;
    private String module;
    private AuditAction action;
    private Integer performedBy;
    private Integer targetId;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate from;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate to;
    @Pattern(regexp = "id|performed_at", message = "Sort by id or performed_at.")
    private String sortBy;
    @Pattern(regexp = "asc|desc", message = "Use asc or desc.")
    private String sortOrder;

    @ConstructorProperties({"page", "pageSize", "search", "source", "module", "action", "performedBy", "targetId", "from", "to", "sortBy", "sortOrder"})
    public AuditLogFiltersDto(final Integer page, final Integer pageSize, final String search,
                              final AuditSource source, final String module, final AuditAction action,
                              @BindParam("performed_by") final Integer performedBy, final Integer targetId,
                              @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) final LocalDate from,
                              @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) final LocalDate to,
                              final String sortBy, final String sortOrder) {
        super(DEFAULT_PAGE_SIZE);
        setPage(page);
        setPageSize(pageSize);
        setSearch(search);
        this.source = source;
        this.module = module;
        this.action = action;
        this.performedBy = performedBy;
        this.targetId = targetId;
        this.from = from;
        this.to = to;
        this.sortBy = sortBy == null ? "performed_at" : sortBy;
        this.sortOrder = sortOrder == null ? "desc" : sortOrder;
    }

    /** Whether {@code sortOrder} is {@code asc}. */
    public boolean ascending() {
        return "asc".equals(sortOrder);
    }

    /** The entity property to sort by: {@code sortBy=id} or {@code performed_at}. */
    public String sortProperty() {
        return "id".equals(sortBy) ? "id" : "performedAt";
    }
}
