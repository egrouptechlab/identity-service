package com.stride.identity.platform.audit;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Finds the audit row that created each of a page of entities, so list rows can show who added
 * them without one query per row. Callers resolve the actor's name themselves.
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuditCreations {

    private final AuditLogRepository auditLogs;

    /** Entity id -> its earliest {@code action} row; entities without one are absent. */
    public Map<Long, AuditLog> firstByEntity(final String entityType, final Collection<Long> entityIds, final AuditAction action) {
        Map<Long, AuditLog> first = new LinkedHashMap<>();
        if (entityIds.isEmpty()) {
            return first;
        }
        auditLogs.findByEntityTypeAndEntityIdInAndActionOrderByCreatedAtAscIdAsc(entityType, entityIds, action.name())
                .forEach(row -> first.putIfAbsent(row.getEntityId(), row));
        return first;
    }
}
