package com.stride.identity.audit;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import lombok.Builder;
import lombok.Getter;

/**
 * One {@code audit_log} row as the back-office audit log shows it, with the names of the actor and
 * merchant resolved. Old and new values are returned as stored: audit writers never put a secret,
 * hash or unmasked credential in them.
 */
@Getter
@Builder
public class AuditLogResponse {
    private final Long id;
    /** {@code USER}, {@code API_CLIENT}, or {@code SYSTEM} when neither actor is recorded. */
    private final String actorType;
    private final Long userAccountId;
    private final String userName;
    private final Long apiClientId;
    private final String apiClientName;
    private final Long organisationId;
    private final String organisationName;
    private final Long productId;
    private final String channel;
    private final String action;
    private final String entityType;
    private final Long entityId;
    private final JsonNode oldValues;
    private final JsonNode newValues;
    private final String ipAddress;
    private final String userAgent;
    private final Instant createdAt;
}
