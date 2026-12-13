package com.stride.identity.audit;

import com.stride.identity.shared.dto.ListFilter;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

/**
 * The audit log's filters: the shared paging, sort and date range, plus the actor, merchant and
 * entity ids and the action, each served by an {@code audit_log} index. The log has no text search.
 */
@Getter
@SuperBuilder
public class AuditLogFilter extends ListFilter {
    private final Long userAccountId;
    private final Long apiClientId;
    private final Long organisationId;
    private final String action;
    private final String entityType;
    private final Long entityId;
}
