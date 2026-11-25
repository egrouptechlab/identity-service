package com.stride.onboarding.shared.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.onboarding.shared.dto.AuditEntry;
import com.stride.onboarding.shared.util.DbTime;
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
 * Writes {@code audit_log} rows, inside the caller's transaction, so a row commits or rolls back
 * with the change it describes (psp-platform's {@code references/api-conventions.md} -> Audit).
 *
 * <ul>
 *     <li>{@code user_account_id} is the entry's own value when set, otherwise the actor an
 *     {@link Auditable} call bound, otherwise {@code null} (a system write).</li>
 *     <li>{@code ip_address}/{@code user_agent} come from the current request, when one is being
 *     handled; {@code null} otherwise (startup, background work).</li>
 *     <li>{@code old_values}/{@code new_values} are stored in full as JSON: nothing is redacted.</li>
 *     <li>A failure is not swallowed: if the row can't be written, the whole write fails.</li>
 * </ul>
 */
// Named explicitly: com.egroup.creawmerl has its own AuditWriter, scanned into the same context
// until foundation part 8 removes it, and bean ids collide on the unqualified class name otherwise.
@Slf4j
@Service("onboardingAuditWriter")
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
        Long userAccountId = entry.userAccountId() != null ? entry.userAccountId()
                : AuditContext.find().map(AuditContext::getPerformedByUserAccountId).orElse(null);
        try {
            auditLogs.saveAndFlush(toAuditLog(entry, userAccountId));
        } catch (RuntimeException e) {
            log.error("[AUDIT][Write] audit row could not be written, change rolled back: action={}, entityType={}, entityId={}, cause={}",
                    entry.action(), entry.entityType(), entry.entityId(), e.getClass().getName());
            throw e;
        }
    }

    private AuditLog toAuditLog(final AuditEntry entry, final Long userAccountId) {
        AuditLog log = new AuditLog();
        log.setUserAccountId(userAccountId);
        log.setApiClientId(entry.apiClientId());
        log.setProductId(entry.productId());
        log.setOrganisationId(entry.organisationId());
        log.setChannel(entry.channel());
        log.setAction(entry.action().name());
        log.setEntityType(entry.entityType());
        log.setEntityId(entry.entityId());
        log.setOldValues(toJson(entry.oldValues()));
        log.setNewValues(toJson(entry.newValues()));
        currentRequest().ifPresent(request -> {
            log.setIpAddress(request.getRemoteAddr());
            log.setUserAgent(request.getHeader("User-Agent"));
        });
        log.setCreatedAt(DbTime.now(clock));
        return log;
    }

    private com.fasterxml.jackson.databind.JsonNode toJson(final Object value) {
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
