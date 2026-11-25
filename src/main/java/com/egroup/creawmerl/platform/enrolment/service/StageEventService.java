package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.enrolment.dto.CreateStageEventDto;
import com.egroup.creawmerl.platform.enrolment.dto.EnrollmentResultDto;
import com.egroup.creawmerl.platform.enrolment.model.Enrollment;
import com.egroup.creawmerl.platform.enrolment.model.ParticipantStageEvent;
import com.egroup.creawmerl.platform.enrolment.repository.EnrollmentRepository;
import com.egroup.creawmerl.platform.enrolment.repository.ParticipantStageEventRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Records the field app's stage events ({@code SKIP}, {@code UNDO_SKIP}, {@code ADD_PATH}, {@code CLOSE_STAGE})
 * through the {@link StageEngine}. Each is one transaction: the event, the enrolment's move and activity, the
 * pillar module's part and their audit rows. Route permissions apply.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StageEventService {

    private final EnrollmentRepository enrollmentRepository;
    private final ParticipantStageEventRepository eventRepository;
    private final StageEngine stageEngine;
    private final EnrollmentAccess access;
    private final EnrollmentFieldQueryService fieldQueryService;

    /**
     * Applies the event and returns the updated enrolment. A request whose {@code clientId} was already
     * recorded returns the enrolment and changes nothing. 404 without an enrolment; 422 as the contract says.
     */
    @Auditable(payloadIndex = 2)
    @Transactional
    public EnrollmentResultDto recordStageEvent(final int participantId, final String pillar, final CreateStageEventDto dto) {
        int pillarId = access.requirePillar(pillar);
        Enrollment enrollment = fieldQueryService.findLiveEnrollment(participantId, pillarId);
        Optional<ParticipantStageEvent> earlier = eventRepository.findByLocalRef(dto.getClientId().toString());
        if (earlier.isPresent()) {
            log.debug("[STAGE][FieldEvent] replayed field stage event, returning the earlier one: eventId={}", earlier.get().getId());
            requireSameEnrollment(earlier.get(), enrollment);
            return new EnrollmentResultDto(fieldQueryService.toResponseDto(enrollment), false);
        }
        stageEngine.applyFieldEvent(enrollment, dto);
        enrollmentRepository.save(enrollment);
        log.info("[STAGE][FieldEvent] field stage event recorded: enrollmentId={}, type={}, stageCode={}, currentStageId={}", enrollment.getId(), dto.getType(), dto.getStageCode(), enrollment.getCurrentStageId());
        return new EnrollmentResultDto(fieldQueryService.toResponseDto(enrollment), true);
    }

    /** A replayed {@code clientId} must be this enrolment's event; another's → 422. */
    private static void requireSameEnrollment(final ParticipantStageEvent earlier, final Enrollment enrollment) {
        if (!earlier.getEnrollmentId().equals(enrollment.getId())) {
            throw ValidationException.duplicate("clientId", "This clientId was already used for another event.");
        }
    }
}
