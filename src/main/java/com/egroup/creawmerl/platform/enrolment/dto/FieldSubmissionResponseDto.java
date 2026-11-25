package com.egroup.creawmerl.platform.enrolment.dto;

import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.model.StageEventStatus;
import com.egroup.creawmerl.platform.enrolment.model.StageEventType;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * A stage event captured in the field app, as the portal reviews it ({@code /field-submissions}): the event,
 * its enrolment's pillar and entry category, who it is about, the stage's name, and {@code reviewStatus}
 * ({@code Pending review}, {@code Approved} or {@code Flagged}).
 */
@Getter
@Builder
public class FieldSubmissionResponseDto {

    private final Integer id;
    private final Instant createdAt;
    private final Integer enrollmentId;
    private final Integer pillarId;
    private final String pillarName;
    private final String entryCategory;
    private final Integer participantId;
    private final String participantName;
    private final Integer organisationId;
    private final String organisationName;
    private final StageEventType eventType;
    private final Integer stageDefinitionId;
    private final String stageName;
    private final String servicePathCode;
    private final String outcomeCode;
    private final String notes;
    private final Instant eventDate;
    private final SourceChannel sourceChannel;
    private final String localRef;
    private final StageEventStatus stageEventStatus;
    private final String reviewStatus;
    private final RecordedByDto recordedBy;
}
