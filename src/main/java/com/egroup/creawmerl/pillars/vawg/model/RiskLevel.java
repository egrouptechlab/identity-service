package com.egroup.creawmerl.pillars.vawg.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** How much danger a survivor is in ({@code vawg_risk_assessments.risk_level}), served as {@code VAWG_RISK_LEVEL}. */
@Getter
@RequiredArgsConstructor
public enum RiskLevel {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    SEVERE("Severe");

    /** The name shown in {@code /references}. */
    private final String label;
}
