package com.egroup.creawmerl.pillars.vawg.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Someone present at a mediation sitting ({@code vawg_mediation_sessions.parties_present}), served as {@code MEDIATION_PARTY}. */
@Getter
@RequiredArgsConstructor
public enum MediationParty {
    SURVIVOR("Survivor"),
    RESPONDENT("Respondent"),
    FAMILY_MEMBERS("Family members"),
    LOCAL_ADMINISTRATION("Local administration"),
    RELIGIOUS_LEADER("Religious leader"),
    WITNESS("Witness");

    /** The name shown in {@code /references}. */
    private final String label;
}
