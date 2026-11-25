package com.egroup.creawmerl.pillars.vawg.model;

/** What happened at a court sitting ({@code vawg_court_sessions.outcome}). */
public enum CourtSessionOutcome {
    HELD,
    /** Needs an adjournment reason. */
    ADJOURNED,
    /** Only for a {@code JUDGMENT} sitting; no new sitting can follow it. */
    JUDGMENT_DELIVERED
}
