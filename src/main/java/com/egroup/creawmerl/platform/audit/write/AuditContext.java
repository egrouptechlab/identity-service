package com.egroup.creawmerl.platform.audit.write;

import lombok.Getter;

import java.util.Optional;

/**
 * What an {@link Auditable} call adds to the audit rows its writes produce: the request body and
 * the acting user when nobody is signed in. Bound by {@link AuditAspect} as a {@link ScopedValue}
 * for the length of the call (transaction commit included), and read by {@link AuditWriter}.
 * Writes outside an {@code @Auditable} call are still audited, just without a payload.
 */
@Getter
public class AuditContext {

    static final ScopedValue<AuditContext> CURRENT = ScopedValue.newInstance();

    private final Object inputPayload;
    private final Integer performedBy;
    /** An operation name that replaces the route template as {@code endpoint} ({@code ussd/session-rating}), or {@code null}. */
    private final String endpoint;

    AuditContext(final Object inputPayload, final Integer performedBy, final String endpoint) {
        this.inputPayload = inputPayload;
        this.performedBy = performedBy;
        this.endpoint = endpoint;
    }

    /** The context of the {@code @Auditable} call in progress, if any. */
    static Optional<AuditContext> find() {
        return CURRENT.isBound() ? Optional.of(CURRENT.get()) : Optional.empty();
    }
}
