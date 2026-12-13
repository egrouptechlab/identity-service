package com.stride.identity.audit;

import com.stride.identity.platform.accesscontrol.Permissions;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.dto.PagedResponse;
import com.stride.identity.shared.web.ApiResponses;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The read-only audit trail: a filtered page of entries, one entry, and the filter options. Every
 * route requires {@code psp.audit.view}; there is no write route.
 */
@RestController
@RequestMapping("/audit-logs")
@RequiredArgsConstructor
public class AuditLogController {

    private final AuditLogService auditLogs;

    @GetMapping
    @PreAuthorize(Permissions.CAN_VIEW_AUDIT)
    public ResponseEntity<ApiResponse<PagedResponse<AuditLogResponse>>> list(
            @RequestParam(defaultValue = "1") final int page,
            @RequestParam(defaultValue = "25") final int pageSize,
            @RequestParam(required = false) final String sort,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) final Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) final Instant to,
            @RequestParam(name = "user_account_id", required = false) final Long userAccountId,
            @RequestParam(name = "api_client_id", required = false) final Long apiClientId,
            @RequestParam(name = "organisation_id", required = false) final Long organisationId,
            @RequestParam(required = false) final String action,
            @RequestParam(name = "entity_type", required = false) final String entityType,
            @RequestParam(name = "entity_id", required = false) final Long entityId) {
        return ApiResponses.ok(auditLogs.list(AuditLogFilter.builder()
                .page(page).pageSize(pageSize).sort(sort).from(from).to(to)
                .userAccountId(userAccountId).apiClientId(apiClientId).organisationId(organisationId)
                .action(action).entityType(entityType).entityId(entityId).build()));
    }

    @GetMapping("/options")
    @PreAuthorize(Permissions.CAN_VIEW_AUDIT)
    public ResponseEntity<ApiResponse<AuditLogOptionsResponse>> options() {
        return ApiResponses.ok(auditLogs.options());
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permissions.CAN_VIEW_AUDIT)
    public ResponseEntity<ApiResponse<AuditLogResponse>> get(@PathVariable final long id) {
        return ApiResponses.ok(auditLogs.get(id));
    }
}
