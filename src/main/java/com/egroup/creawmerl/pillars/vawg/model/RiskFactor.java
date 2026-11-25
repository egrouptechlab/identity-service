package com.egroup.creawmerl.pillars.vawg.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** A danger sign found in a risk assessment ({@code vawg_risk_assessments.risk_factors}), served as {@code VAWG_RISK_FACTOR}. */
@Getter
@RequiredArgsConstructor
public enum RiskFactor {
    THREATS_TO_KILL("Threats to kill"),
    WEAPON_ACCESS("Weapon access"),
    ESCALATING_VIOLENCE("Escalating violence"),
    STRANGULATION("Strangulation"),
    LIVES_WITH_PERPETRATOR("Lives with perpetrator"),
    CHILDREN_AT_RISK("Children at risk"),
    PREGNANCY("Pregnancy"),
    STALKING("Stalking");

    /** The name shown in {@code /references}. */
    private final String label;
}
