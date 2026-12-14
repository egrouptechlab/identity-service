package com.stride.identity.platform.audit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.shared.util.DbTime;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Writes {@code audit_log} rows inside the caller's transaction, so a row commits or rolls back
 * with the change it describes. Every service write that changes rows calls {@link #record}, which
 * also logs the action and ids (never the old or new values) as the write's troubleshooting trail.
 *
 * <ul>
 *     <li>The actor is the entry's own {@code userAccountId} or {@code apiClientId}; neither means a system write.</li>
 *     <li>{@code ip_address}/{@code user_agent} come from the current request, when one is being handled.</li>
 *     <li>A failure is not swallowed: if the row can't be written, the whole write fails.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditWriter {

    private final AuditLogRepository auditLogs;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    /**
     * @throws org.springframework.transaction.IllegalTransactionStateException when called outside
     *         a transaction, which would let the audit row and the change commit separately
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(final AuditEntry entry) {
        try {
            auditLogs.saveAndFlush(toAuditLog(entry));
            log.info("[AUDIT][Write] action={}, entityType={}, entityId={}, organisationId={}, userAccountId={}, apiClientId={}",
                    entry.getAction(), entry.getEntityType(), entry.getEntityId(), entry.getOrganisationId(),
                    entry.getUserAccountId(), entry.getApiClientId());
        } catch (RuntimeException e) {
            log.error("[AUDIT][Write] audit row could not be written, change rolled back: action={}, entityType={}, entityId={}, cause={}",
                    entry.getAction(), entry.getEntityType(), entry.getEntityId(), e.getClass().getName());
            throw e;
        }
    }

    private AuditLog toAuditLog(final AuditEntry entry) {
        AuditLog row = new AuditLog();
        row.setUserAccountId(entry.getUserAccountId());
        row.setApiClientId(entry.getApiClientId());
        row.setProductId(entry.getProductId());
        row.setOrganisationId(entry.getOrganisationId());
        row.setChannel(entry.getChannel());
        row.setAction(entry.getAction().name());
        row.setEntityType(entry.getEntityType());
        row.setEntityId(entry.getEntityId());
        row.setOldValues(toJson(entry.getOldValues()));
        row.setNewValues(toJson(entry.getNewValues()));
        currentRequest().ifPresent(request -> {
            row.setIpAddress(request.getRemoteAddr());
            row.setUserAgent(request.getHeader("User-Agent"));
        });
        row.setCreatedAt(DbTime.now(clock));
        return row;
    }

    private JsonNode toJson(final Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.valueToTree(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Could not serialise an audit value", e);
        }
    }

    private static Optional<HttpServletRequest> currentRequest() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? Optional.of(attributes.getRequest())
                : Optional.empty();
    }
}
