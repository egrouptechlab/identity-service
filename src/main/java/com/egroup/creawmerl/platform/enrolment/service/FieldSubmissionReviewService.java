package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.enrolment.dto.FieldSubmissionResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.ReviewFieldSubmissionDto;
import com.egroup.creawmerl.platform.enrolment.model.ParticipantStageEvent;
import com.egroup.creawmerl.platform.enrolment.model.StageEventStatus;
import com.egroup.creawmerl.platform.enrolment.repository.ParticipantStageEventRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/**
 * The portal's review of a field submission: a {@code RECORDED} event is marked {@code VERIFIED} (approved)
 * or {@code DISPUTED} (flagged). Needs {@code FIELD_SUBMISSION_REVIEW} on the event's pillar.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FieldSubmissionReviewService {

    private final ParticipantStageEventRepository eventRepository;
    private final EnrollmentAccess access;
    private final FieldSubmissionQueryService queryService;

    /** Sets the review status; needs {@code FIELD_SUBMISSION_REVIEW} for the event's pillar (404 elsewhere) and someone other than whoever recorded it (403), 422 for {@code RECORDED} or an event already reviewed. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public FieldSubmissionResponseDto reviewFieldSubmission(final int eventId, final ReviewFieldSubmissionDto dto) {
        ParticipantStageEvent event = queryService.findFieldSubmission(eventId);
        access.require(PermissionCode.FIELD_SUBMISSION_REVIEW, queryService.findEnrollment(event).getPillarId());
        if (Objects.equals(event.getRecordedBy(), CurrentUser.requireId())) {
            throw new ForbiddenException("You can't review a submission you recorded.");
        }
        if (dto.stageEventStatus() == StageEventStatus.RECORDED) {
            throw ValidationException.field("stageEventStatus", "Use VERIFIED or DISPUTED.");
        }
        if (event.getStageEventStatus() != StageEventStatus.RECORDED) {
            throw ValidationException.field("stageEventStatus", "This submission has already been reviewed.");
        }
        event.setStageEventStatus(dto.stageEventStatus());
        eventRepository.saveAndFlush(event);
        log.info("[FIELD_SUBMISSION][Review] field submission reviewed: eventId={}, enrollmentId={}, stageEventStatus={}", eventId, event.getEnrollmentId(), event.getStageEventStatus());
        return queryService.toResponseDto(event);
    }
}
