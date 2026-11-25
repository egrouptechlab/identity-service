package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.enrolment.dto.EnrollmentStagesDto;
import com.egroup.creawmerl.platform.enrolment.model.ParticipantStageEvent;
import com.egroup.creawmerl.platform.enrolment.model.StageEventType;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Where an enrolment stands in its pillar's pipeline, worked out from the stages, the current stage and
 * the events (mobile contract, Enrolments): a stage is skipped when its latest {@code SKIP}/{@code UNDO_SKIP}
 * is a {@code SKIP}, and closed once it has a {@code CLOSE_STAGE}. With no current stage, an enrolment that
 * has events is past the last stage, and one without has not started.
 */
final class StageProgress {

    private final List<StageResponseDto> stages;
    private final StageResponseDto currentStage;
    private final boolean finished;
    private final Set<String> skippedCodes = new HashSet<>();
    private final Set<String> closedCodes = new HashSet<>();

    /** {@code stages} in step order; {@code events} oldest first. */
    StageProgress(final List<StageResponseDto> stages, final Integer currentStageId, final List<ParticipantStageEvent> events) {
        this.stages = stages;
        Map<Integer, StageResponseDto> byId = stages.stream().collect(Collectors.toMap(StageResponseDto::id, Function.identity()));
        this.currentStage = currentStageId == null ? null : byId.get(currentStageId);
        this.finished = currentStageId == null && !events.isEmpty();
        events.forEach(event -> applyEvent(event, byId.get(event.getStageDefinitionId())));
    }

    private void applyEvent(final ParticipantStageEvent event, final StageResponseDto stage) {
        if (stage == null) return;
        if (event.getEventType() == StageEventType.SKIP) skippedCodes.add(stage.code());
        if (event.getEventType() == StageEventType.UNDO_SKIP) skippedCodes.remove(stage.code());
        if (event.getEventType() == StageEventType.CLOSE_STAGE) closedCodes.add(stage.code());
    }

    Optional<StageResponseDto> findStage(final String code) {
        return stages.stream().filter(stage -> stage.code().equals(code)).findFirst();
    }

    /** The step reached: 0 before the first stage, past every step once finished. */
    int currentStep() {
        if (currentStage != null) return currentStage.stepNo();
        return finished ? Integer.MAX_VALUE : 0;
    }

    boolean isCurrent(final StageResponseDto stage) {
        return currentStage != null && currentStage.id().equals(stage.id());
    }

    /** Whether the enrolment has moved past the stage. */
    boolean isPassed(final StageResponseDto stage) {
        return stage.stepNo() < currentStep();
    }

    boolean isSkipped(final StageResponseDto stage) {
        return skippedCodes.contains(stage.code());
    }

    boolean isClosed(final StageResponseDto stage) {
        return closedCodes.contains(stage.code());
    }

    /** The first stage after step {@code stepNo} that isn't skipped; empty after the last stage. */
    Optional<StageResponseDto> findNextAfter(final int stepNo) {
        return stages.stream().filter(stage -> stage.stepNo() > stepNo && !isSkipped(stage)).findFirst();
    }

    /** The current stage's code; {@code null} before the first stage and once past the last. */
    String stageCode() {
        return currentStage == null ? null : currentStage.code();
    }

    /** The current stage and the skipped and closed stages, for the responses. */
    EnrollmentStagesDto toStagesDto() {
        return new EnrollmentStagesDto(stageCode(), skippedStageCodes(), closedStageCodes());
    }

    /** The skipped stages' codes, in step order. */
    private List<String> skippedStageCodes() {
        return inStepOrder(skippedCodes);
    }

    /** The closed stages' codes, in step order. */
    private List<String> closedStageCodes() {
        return inStepOrder(closedCodes);
    }

    private List<String> inStepOrder(final Set<String> codes) {
        return stages.stream().map(StageResponseDto::code).filter(codes::contains).toList();
    }
}
