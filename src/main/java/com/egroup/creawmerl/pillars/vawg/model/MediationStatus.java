package com.egroup.creawmerl.pillars.vawg.model;

/** Where a mediation stands, derived for reading and filtering: {@code OPEN}, or the outcome it closed with. */
public enum MediationStatus {
    OPEN,
    RESOLVED,
    UNRESOLVED,
    ESCALATED,
    WITHDRAWN;

    public static MediationStatus of(final MediationCase mediationCase) {
        return mediationCase.isOpen() ? OPEN : valueOf(mediationCase.getOutcome().name());
    }

    /** The outcome a closed status stands for; {@code null} for {@code OPEN}. */
    public MediationCaseOutcome toOutcome() {
        return this == OPEN ? null : MediationCaseOutcome.valueOf(name());
    }
}
