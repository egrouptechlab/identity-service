package com.egroup.creawmerl.platform.enrolment.mapper;

import com.egroup.creawmerl.platform.enrolment.dto.FieldSubmissionResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.RecordedByDto;
import com.egroup.creawmerl.platform.enrolment.dto.StageEventResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.SubmissionNamesDto;
import com.egroup.creawmerl.platform.enrolment.model.Enrollment;
import com.egroup.creawmerl.platform.enrolment.model.ParticipantStageEvent;
import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.model.StageEventStatus;
import com.egroup.creawmerl.platform.enrolment.model.StageEventType;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;

import static com.egroup.creawmerl.shared.util.MapUtils.getOrNull;

/** Builds stage event rows and converts them to the field app's {@code StageEvent} and the portal's field submissions. */
@Component
public class ParticipantStageEventMapper {

    /** The portal's {@code reviewStatus} label for each review status. */
    private static final Map<StageEventStatus, String> REVIEW_LABELS = Map.of(
            StageEventStatus.RECORDED, "Pending review",
            StageEventStatus.VERIFIED, "Approved",
            StageEventStatus.DISPUTED, "Flagged");

    /** A new, {@code RECORDED} event; {@code stageDefinitionId} is {@code null} for a path. */
    public ParticipantStageEvent toNewEvent(final int enrollmentId, final StageEventType type, final Integer stageDefinitionId,
                                            final SourceChannel channel, final Instant occurredAt, final int recordedBy) {
        ParticipantStageEvent event = new ParticipantStageEvent();
        event.setEnrollmentId(enrollmentId);
        event.setEventType(type);
        event.setStageDefinitionId(stageDefinitionId);
        event.setSourceChannel(channel);
        event.setEventDate(occurredAt);
        event.setRecordedBy(recordedBy);
        return event;
    }

    /** The field app's {@code StageEvent}; {@code stageCode} is {@code null} for a path. */
    public StageEventResponseDto toDto(final ParticipantStageEvent event, final String stageCode, final RecordedByDto recordedBy) {
        return StageEventResponseDto.builder()
                .id(event.getId())
                .clientId(event.getLocalRef())
                .type(event.getEventType())
                .stageCode(stageCode)
                .pathCode(event.getServicePathCode())
                .outcomeCode(event.getOutcomeCode())
                .notes(event.getNotes())
                .occurredAt(event.getEventDate())
                .recordedBy(recordedBy)
                .status(event.getStageEventStatus())
                .build();
    }

    /** A field submission with the names it shows. */
    public FieldSubmissionResponseDto toFieldSubmissionDto(final ParticipantStageEvent event, final Enrollment enrollment,
                                                           final SubmissionNamesDto names) {
        return FieldSubmissionResponseDto.builder()
                .id(event.getId())
                .createdAt(event.getCreatedAt())
                .enrollmentId(enrollment.getId())
                .pillarId(enrollment.getPillarId())
                .pillarName(getOrNull(names.pillarNames(), enrollment.getPillarId()))
                .entryCategory(enrollment.getEntryCategory())
                .participantId(enrollment.getParticipantId())
                .participantName(getOrNull(names.participantNames(), enrollment.getParticipantId()))
                .organisationId(enrollment.getOrganisationId())
                .organisationName(getOrNull(names.organisationNames(), enrollment.getOrganisationId()))
                .eventType(event.getEventType())
                .stageDefinitionId(event.getStageDefinitionId())
                .stageName(getOrNull(names.stageNames(), event.getStageDefinitionId()))
                .servicePathCode(event.getServicePathCode())
                .outcomeCode(event.getOutcomeCode())
                .notes(event.getNotes())
                .eventDate(event.getEventDate())
                .sourceChannel(event.getSourceChannel())
                .localRef(event.getLocalRef())
                .stageEventStatus(event.getStageEventStatus())
                .reviewStatus(REVIEW_LABELS.get(event.getStageEventStatus()))
                .recordedBy(event.getRecordedBy() == null ? null : new RecordedByDto(event.getRecordedBy(), getOrNull(names.userNames(), event.getRecordedBy())))
                .build();
    }
}
