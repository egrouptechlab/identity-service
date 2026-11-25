package com.egroup.creawmerl.platform.enrolment.dto;

import com.egroup.creawmerl.platform.enrolment.model.EnrollmentStatus;
import com.egroup.creawmerl.platform.participants.dto.ParticipantSummaryDto;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/** One row of the field app's caseload ({@code EnrolmentSummary}): the enrolment's fields up to {@code lastActivityAt}. */
@Getter
@Builder
public class EnrollmentSummaryDto {

    private final Integer id;
    private final ParticipantSummaryDto participant;
    private final Integer pillarId;
    private final EnrollmentStatus status;
    private final String stageCode;
    private final Instant enrolledAt;
    private final Instant lastActivityAt;
}
