package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.mapper.EnrollmentMapper;
import com.egroup.creawmerl.platform.enrolment.model.Enrollment;
import com.egroup.creawmerl.platform.enrolment.repository.EnrollmentRepository;
import com.egroup.creawmerl.platform.participants.dto.ParticipantEnrolmentDto;
import com.egroup.creawmerl.platform.participants.service.ParticipantEnrolments;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import com.egroup.creawmerl.platform.pipeline.service.PipelineService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static com.egroup.creawmerl.shared.util.MapUtils.getOrNull;

/**
 * Live enrolments for other modules: the pillars a participant belongs to, which decide who may see them
 * ({@code participants}' pillar scoping), and the enrolments referrals start from. A live enrolment isn't
 * deleted and has record status {@code ACTIVE}. No permission is checked here: callers check their own rows.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LiveEnrollmentService implements ParticipantEnrolments {

    /** Stands in for "none" in an {@code in} list, which can't be empty; ids are positive. */
    private static final Set<Integer> NO_IDS = Set.of(0);

    private final EnrollmentRepository enrollmentRepository;
    private final PipelineService pipelineService;
    private final EnrollmentMapper enrollmentMapper;

    @Override
    public Map<Integer, List<ParticipantEnrolmentDto>> findLiveEnrolments(final Collection<Integer> participantIds) {
        if (participantIds.isEmpty()) return Map.of();
        List<Enrollment> enrollments = enrollmentRepository.findLiveByParticipantIds(participantIds);
        List<Integer> stageIds = enrollments.stream().map(Enrollment::getCurrentStageId).filter(Objects::nonNull).distinct().toList();
        Map<Integer, StageResponseDto> stages = stageIds.isEmpty() ? Map.of() : pipelineService.findStages(stageIds);
        return enrollments.stream().collect(Collectors.groupingBy(Enrollment::getParticipantId,
                Collectors.mapping(enrollment -> toParticipantEnrolmentDto(enrollment, stages), Collectors.toList())));
    }

    @Override
    public Set<Integer> findParticipantsEnrolledOnlyOutside(final Collection<Integer> pillarIds) {
        return pillarIds.isEmpty() ? enrollmentRepository.findParticipantIdsLiveAnywhere()
                : enrollmentRepository.findParticipantIdsLiveOnlyOutside(pillarIds);
    }

    @Override
    public Set<Integer> findParticipantsEnrolledIn(final int pillarId) {
        return enrollmentRepository.findParticipantIdsLiveIn(pillarId);
    }

    /** Live participant enrolment ids in a pillar, for scoped module-owned list queries. */
    public List<Integer> findLiveParticipantEnrollmentIds(final int pillarId) {
        return enrollmentRepository.findLiveParticipantEnrollmentIdsIn(pillarId);
    }

    /** The live enrolment with this id. */
    public Optional<LiveEnrollmentDto> findLiveEnrollment(final int enrollmentId) {
        return enrollmentRepository.findById(enrollmentId).filter(Enrollment::isActive).map(enrollmentMapper::toLiveDto);
    }

    /** The participant's live enrolment in the pillar. */
    public Optional<LiveEnrollmentDto> findLiveEnrollment(final int participantId, final int pillarId) {
        return enrollmentRepository.findByParticipantIdAndPillarIdAndDeletedFalse(participantId, pillarId)
                .filter(Enrollment::isActive).map(enrollmentMapper::toLiveDto);
    }

    /**
     * Live participant enrolments in {@code pillarIds} (every pillar when {@code allPillars}), of
     * {@code participantIds} unless it is {@code null}, newest first, at most {@code limit}.
     */
    public List<LiveEnrollmentDto> listLiveEnrollments(final boolean allPillars, final Collection<Integer> pillarIds,
                                                       final Collection<Integer> participantIds, final int limit) {
        return enrollmentRepository.findLiveParticipantEnrollments(allPillars, orNobody(pillarIds), participantIds == null, orNobody(participantIds),
                PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "id"))).stream().map(enrollmentMapper::toLiveDto).toList();
    }

    /** The participant of each enrolment, deleted ones included, by enrolment id. */
    public Map<Integer, Integer> findParticipantIds(final Collection<Integer> enrollmentIds) {
        return enrollmentRepository.findAllById(enrollmentIds).stream().filter(enrollment -> enrollment.getParticipantId() != null)
                .collect(Collectors.toMap(Enrollment::getId, Enrollment::getParticipantId));
    }

    /** The ids of every enrolment of these participants, deleted ones included. */
    public Set<Integer> findEnrollmentIdsOf(final Collection<Integer> participantIds) {
        return participantIds.isEmpty() ? Set.of() : enrollmentRepository.findIdsByParticipantIds(participantIds);
    }

    private static Collection<Integer> orNobody(final Collection<Integer> ids) {
        return ids == null || ids.isEmpty() ? NO_IDS : ids;
    }

    private ParticipantEnrolmentDto toParticipantEnrolmentDto(final Enrollment enrollment, final Map<Integer, StageResponseDto> stages) {
        StageResponseDto stage = getOrNull(stages, enrollment.getCurrentStageId());
        return enrollmentMapper.toParticipantEnrolmentDto(enrollment, stage == null ? null : stage.code());
    }
}
