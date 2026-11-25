package com.egroup.creawmerl.pillars.vawg.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The VAWG case types, stored by name in {@code vawg_legal_cases.case_type} and
 * {@code vawg_mediation_cases.case_type}. A new type is a new constant. A constant that rows use is
 * never removed, so old cases keep their type.
 */
@Getter
@RequiredArgsConstructor
public enum CaseType {

    CHILD_MARRIAGE("Child marriage", false, DefaultRoute.COUNSELLING),
    CUSTODY_MAINTENANCE("Custody & maintenance", false, DefaultRoute.MEDIATION_ADR_FIRST),
    DIVORCE("Divorce", false, DefaultRoute.MEDIATION_ADR_FIRST),
    FGM("FGM", true, DefaultRoute.COUNSELLING),
    IPV_ECONOMIC("IPV — economic", false, DefaultRoute.MEDIATION_ADR_FIRST),
    IPV_EMOTIONAL("IPV — emotional", false, DefaultRoute.MEDIATION_ADR_FIRST),
    IPV_PHYSICAL("IPV — physical", true, DefaultRoute.MEDIATION_ADR_FIRST),
    IPV_VERBAL("IPV — verbal", false, DefaultRoute.MEDIATION_ADR_FIRST),
    SEXUAL_VIOLENCE("Sexual violence (rape/defilement)", true, DefaultRoute.COUNSELLING);

    /** The pillar every case type belongs to, its {@code parentCode} in {@code /references}. */
    public static final String PILLAR_CODE = "VAWG";

    private final String label;
    /** Whether a case of this type needs the P3 and PRC forms. */
    private final boolean requiresP3PrcForms;
    /** Where a new case of this type usually goes first. */
    private final DefaultRoute defaultRoute;
}
