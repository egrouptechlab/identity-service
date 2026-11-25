package com.egroup.creawmerl.pillars.vawg.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Where a new case of a {@link CaseType} usually goes first. */
@Getter
@RequiredArgsConstructor
public enum DefaultRoute {
    /** Mediation or another alternative dispute resolution first; a legal case if it fails. */
    MEDIATION_ADR_FIRST("Mediation / ADR first"),
    /** Counselling first. */
    COUNSELLING("Counselling");

    /** The name shown in {@code /references}. */
    private final String label;
}
