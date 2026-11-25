package com.egroup.creawmerl.pillars.vawg.model;

/**
 * Where a legal case stands in court ({@code vawg_legal_cases.court_status}). The server keeps it from the
 * latest court sitting; clients only set {@code POLICE_INVESTIGATION} on opening, and closing sets {@code CLOSED}.
 */
public enum CourtStatus {
    POLICE_INVESTIGATION,
    /** Older cases only. */
    MEDIATION,
    PLEA_TAKEN,
    MENTION,
    IN_HEARING,
    JUDGMENT_DELIVERED,
    CLOSED
}
