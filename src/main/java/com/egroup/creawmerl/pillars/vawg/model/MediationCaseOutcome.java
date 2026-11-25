package com.egroup.creawmerl.pillars.vawg.model;

/**
 * How a mediation ended ({@code vawg_mediation_cases.outcome}, and a legal case's {@code mediation_outcome});
 * an open mediation has none.
 */
public enum MediationCaseOutcome {
    /** Needs the agreement's terms. */
    RESOLVED,
    UNRESOLVED,
    /** Set only by opening a legal case from the mediation, never by closing it. */
    ESCALATED,
    WITHDRAWN
}
