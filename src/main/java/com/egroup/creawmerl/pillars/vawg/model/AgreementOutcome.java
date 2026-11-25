package com.egroup.creawmerl.pillars.vawg.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * What a mediation sitting agreed ({@code vawg_mediation_sessions.agreement_outcome}), from the app's form;
 * served as {@code MEDIATION_OUTCOME}. It never closes the mediation.
 */
@Getter
@RequiredArgsConstructor
public enum AgreementOutcome {
    /** Needs the agreement's terms. */
    AGREEMENT_REACHED("Agreement reached", true),
    /** Needs the agreement's terms. */
    PARTIAL_AGREEMENT("Partial agreement", true),
    NO_AGREEMENT("No agreement", false),
    REFERRED_FOR_LEGAL_ACTION("Referred for legal action", false);

    /** The name shown in {@code /references}. */
    private final String label;
    /** Whether the sitting must record the terms agreed. */
    private final boolean needsTerms;
}
