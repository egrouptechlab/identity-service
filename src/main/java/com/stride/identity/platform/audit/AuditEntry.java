package com.stride.identity.platform.audit;

import com.stride.identity.platform.security.AccessSession;
import lombok.Builder;
import lombok.Value;

/**
 * One {@code audit_log} row to write, matching its columns. {@code userAccountId} and
 * {@code apiClientId} are both nullable in the schema: set at most one, or neither for a system
 * write. Most writes start from {@link #performedBy(AccessSession)}, which sets the actor:
 *
 * <pre>{@code
 * AuditEntry.performedBy(actor).action(AuditAction.MERCHANT_UPDATED).aboutMerchant(merchantId)
 *         .newValues(changes).build();
 * }</pre>
 *
 * <p>Old and new values are stored as given, so they must never hold a secret, hash or password.</p>
 */
@Value
@Builder
public class AuditEntry {
    AuditAction action;
    String entityType;
    Long entityId;
    Long userAccountId;
    Long apiClientId;
    Long organisationId;
    Long productId;
    String channel;
    Object oldValues;
    Object newValues;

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
