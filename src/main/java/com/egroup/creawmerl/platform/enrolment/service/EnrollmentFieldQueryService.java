package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.enrolment.dto.CaseloadFiltersDto;
import com.egroup.creawmerl.platform.enrolment.dto.EnrollmentResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.EnrollmentSummaryDto;
import com.egroup.creawmerl.platform.enrolment.dto.PillarPartsDto;
import com.egroup.creawmerl.platform.enrolment.dto.RecordedByDto;
import com.egroup.creawmerl.platform.enrolment.dto.StageEventResponseDto;
import com.egroup.creawmerl.platform.enrolment.mapper.EnrollmentMapper;
import com.egroup.creawmerl.platform.enrolment.mapper.ParticipantStageEventMapper;
import com.egroup.creawmerl.platform.enrolment.model.Enrollment;
import com.egroup.creawmerl.platform.enrolment.model.ParticipantStageEvent;
import com.egroup.creawmerl.platform.enrolment.repository.EnrollmentRepository;
import com.egroup.creawmerl.platform.enrolment.repository.ParticipantStageEventRepository;
import com.egroup.creawmerl.platform.participants.dto.ParticipantSummaryDto;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.participants.service.participant.ParticipantFieldService;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import com.egroup.creawmerl.platform.pipeline.service.PipelineService;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.egroup.creawmerl.shared.util.MapUtils.getOrNull;

/**
 * The field app's enrolment reads (mobile contract, Enrolments): one enrolment, a pillar's caseload and an
 * enrolment's stage events. Global {@code READ} applies across pillars.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EnrollmentFieldQueryService {

    /** Stands in for "nobody" in an {@code in} list, which can't be empty; ids are positive. */
    private static final Set<Integer> NO_IDS = Set.of(0);

    private final EnrollmentRepository enrollmentRepository;
    private final ParticipantStageEventRepository eventRepository;
    private final StageEngine stageEngine;
    private final PillarEnrollmentExtensions extensions;
    private final EnrollmentAccess access;
    private final ParticipantFieldService participantFieldService;
    private final ParticipantDirectoryService participantDirectory;
    private final PipelineService pipelineService;
    private final DocumentQueryService documentQueryService;
    private final UserDirectoryService userDirectoryService;
    private final EnrollmentMapper enrollmentMapper;
    private final ParticipantStageEventMapper eventMapper;

    /** The participant's enrolment in the pillar; 404 when there is none. */
    public EnrollmentResponseDto getEnrollment(final int participantId, final String pillar) {
        int pillarId = access.requirePillar(pillar);
        return toResponseDto(findLiveEnrollment(participantId, pillarId));
    }

    /** The pillar's participant enrolments, by status and a search on the participant, most recent activity first. */
    public PaginatedResponseDto<EnrollmentSummaryDto> listCaseload(final String pillar, final CaseloadFiltersDto filters) {
        int pillarId = access.requirePillar(pillar);
        Set<Integer> matching = filters.hasSearch() ? participantDirectory.findParticipantIdsMatching(filters.getSearch()) : NO_IDS;
        Page<Enrollment> page = enrollmentRepository.findCaseload(pillarId, filters.getStatus(), !filters.hasSearch(),
                matching.isEmpty() ? NO_IDS : matching, filters.toPageable());
        Map<Integer, ParticipantSummaryDto> participants = participantFieldService.findSummaries(
                page.getContent().stream().map(Enrollment::getParticipantId).toList());
        Map<Integer, StageResponseDto> stages = findStages(page.getContent().stream().map(Enrollment::getCurrentStageId).toList());
        return PaginatedResponseDto.from(page, enrollment -> enrollmentMapper.toSummaryDto(enrollment,
                participants.get(enrollment.getParticipantId()), stageCodeOf(getOrNull(stages, enrollment.getCurrentStageId()))));
    }

    /** The enrolment's stage events, newest first. */
    public PaginatedResponseDto<StageEventResponseDto> listStageEvents(final int participantId, final String pillar, final FiltersDto filters) {
        int pillarId = access.requirePillar(pillar);
        Enrollment enrollment = findLiveEnrollment(participantId, pillarId);
        Page<ParticipantStageEvent> page = eventRepository.findByEnrollmentIdAndDeletedFalse(enrollment.getId(),
                PageRequest.of(filters.getPage() - 1, filters.getPageSize(), Sort.by(Sort.Order.desc("eventDate"), Sort.Order.desc("id"))));
        Map<Integer, StageResponseDto> stages = findStages(page.getContent().stream().map(ParticipantStageEvent::getStageDefinitionId).toList());
        Map<Integer, String> names = userDirectoryService.findFullNames(page.getContent().stream()
                .map(ParticipantStageEvent::getRecordedBy).filter(Objects::nonNull).distinct().toList());
        return PaginatedResponseDto.from(page, event -> eventMapper.toDto(event, stageCodeOf(getOrNull(stages, event.getStageDefinitionId())),
                event.getRecordedBy() == null ? null : new RecordedByDto(event.getRecordedBy(), names.get(event.getRecordedBy()))));
    }

    /** The participant's live enrolment in the pillar, or 404. */
    Enrollment findLiveEnrollment(final int participantId, final int pillarId) {
        return enrollmentRepository.findByParticipantIdAndPillarIdAndDeletedFalse(participantId, pillarId)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** The enrolment as the field app reads it; also what the field writes return. */
    EnrollmentResponseDto toResponseDto(final Enrollment enrollment) {
        ParticipantSummaryDto participant = participantFieldService.findSummaries(List.of(enrollment.getParticipantId()))
                .get(enrollment.getParticipantId());
        PillarEnrollmentExtension extension = extensions.forPillar(enrollment.getPillarId());
        PillarPartsDto pillarParts = new PillarPartsDto(extension.findOpenServicePaths(enrollment.getId()),
                extension.findGraduation(enrollment.getId()), extension.findProgress(enrollment.getId()));
        return enrollmentMapper.toResponseDto(enrollment, participant, stageEngine.loadProgress(enrollment).toStagesDto(), pillarParts,
                documentQueryService.listRequiredDocumentStatus(enrollment.getPillarId(), enrollment.getParticipantId()));
    }

    private Map<Integer, StageResponseDto> findStages(final Collection<Integer> stageIds) {
        List<Integer> ids = stageIds.stream().filter(Objects::nonNull).distinct().toList();
        return ids.isEmpty() ? Map.of() : pipelineService.findStages(ids);
    }

    private static String stageCodeOf(final StageResponseDto stage) {
        return stage == null ? null : stage.code();
    }
}
