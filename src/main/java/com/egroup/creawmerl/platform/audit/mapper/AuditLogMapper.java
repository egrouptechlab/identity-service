package com.egroup.creawmerl.platform.audit.mapper;

import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.audit.model.AuditLog;
import org.springframework.stereotype.Component;

/**
 * Translates {@link AuditLog} rows into their API shape. Payload and states are returned exactly as
 * stored: nothing is redacted (decided 2026-11-07).
 */
@Component
public class AuditLogMapper {

    /** Shown as the actor of rows with no user, e.g. background work. */
    public static final String SYSTEM_ACTOR = "System";

    /** {@code performedByName} is ignored for rows with no user, which show {@link #SYSTEM_ACTOR}. */
    public AuditLogResponseDto toDto(final AuditLog log, final String performedByName) {
        return AuditLogResponseDto.builder()
                .id(log.getId())
                .entityType(log.getEntityType())
                .entityId(log.getEntityId())
                .action(log.getAction().name())
                .source(log.getSource() == null ? null : log.getSource().name())
                .performedBy(log.getPerformedBy())
                .performedByName(log.getPerformedBy() == null ? SYSTEM_ACTOR : performedByName)
                .performedAt(log.getPerformedAt())
                .endpoint(log.getEndpoint())
                .eventName(log.getEventName())
                .inputPayload(log.getInputPayload())
                .previousState(log.getPreviousState())
                .newState(log.getNewState())
                .build();
    }
}
