package com.egroup.creawmerl.platform.enrolment.dto;

import com.egroup.creawmerl.platform.documents.dto.RequiredDocumentResponseDto;
import com.egroup.creawmerl.platform.enrolment.model.EnrollmentStatus;
import com.egroup.creawmerl.platform.participants.dto.ParticipantSummaryDto;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * One enrolment as the field app reads it ({@code Enrolment}, mobile contract, Enrolments): its stage and the
 * stages skipped or closed, the form answers, the required documents, and the pillar module's parts
 * (service paths, graduation and progress).
 */
@Getter
@Builder
public class EnrollmentResponseDto {

    private final Integer id;
    private final ParticipantSummaryDto participant;
    private final Integer pillarId;
    private final EnrollmentStatus status;
    private final String stageCode;
    private final Instant enrolledAt;
    private final Instant lastActivityAt;
    private final List<String> skippedStageCodes;
    private final List<String> closedStageCodes;
    private final List<String> servicePaths;
    private final GraduationDto graduation;
    private final Map<String, Object> answers;
    private final List<ProgressDto> progress;
    private final List<RequiredDocumentResponseDto> documents;
}
