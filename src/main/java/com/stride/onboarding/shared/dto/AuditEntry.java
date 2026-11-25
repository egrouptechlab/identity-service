package com.stride.onboarding.shared.dto;

import com.stride.onboarding.shared.audit.AuditAction;
import com.stride.onboarding.shared.audit.AuditContext;
import com.stride.onboarding.shared.audit.AuditEntityType;
import com.stride.onboarding.shared.audit.AuditWriter;
import com.stride.onboarding.shared.audit.Auditable;
import lombok.Builder;

/**
 * One {@code audit_log} row to write, matching its columns exactly. {@code userAccountId} and
 * {@code apiClientId} are both nullable in the schema — set at most one; leave both {@code null}
 * to let {@link AuditWriter} fall back to the {@link AuditContext} bound by an {@link Auditable}
 * call, then to {@code null} (a system write).
 *
 * <p>Most writes start from {@link #performedBy(AccessSession)}, which fills in the actor:</p>
 *
 * <pre>{@code
 * AuditEntry.performedBy(actor).action(AuditAction.MERCHANT_UPDATED).aboutMerchant(merchantId)
 *         .newValues(changes).build();
 * }</pre>
 */
@Builder
public record AuditEntry(
        AuditAction action,
        String entityType,
        Long entityId,
        Long userAccountId,
        Long apiClientId,
        Long organisationId,
        Long productId,
        String channel,
        Object oldValues,
        Object newValues) {

    /** A builder with the acting user or API client already set from the signed-in session. */
    public static AuditEntryBuilder performedBy(final AccessSession actor) {
        return builder().userAccountId(actor.userAccountIdOrNull()).apiClientId(actor.apiClientIdOrNull());
    }

    /** Lombok generates the rest of this builder. */
    public static class AuditEntryBuilder {

        /** The row is about a merchant: sets the entity type, entity id and organisation id together. */
        public AuditEntryBuilder aboutMerchant(final long merchantId) {
            return entityType(AuditEntityType.ORGANISATION).entityId(merchantId).organisationId(merchantId);
        }
    }
}
