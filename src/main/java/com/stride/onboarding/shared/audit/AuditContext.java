package com.stride.onboarding.shared.audit;

import java.util.Optional;

/**
 * The acting user, for an {@link Auditable} write made while no signed-in session exists yet
 * (foundation part 6, auth, isn't built). Bound by {@link AuditAspect} as a {@link ScopedValue}
 * for the length of the call; read by {@link AuditWriter}.
 */
public final class AuditContext {

    static final ScopedValue<AuditContext> CURRENT = ScopedValue.newInstance();

    private final Long performedByUserAccountId;

    AuditContext(final Long performedByUserAccountId) {
        this.performedByUserAccountId = performedByUserAccountId;
    }

    static Optional<AuditContext> find() {
        return CURRENT.isBound() ? Optional.of(CURRENT.get()) : Optional.empty();
    }

    Long getPerformedByUserAccountId() {
        return performedByUserAccountId;
    }
}
