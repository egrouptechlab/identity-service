package com.egroup.creawmerl.platform.enrolment.repository;

import com.egroup.creawmerl.platform.enrolment.model.EnrollmentStatus;

/** The few columns of a live enrolment that pillar metrics count by. */
public record LiveEnrollmentRow(Integer id, Integer participantId, Integer organisationId,
                                EnrollmentStatus enrollmentStatus, Integer currentStageId) {
}
