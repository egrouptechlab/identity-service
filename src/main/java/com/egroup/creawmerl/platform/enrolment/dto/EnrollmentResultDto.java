package com.egroup.creawmerl.platform.enrolment.dto;

/** The outcome of a field write: the enrolment, and whether this request made the change (201) or replayed an earlier one (200). */
public record EnrollmentResultDto(EnrollmentResponseDto enrollment, boolean created) {
}
