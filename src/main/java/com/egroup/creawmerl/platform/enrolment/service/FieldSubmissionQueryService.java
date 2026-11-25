package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.enrolment.dto.FieldSubmissionFiltersDto;
import com.egroup.creawmerl.platform.enrolment.dto.FieldSubmissionPageResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.FieldSubmissionResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.SubmissionNamesDto;
import com.egroup.creawmerl.platform.enrolment.mapper.ParticipantStageEventMapper;
import com.egroup.creawmerl.platform.enrolment.model.Enrollment;
import com.egroup.creawmerl.platform.enrolment.model.ParticipantStageEvent;
import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.model.StageEventStatus;
import com.egroup.creawmerl.platform.enrolment.repository.EnrollmentRepository;
import com.egroup.creawmerl.platform.enrolment.repository.ParticipantStageEventRepository;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import com.egroup.creawmerl.platform.pipeline.service.PipelineService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.MapUtils;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.egroup.creawmerl.shared.util.CollectionUtils.distinctNonNullValues;

/**
 * The portal's review list of the stage events captured in the field app ({@code /field-submissions}).
 * Only events in the pillars where the caller holds {@code PARTICIPANT_READ} are listed, and another
 * pillar's event is a 404.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FieldSubmissionQueryService {

    /** Stands in for "no pillar" or "nobody matched" in an {@code in} list, which can't be empty; ids are positive. */
    private static final Set<Integer> NO_IDS = Set.of(0);

    private final ParticipantStageEventRepository eventRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final EnrollmentAccess access;
    private final ParticipantDirectoryService participantDirectory;
    private final PillarService pillarService;
    private final PipelineService pipelineService;
    private final UserDirectoryService userDirectoryService;
    private final ParticipantStageEventMapper eventMapper;

    /** A page of field submissions, filtered, in id order, with the status counts when {@code facet=stageEventStatus}; 422 for another facet. */
    public FieldSubmissionPageResponseDto listFieldSubmissions(final FieldSubmissionFiltersDto filters) {
        boolean countStatuses = wantsStatusFacet(filters.getFacet());
        PillarScope scope = access.findPillarsWith(PermissionCode.PARTICIPANT_READ);
        Collection<Integer> pillarIds = scope.pillarIds().isEmpty() ? NO_IDS : scope.pillarIds();
        boolean anyone = filters.getSearch() == null;
        Set<Integer> participantIds = anyone ? NO_IDS : orNobody(participantDirectory.findParticipantIdsMatching(filters.getSearch()));
        Set<Integer> organisationIds = anyone ? NO_IDS : orNobody(participantDirectory.findOrganisationIdsMatching(filters.getSearch()));
        Page<ParticipantStageEvent> page = eventRepository.findFieldSubmissions(SourceChannel.PORTAL, scope.all(), pillarIds,
                filters.getPillarId(), filters.getStageEventStatus(), anyone, participantIds, organisationIds, filters.toPageable());
        return FieldSubmissionPageResponseDto.builder()
                .items(toResponseDtos(page.getContent()))
                .page(page.getNumber() + 1)
                .pageSize(page.getSize())
                .totalItems(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .facets(countStatuses ? Map.of(FieldSubmissionFiltersDto.STATUS_FACET,
                        countByStatus(scope, pillarIds, filters.getPillarId(), anyone, participantIds, organisationIds)) : null)
                .build();
    }

    /** The matched ids, or {@link #NO_IDS} when the search matched nobody, so the {@code in} clause never gets an empty collection. */
    private static Set<Integer> orNobody(final Set<Integer> ids) {
        return ids.isEmpty() ? NO_IDS : ids;
    }

    /** One field submission; 404 when missing, captured on the portal, or in a pillar the caller can't view. */
    public FieldSubmissionResponseDto getFieldSubmission(final int eventId) {
        ParticipantStageEvent event = findFieldSubmission(eventId);
        access.require(PermissionCode.PARTICIPANT_READ, findEnrollment(event).getPillarId());
        return toResponseDto(event);
    }

    /** A field submission that isn't deleted, or 404. */
    ParticipantStageEvent findFieldSubmission(final int eventId) {
        return eventRepository.findById(eventId)
                .filter(found -> !found.isDeleted() && found.getSourceChannel() != SourceChannel.PORTAL)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    Enrollment findEnrollment(final ParticipantStageEvent event) {
        return enrollmentRepository.findById(event.getEnrollmentId()).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** One submission as the list shows it; also what a review returns. */
    FieldSubmissionResponseDto toResponseDto(final ParticipantStageEvent event) {
        return toResponseDtos(List.of(event)).getFirst();
    }

    private List<FieldSubmissionResponseDto> toResponseDtos(final List<ParticipantStageEvent> events) {
        Map<Integer, Enrollment> enrollments = MapUtils.indexBy(enrollmentRepository.findAllById(distinctNonNullValues(events, ParticipantStageEvent::getEnrollmentId)),
                Enrollment::getId);
        SubmissionNamesDto names = findNames(events, enrollments.values());
        return events.stream().map(event -> eventMapper.toFieldSubmissionDto(event, enrollments.get(event.getEnrollmentId()), names)).toList();
    }

    private SubmissionNamesDto findNames(final List<ParticipantStageEvent> events, final Collection<Enrollment> enrollments) {
        List<Integer> stageIds = distinctNonNullValues(events, ParticipantStageEvent::getStageDefinitionId);
        Map<Integer, String> stageNames = stageIds.isEmpty() ? Map.of() : pipelineService.findStages(stageIds).values().stream()
                .collect(Collectors.toMap(StageResponseDto::id, StageResponseDto::name));
        return new SubmissionNamesDto(pillarService.findNamesById(),
                participantDirectory.findParticipantNames(distinctNonNullValues(enrollments, Enrollment::getParticipantId)),
                participantDirectory.findOrganisationNames(distinctNonNullValues(enrollments, Enrollment::getOrganisationId)),
                stageNames,
                userDirectoryService.findFullNames(distinctNonNullValues(events, ParticipantStageEvent::getRecordedBy)));
    }

    /** Every review status with its count, zero included, over the same rows {@code listFieldSubmissions} would return. */
    private Map<String, Long> countByStatus(final PillarScope scope, final Collection<Integer> pillarIds, final Integer pillarId,
                                             final boolean anyone, final Collection<Integer> participantIds, final Collection<Integer> organisationIds) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (StageEventStatus status : StageEventStatus.values()) {
            counts.put(status.name(), 0L);
        }
        for (Object[] row : eventRepository.countFieldSubmissionsByStatus(SourceChannel.PORTAL, scope.all(), pillarIds, pillarId, anyone, participantIds, organisationIds)) {
            counts.put(((StageEventStatus) row[0]).name(), (Long) row[1]);
        }
        return counts;
    }

    private static boolean wantsStatusFacet(final String facet) {
        if (facet == null || facet.isBlank()) return false;
        if (!FieldSubmissionFiltersDto.STATUS_FACET.equals(facet.trim())) {
            throw ValidationException.field("facet", "Use stageEventStatus.");
        }
        return true;
    }

}
