package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * VAWG workflow validation: records belong to a live VAWG enrolment of a participant.
 */
@Component
@RequiredArgsConstructor
public class VawgAccess {

    private final PillarService pillarService;
    private final LiveEnrollmentService liveEnrollments;

    /** The active VAWG pillar id. */
    public int requireActivePillar() {
        int pillarId = pillarService.findActivePillarId(CaseType.PILLAR_CODE).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        return pillarId;
    }

    /** The live VAWG enrolment of a participant with this id; 422 on {@code enrollmentId} otherwise. */
    public LiveEnrollmentDto requireEnrollment(final int enrollmentId, final int vawgPillarId) {
        return liveEnrollments.findLiveEnrollment(enrollmentId)
                .filter(enrollment -> enrollment.pillarId() == vawgPillarId && enrollment.participantId() != null)
                .orElseThrow(() -> ValidationException.field("enrollmentId", "Choose a survivor enrolled in VAWG."));
    }

    /** The participant's live enrolment in the route's pillar, which must be VAWG; 404 otherwise. */
    public LiveEnrollmentDto requireParticipantEnrollment(final int participantId, final String pillarCodeOrId) {
        int vawgPillarId = requireActivePillar();
        boolean isVawg = pillarService.findActivePillarId(pillarCodeOrId).filter(id -> id == vawgPillarId).isPresent();
        if (!isVawg) throw new NotFoundException(UserMessages.NOT_FOUND);
        return liveEnrollments.findLiveEnrollment(participantId, vawgPillarId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }
}
