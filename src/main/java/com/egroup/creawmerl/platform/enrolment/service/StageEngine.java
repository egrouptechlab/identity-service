package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.enrolment.dto.CreateStageEventDto;
import com.egroup.creawmerl.platform.enrolment.mapper.ParticipantStageEventMapper;
import com.egroup.creawmerl.platform.enrolment.model.Enrollment;
import com.egroup.creawmerl.platform.enrolment.model.EnrollmentStatus;
import com.egroup.creawmerl.platform.enrolment.model.ParticipantStageEvent;
import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.model.StageEventType;
import com.egroup.creawmerl.platform.enrolment.repository.EnrollmentRepository;
import com.egroup.creawmerl.platform.enrolment.repository.ParticipantStageEventRepository;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.pipeline.dto.PipelineStagesResponseDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import com.egroup.creawmerl.platform.pipeline.service.PipelineService;
import com.egroup.creawmerl.shared.config.ReferenceProperties;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Moves enrolments through their pillar's pipeline, for both clients (mobile contract, Stage moves). Each
 * move writes one stage event and sets {@code last_activity_at}; the caller saves the enrolment. Record
 * modules call {@link #advanceTo} when they save a record on a stage-linked form; the field app sends the
 * other four events. The statuses the server keeps follow the stage: VAWG closes on reaching
 * {@code CASE_CLOSED}, or on running out of stages entirely.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StageEngine {

    private static final String VAWG = "VAWG";
    private static final String CASE_CLOSED = "CASE_CLOSED";
    private static final String STAGE_CLOSE_OUTCOME = "STAGE_CLOSE_OUTCOME";

    private final EnrollmentRepository enrollmentRepository;
    private final ParticipantStageEventRepository eventRepository;
    private final PipelineService pipelineService;
    private final PillarService pillarService;
    private final PillarEnrollmentExtensions extensions;
    private final ParticipantStageEventMapper eventMapper;
    private final ReferenceProperties referenceProperties;

    /**
     * Moves the enrolment to the stage when it is later than the current one, with an {@code ADVANCE} event;
     * an earlier or the current stage changes nothing. Stages skipped on the way are passed over. Runs in the
     * record's transaction. 404 for an unknown enrolment, 422 for a stage its pipeline doesn't have.
     */
    @Transactional
    public void advanceTo(final int enrollmentId, final String stageCode, final SourceChannel channel, final Instant occurredAt) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        StageProgress progress = loadProgress(enrollment);
        StageResponseDto stage = progress.findStage(stageCode).orElseThrow(() -> {
            // The record modules pass their own stage code, so its absence is a pipeline set up without it.
            log.error("[STAGE][Advance] pipeline has no stage a record module moves to: pillarId={}, stageCode={}, enrollmentId={}",
                    enrollment.getPillarId(), stageCode, enrollmentId);
            return ValidationException.field("stageCode", "This programme has no such stage.");
        });
        if (stage.stepNo() > progress.currentStep()) {
            eventRepository.save(newEvent(enrollment, StageEventType.ADVANCE, stage, channel, occurredAt));
            moveTo(enrollment, stage);
            log.info("[STAGE][Advance] enrolment advanced: enrollmentId={}, stageCode={}, stepNo={}, channel={}", enrollmentId, stageCode, stage.stepNo(), channel);
        }
        enrollment.recordActivity(occurredAt);
        enrollmentRepository.save(enrollment);
    }

    /**
     * Moves the enrolment's {@code lastActivityAt} forward to {@code occurredAt}, as every record written on it does.
     * Runs in the record's transaction. 404 for an unknown enrolment.
     */
    @Transactional
    public void recordActivity(final int enrollmentId, final Instant occurredAt) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        enrollment.recordActivity(occurredAt);
        enrollmentRepository.save(enrollment);
    }

    /** Puts a new, unsaved enrolment on step 1 of its pillar's pipeline; a pillar without one has no stage. */
    void placeOnFirstStage(final Enrollment enrollment) {
        listStages(enrollment.getPillarId()).stream().findFirst().ifPresent(stage -> moveTo(enrollment, stage));
    }

    /** Records reaching step 1 for a newly saved enrolment, with the app's {@code clientId} when it came from the app. */
    void recordFirstAdvance(final Enrollment enrollment, final SourceChannel channel, final String localRef) {
        if (enrollment.getCurrentStageId() == null) return;
        ParticipantStageEvent event = eventMapper.toNewEvent(enrollment.getId(), StageEventType.ADVANCE, enrollment.getCurrentStageId(),
                channel, enrollment.getEnrolledAt(), CurrentUser.requireId());
        event.setLocalRef(localRef);
        eventRepository.save(event);
    }

    /** Applies one of the field app's events (never {@code ADVANCE}) and records it; 422 as the contract's table says. */
    ParticipantStageEvent applyFieldEvent(final Enrollment enrollment, final CreateStageEventDto dto) {
        StageProgress progress = loadProgress(enrollment);
        ParticipantStageEvent event = switch (dto.getType()) {
            case SKIP -> skip(enrollment, progress, dto);
            case UNDO_SKIP -> undoSkip(enrollment, progress, dto);
            case ADD_PATH -> addPath(enrollment, dto);
            case CLOSE_STAGE -> closeStage(enrollment, progress, dto);
            case ADVANCE -> throw ValidationException.field("type", "Use SKIP, UNDO_SKIP, ADD_PATH or CLOSE_STAGE.");
        };
        event.setLocalRef(dto.getClientId().toString());
        event.setNotes(dto.getNotes());
        enrollment.recordActivity(dto.getOccurredAt());
        return eventRepository.save(event);
    }

    /** The enrolment's stages and events, from which skipped and closed stages are worked out. */
    StageProgress loadProgress(final Enrollment enrollment) {
        return new StageProgress(listStages(enrollment.getPillarId()), enrollment.getCurrentStageId(),
                eventRepository.findByEnrollmentIdAndDeletedFalseOrderByEventDateAscIdAsc(enrollment.getId()));
    }

    /** A skipped current stage moves the enrolment on to the next stage that isn't skipped. */
    private ParticipantStageEvent skip(final Enrollment enrollment, final StageProgress progress, final CreateStageEventDto dto) {
        StageResponseDto stage = requireStage(progress, dto.getStageCode());
        if (!stage.optional()) {
            throw new ValidationException(ErrorCode.STAGE_NOT_SKIPPABLE, "This stage can't be skipped.", List.of());
        }
        if (progress.isSkipped(stage) || progress.isPassed(stage)) {
            throw ValidationException.field("stageCode", "This stage is already skipped or done.");
        }
        ParticipantStageEvent event = newEvent(enrollment, StageEventType.SKIP, stage, SourceChannel.MOBILE, dto.getOccurredAt());
        if (progress.isCurrent(stage)) {
            moveTo(enrollment, progress.findNextAfter(stage.stepNo()).orElse(null));
        }
        return event;
    }

    /** A stage skipped before the current one becomes current again. */
    private ParticipantStageEvent undoSkip(final Enrollment enrollment, final StageProgress progress, final CreateStageEventDto dto) {
        StageResponseDto stage = requireStage(progress, dto.getStageCode());
        if (!progress.isSkipped(stage)) {
            throw ValidationException.field("stageCode", "This stage isn't skipped.");
        }
        if (progress.isPassed(stage)) {
            moveTo(enrollment, stage);
        }
        return newEvent(enrollment, StageEventType.UNDO_SKIP, stage, SourceChannel.MOBILE, dto.getOccurredAt());
    }

    /** Opens a service path through the pillar's module; a pillar without paths refuses it. */
    private ParticipantStageEvent addPath(final Enrollment enrollment, final CreateStageEventDto dto) {
        if (dto.getPathCode() == null || dto.getPathCode().isBlank()) {
            throw ValidationException.field("pathCode", UserMessages.REQUIRED);
        }
        extensions.forPillar(enrollment.getPillarId()).addServicePath(enrollment.getId(), dto.getPathCode(), dto.getOccurredAt());
        ParticipantStageEvent event = newEvent(enrollment, StageEventType.ADD_PATH, null, SourceChannel.MOBILE, dto.getOccurredAt());
        event.setServicePathCode(dto.getPathCode());
        return event;
    }

    /** Closes a stage with its outcome, tells the pillar's module, and moves on when it was the current stage. */
    private ParticipantStageEvent closeStage(final Enrollment enrollment, final StageProgress progress, final CreateStageEventDto dto) {
        StageResponseDto stage = requireStage(progress, dto.getStageCode());
        requireOutcome(dto.getOutcomeCode());
        if (progress.isClosed(stage)) {
            throw ValidationException.field("stageCode", "This stage is already closed.");
        }
        extensions.forPillar(enrollment.getPillarId()).onStageClosed(enrollment.getId(), stage.code(), dto.getOutcomeCode(), dto.getOccurredAt());
        ParticipantStageEvent event = newEvent(enrollment, StageEventType.CLOSE_STAGE, stage, SourceChannel.MOBILE, dto.getOccurredAt());
        event.setOutcomeCode(dto.getOutcomeCode());
        if (progress.isCurrent(stage)) {
            moveTo(enrollment, progress.findNextAfter(stage.stepNo()).orElse(null));
        }
        return event;
    }

    /** Sets the current stage ({@code null} once past the last) and the status that follows from it. */
    private void moveTo(final Enrollment enrollment, final StageResponseDto stage) {
        enrollment.setCurrentStageId(stage == null ? null : stage.id());
        if (closesVawgEnrolment(enrollment, stage)) {
            enrollment.setEnrollmentStatus(EnrollmentStatus.CLOSED);
        }
    }

    /** VAWG closes on reaching a stage named CASE_CLOSED, or on running out of stages entirely. */
    private boolean closesVawgEnrolment(final Enrollment enrollment, final StageResponseDto stage) {
        if (!VAWG.equals(pillarService.findCodesById().get(enrollment.getPillarId()))) {
            return false;
        }
        return stage == null || CASE_CLOSED.equals(stage.code());
    }

    /** 422 when blank, or not an active STAGE_CLOSE_OUTCOME option. */
    private void requireOutcome(final String outcomeCode) {
        if (outcomeCode == null || outcomeCode.isBlank()) {
            throw ValidationException.field("outcomeCode", UserMessages.REQUIRED);
        }
        boolean valid = referenceProperties.lists().getOrDefault(STAGE_CLOSE_OUTCOME, List.of()).stream()
                .anyMatch(item -> item.active() && item.code().equals(outcomeCode));
        if (!valid) {
            throw ValidationException.field("outcomeCode", "Choose an active option from " + STAGE_CLOSE_OUTCOME + ".");
        }
    }

    private static StageResponseDto requireStage(final StageProgress progress, final String stageCode) {
        if (stageCode == null || stageCode.isBlank()) {
            throw ValidationException.field("stageCode", UserMessages.REQUIRED);
        }
        return progress.findStage(stageCode).orElseThrow(() -> ValidationException.field("stageCode", "This programme has no such stage."));
    }

    /** The active stages of the pillar's pipeline in step order; empty for a pillar without one. */
    private List<StageResponseDto> listStages(final int pillarId) {
        return pipelineService.findActivePipeline(pillarId).map(PipelineStagesResponseDto::stages).orElse(List.of());
    }

    /** A new event about {@code stage} ({@code null} for a path), recorded by the signed-in user. */
    private ParticipantStageEvent newEvent(final Enrollment enrollment, final StageEventType type, final StageResponseDto stage,
                                           final SourceChannel channel, final Instant occurredAt) {
        return eventMapper.toNewEvent(enrollment.getId(), type, stage == null ? null : stage.id(), channel, occurredAt,
                CurrentUser.requireId());
    }
}
