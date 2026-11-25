package com.egroup.creawmerl.platform.participants.dto;

/** Organisation details exposed to the WRO assessment module without leaking the JPA entity. */
public record OrganisationAssessmentDto(int id, String name, String dueDiligenceStatus) {

    public static final String DUE_DILIGENCE_IN_PROGRESS = "IN_PROGRESS";
    public static final String DUE_DILIGENCE_PASSED = "PASSED";
}
