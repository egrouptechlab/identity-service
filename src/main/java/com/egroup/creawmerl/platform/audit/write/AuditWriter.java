package com.egroup.creawmerl.platform.audit.write;

import com.egroup.creawmerl.platform.security.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.HandlerMapping;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Writes {@code audit_logs} rows, inside the caller's transaction, so a row commits or rolls back
 * with the change it describes (plan: a missing row is a data bug, not a logging gap).
 *
 * <ul>
 *     <li>{@code performed_by} is the {@link Auditable} call's actor when it names one, otherwise
 *     the signed-in user, otherwise {@code null} (a system write).</li>
 *     <li>{@code source} is {@code HTTP} and {@code endpoint} is set only for a write made while
 *     handling a request, i.e. when a route has been matched; other writes (startup, background
 *     work) have neither.</li>
 *     <li>{@code endpoint} is the matched route template with {@code :name} parameters
 *     ({@code /admin/users/:id}), or the {@link Auditable} call's operation name when it names one
 *     ({@code ussd/session-rating}). Never the concrete path, so ids don't leak.</li>
 *     <li>Payload and states are stored in full as JSON ({@link AuditJson}): nothing is redacted.</li>
 *     <li>Failures are not swallowed: if the row can't be written, the whole write fails.</li>
 * </ul>
 *
 * <p>Rows are inserted with JDBC, not JPA: {@link AuditEntityListener} calls this during a
 * Hibernate flush, where the persistence context must not be used. The JDBC connection is the
 * transaction's own.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditWriter {

    private static final Pattern PATH_VARIABLE = Pattern.compile("\\{([^}/:]+)(?::[^}]*)?}");

    private final JdbcClient jdbcClient;
    private final AuditJson auditJson;
    private final Clock clock;

    /**
     * Writes the row for one insert or update of an entity.
     *
     * @throws org.springframework.transaction.IllegalTransactionStateException when called outside
     *         a transaction, which would let the audit row and the change commit separately
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordChange(final String entityType, final Integer entityId, final AuditAction action,
                             final Object previousState, final Object newState) {
        Optional<AuditContext> context = AuditContext.find();
        Integer performedBy = context.map(AuditContext::getPerformedBy).or(CurrentUser::findId).orElse(null);
        String endpoint = context.map(AuditContext::getEndpoint).orElseGet(AuditWriter::findRouteTemplate);

        try {
            insertRow(entityType, entityId, action, performedBy, endpoint, context, previousState, newState);
        } catch (RuntimeException e) {
            // The change rolls back with its audit row; say which one, without the driver message (it can carry row data).
            log.error("[AUDIT][Write] audit row could not be written, change rolled back: entityType={}, entityId={}, action={}, endpoint={}, cause={}",
                    entityType, entityId, action, endpoint, e.getClass().getName());
            throw e;
        }
    }

    private void insertRow(final String entityType, final Integer entityId, final AuditAction action, final Integer performedBy,
                           final String endpoint, final Optional<AuditContext> context, final Object previousState, final Object newState) {
        jdbcClient.sql("""
                        insert into audit_logs (entity_type, entity_id, action, source, performed_by, performed_at,
                                                endpoint, input_payload, previous_state, new_state)
                        values (:entityType, :entityId, :action, :source, :performedBy, :performedAt,
                                :endpoint, :inputPayload, :previousState, :newState)
                        """)
                .param("entityType", entityType)
                .param("entityId", entityId)
                .param("action", action.name())
                .param("source", endpoint != null ? AuditSource.HTTP.name() : null)
                .param("performedBy", performedBy)
                .param("performedAt", LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC))
                .param("endpoint", endpoint)
                .param("inputPayload", auditJson.toJson(context.map(AuditContext::getInputPayload).orElse(null)))
                .param("previousState", auditJson.toJson(previousState))
                .param("newState", auditJson.toJson(newState))
                .update();
    }

    /**
     * {@code /admin/users/{id}} → {@code /admin/users/:id}; {@code null} when no request is being
     * handled.
     */
    private static String findRouteTemplate() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return null;
        }
        HttpServletRequest request = attributes.getRequest();
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (pattern == null) {
            return null;
        }
        return PATH_VARIABLE.matcher(pattern.toString()).replaceAll(":$1");
    }
}
