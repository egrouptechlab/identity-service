package com.egroup.creawmerl.platform.enrolment.dto;

/** A live enrolment as other modules point to it (a referral's origin): who, which pillar, and the stage reached. */
public record LiveEnrollmentDto(Integer id, Integer participantId, Integer pillarId, Integer currentStageId, String entryCategory) {
}
