package com.egroup.creawmerl.platform.audit.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;

/** One {@code audit_logs} row as {@code GET /audit-logs} returns it, payload and states as stored (nothing redacted). */
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class AuditLogResponseDto {

    private final Integer id;

    private final String entityType;

    private final Integer entityId;

    private final String action;

    private final String source;

    private final Integer performedBy;

    private final String performedByName;

    private final Instant performedAt;

    private final String endpoint;

    private final String eventName;

    private final String inputPayload;

    private final String previousState;

    private final String newState;
}
