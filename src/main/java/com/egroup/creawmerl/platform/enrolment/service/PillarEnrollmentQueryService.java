package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentFiltersDto;
import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentPageResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentResponseDto;
import com.egroup.creawmerl.platform.enrolment.mapper.EnrollmentMapper;
import com.egroup.creawmerl.platform.enrolment.model.Enrollment;
import com.egroup.creawmerl.platform.enrolment.model.EnrollmentStatus;
import com.egroup.creawmerl.platform.enrolment.model.ParticipantStageEvent;
import com.egroup.creawmerl.platform.enrolment.repository.EnrollmentRepository;
import com.egroup.creawmerl.platform.enrolment.repository.ParticipantStageEventRepository;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.pipeline.dto.PipelineStagesResponseDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import com.egroup.creawmerl.platform.pipeline.service.PipelineService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.egroup.creawmerl.shared.util.CollectionUtils.distinctNonNullValues;
import static com.egroup.creawmerl.shared.util.MapUtils.getOrNull;

/**
 * A pillar's enrolment register on the portal ({@code /pillars/:pillar/enrolments}): the list and one row,
 * with who is enrolled and the current stage. Global {@code READ} applies across pillars; the pillar
 * path selects a domain register, not an authorization scope.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PillarEnrollmentQueryService {

    /** Stands in for "nobody" in an {@code in} list, which can't be empty; ids are positive. */
    private static final Set<Integer> NO_IDS = Set.of(0);

    private final EnrollmentRepository enrollmentRepository;
    private final ParticipantStageEventRepository eventRepository;
    private final EnrollmentAccess access;
    private final ParticipantDirectoryService participantDirectory;
    private final PipelineService pipelineService;
    private final PillarEnrollmentExtensions extensions;
    private final EnrollmentMapper enrollmentMapper;

    /**
     * The pillar's enrolments that aren't deleted, by record {@code status}, a search on who is enrolled,
     * {@code enrollmentStatus}, {@code currentStageCode} and {@code latestRiskLevel} (VAWG only), sorted as
     * asked or by id, with the requested {@code facet}'s counts when one was asked for.
     */
    public PillarEnrollmentPageResponseDto listEnrollments(final String pillar, final PillarEnrollmentFiltersDto filters) {
        int pillarId = access.requirePillar(pillar);
        PillarEnrollmentExtension extension = extensions.forPillar(pillarId);
        boolean anyone = filters.getSearch() == null;
        Set<Integer> participantIds = anyone ? NO_IDS : orNobody(participantDirectory.findParticipantIdsMatching(filters.getSearch()));
        Set<Integer> organisationIds = anyone ? NO_IDS : orNobody(participantDirectory.findOrganisationIdsMatching(filters.getSearch()));
        Integer currentStageId = resolveStageId(pillarId, filters.getCurrentStageCode());
        Set<String> riskLevels = filters.riskLevels();
        boolean anyRisk = riskLevels == null;
        Set<Integer> riskEnrollmentIds = anyRisk ? NO_IDS : orNobody(extension.findEnrollmentIdsWithRiskLevel(riskLevels));

        Page<Enrollment> page = enrollmentRepository.findRegister(pillarId, filters.getStatus(), anyone, participantIds, organisationIds,
                filters.getEnrollmentStatus(), currentStageId, anyRisk, riskEnrollmentIds, filters.toPageable());
        Map<Integer, PillarEnrollmentResponseDto> rows = toPillarResponseDtos(page.getContent());
        Map<String, Map<String, Long>> facets = findFacets(filters, pillarId, anyone, participantIds, organisationIds, anyRisk, riskEnrollmentIds, currentStageId);

        return PillarEnrollmentPageResponseDto.builder()
                .items(page.getContent().stream().map(enrollment -> rows.get(enrollment.getId())).toList())
                .page(page.getNumber() + 1)
                .pageSize(page.getSize())
                .totalItems(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .facets(facets)
                .build();
    }

    /** One enrolment of the pillar; 404 when missing, deleted or in another pillar. */
    public PillarEnrollmentResponseDto getEnrollment(final String pillar, final int enrollmentId) {
        int pillarId = access.requirePillar(pillar);
        return toPillarResponseDto(findInPillar(enrollmentId, pillarId));
    }

    /** The pillar's enrolment that isn't deleted, or 404. */
    Enrollment findInPillar(final int enrollmentId, final int pillarId) {
        return enrollmentRepository.findById(enrollmentId)
                .filter(found -> !found.isDeleted() && found.getPillarId() == pillarId)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** One register row; also what the register's writes return. */
    PillarEnrollmentResponseDto toPillarResponseDto(final Enrollment enrollment) {
        return toPillarResponseDtos(List.of(enrollment)).get(enrollment.getId());
    }

    /** The rows by id, with their names, current stages and the dates those stages were reached, looked up once for the page. */
    private Map<Integer, PillarEnrollmentResponseDto> toPillarResponseDtos(final List<Enrollment> enrollments) {
        Map<Integer, String> participantNames = participantDirectory.findParticipantNames(distinctNonNullValues(enrollments, Enrollment::getParticipantId));
        Map<Integer, String> participantCreawIds = participantDirectory.findParticipantCreawIds(distinctNonNullValues(enrollments, Enrollment::getParticipantId));
        Map<Integer, String> organisationNames = participantDirectory.findOrganisationNames(distinctNonNullValues(enrollments, Enrollment::getOrganisationId));
        List<Integer> stageIds = distinctNonNullValues(enrollments, Enrollment::getCurrentStageId);
        Map<Integer, StageResponseDto> stages = stageIds.isEmpty() ? Map.of() : pipelineService.findStages(stageIds);
        Map<Integer, Instant> stageDates = findCurrentStageDates(enrollments);
        Map<Integer, Map<String, Object>> pillarFields = findPillarFields(enrollments);

        Map<Integer, PillarEnrollmentResponseDto> rows = new HashMap<>();
        for (Enrollment enrollment : enrollments) {
            rows.put(enrollment.getId(), enrollmentMapper.toPillarResponseDto(enrollment, getOrNull(participantNames, enrollment.getParticipantId()),
                    getOrNull(participantCreawIds, enrollment.getParticipantId()), getOrNull(organisationNames, enrollment.getOrganisationId()),
                    getOrNull(stages, enrollment.getCurrentStageId()), stageDates.get(enrollment.getId()), pillarFields.get(enrollment.getId())));
        }
        return rows;
    }

    /** The stage id a {@code currentStageCode} names in the pillar's active pipeline; {@code null} unset, 422 for an unknown code. */
    private Integer resolveStageId(final int pillarId, final String currentStageCode) {
        if (currentStageCode == null || currentStageCode.isBlank()) return null;
        return pipelineService.findActivePipeline(pillarId)
                .flatMap(pipeline -> pipelineService.findStageByCode(pipeline.pipelineId(), currentStageCode))
                .map(StageResponseDto::id)
                .orElseThrow(() -> ValidationException.field("currentStageCode", "This programme has no such stage."));
    }

    /** The requested facet's counts, over the same filters as the list minus the faceted dimension itself; {@code null} when none was asked for. */
    private Map<String, Map<String, Long>> findFacets(final PillarEnrollmentFiltersDto filters, final int pillarId, final boolean anyone,
                                                       final Set<Integer> participantIds, final Set<Integer> organisationIds, final boolean anyRisk,
                                                       final Set<Integer> riskEnrollmentIds, final Integer currentStageId) {
        String facet = filters.getFacet();
        if (facet == null || facet.isBlank()) return null;
        String trimmed = facet.trim();
        if (PillarEnrollmentFiltersDto.ENROLLMENT_STATUS_FACET.equals(trimmed)) {
            return Map.of(trimmed, countByEnrollmentStatus(filters, pillarId, anyone, participantIds, organisationIds, anyRisk, riskEnrollmentIds, currentStageId));
        }
        if (PillarEnrollmentFiltersDto.CURRENT_STAGE_FACET.equals(trimmed)) {
            return Map.of(trimmed, countByCurrentStage(filters, pillarId, anyone, participantIds, organisationIds, anyRisk, riskEnrollmentIds));
        }
        throw ValidationException.field("facet", "Use enrollmentStatus or currentStageCode.");
    }

    /** Every {@code EnrollmentStatus} with its count, zero included, ignoring any {@code enrollmentStatus} filter. */
    private Map<String, Long> countByEnrollmentStatus(final PillarEnrollmentFiltersDto filters, final int pillarId, final boolean anyone,
                                                       final Set<Integer> participantIds, final Set<Integer> organisationIds, final boolean anyRisk,
                                                       final Set<Integer> riskEnrollmentIds, final Integer currentStageId) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (EnrollmentStatus value : EnrollmentStatus.values()) {
            counts.put(value.name(), 0L);
        }
        for (Object[] row : enrollmentRepository.countByEnrollmentStatus(pillarId, filters.getStatus(), anyone, participantIds, organisationIds,
                currentStageId, anyRisk, riskEnrollmentIds)) {
            counts.put(((EnrollmentStatus) row[0]).name(), (Long) row[1]);
        }
        return counts;
    }

    /** Every stage of the pillar's active pipeline with its count (by code), zero included, ignoring any {@code currentStageCode} filter. */
    private Map<String, Long> countByCurrentStage(final PillarEnrollmentFiltersDto filters, final int pillarId, final boolean anyone,
                                                   final Set<Integer> participantIds, final Set<Integer> organisationIds, final boolean anyRisk,
                                                   final Set<Integer> riskEnrollmentIds) {
        List<StageResponseDto> stages = pipelineService.findActivePipeline(pillarId).map(PipelineStagesResponseDto::stages).orElse(List.of());
        Map<String, Long> counts = new LinkedHashMap<>();
        stages.forEach(stage -> counts.put(stage.code(), 0L));
        Map<Integer, String> codeById = new HashMap<>();
        stages.forEach(stage -> codeById.put(stage.id(), stage.code()));
        for (Object[] row : enrollmentRepository.countByCurrentStage(pillarId, filters.getStatus(), anyone, participantIds, organisationIds,
                filters.getEnrollmentStatus(), anyRisk, riskEnrollmentIds)) {
            Integer stageId = (Integer) row[0];
            String code = stageId == null ? null : codeById.get(stageId);
            if (code != null) counts.put(code, (Long) row[1]);
        }
        return counts;
    }

    /** By enrolment id, the fields the pillar's module adds to its register rows; a register lists one pillar. */
    private Map<Integer, Map<String, Object>> findPillarFields(final List<Enrollment> enrollments) {
        if (enrollments.isEmpty()) return Map.of();
        return extensions.forPillar(enrollments.getFirst().getPillarId()).findRegisterFields(distinctNonNullValues(enrollments, Enrollment::getId));
    }

    /** By enrolment id, the latest event on its current stage: when that stage was reached. */
    private Map<Integer, Instant> findCurrentStageDates(final List<Enrollment> enrollments) {
        Map<Integer, Integer> currentStageByEnrollment = new HashMap<>();
        enrollments.stream().filter(enrollment -> enrollment.getCurrentStageId() != null)
                .forEach(enrollment -> currentStageByEnrollment.put(enrollment.getId(), enrollment.getCurrentStageId()));
        Map<Integer, Instant> dates = new HashMap<>();
        if (currentStageByEnrollment.isEmpty()) return dates;
        for (ParticipantStageEvent event : eventRepository.findByEnrollmentIdInAndDeletedFalse(currentStageByEnrollment.keySet())) {
            if (Objects.equals(event.getStageDefinitionId(), currentStageByEnrollment.get(event.getEnrollmentId()))) {
                dates.merge(event.getEnrollmentId(), event.getEventDate(), (earlier, later) -> later.isAfter(earlier) ? later : earlier);
            }
        }
        return dates;
    }

    private static Set<Integer> orNobody(final Set<Integer> ids) {
        return ids.isEmpty() ? NO_IDS : ids;
    }
}
