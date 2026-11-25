package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Ensures training records can only be attached to a live WEE participant enrolment. */
@Service
@RequiredArgsConstructor
public class WeeEnrollmentAccess {

    private static final String WEE = "WEE";

    private final LiveEnrollmentService enrollmentService;
    private final PillarService pillarService;

    public int requireWeePillarId() {
        return pillarService.findActivePillarId(WEE).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    public LiveEnrollmentDto requireLiveEnrollment(final int enrollmentId) {
        int weePillarId = requireWeePillarId();
        LiveEnrollmentDto enrollment = enrollmentService.findLiveEnrollment(enrollmentId)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        if (!Integer.valueOf(weePillarId).equals(enrollment.pillarId())) {
            throw new NotFoundException(UserMessages.NOT_FOUND);
        }
        return enrollment;
    }

    public LiveEnrollmentDto requireParticipantWEEEnrollment(final int participantId, final String pillarCode) {
        int routePillarId = pillarService.findActivePillarId(pillarCode)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        if (routePillarId != requireWeePillarId()) {
            throw new NotFoundException(UserMessages.NOT_FOUND);
        }
        return enrollmentService.findLiveEnrollment(participantId, routePillarId)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }
}
