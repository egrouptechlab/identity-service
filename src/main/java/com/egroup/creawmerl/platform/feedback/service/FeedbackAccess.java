package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.feedback.model.Feedback;
import com.egroup.creawmerl.platform.participants.dto.ParticipantEnrolmentDto;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Who may read and handle feedback. A caller with {@code FEEDBACK_READ} sees feedback in those pillars and
 * feedback with no pillar; outside them it doesn't exist for them (404). Working a follow-up or opening a
 * call-back number needs {@code FEEDBACK_UPDATE} for the feedback's pillar, or for any pillar when it has
 * none (403). A participant's name shows only to a caller who can read that participant.
 */
@Component
@RequiredArgsConstructor
class FeedbackAccess {

    private final PermissionEvaluator permissionEvaluator;

    /** The pillars the caller reads feedback in. */
    PillarScope findReadScope() {
        return permissionEvaluator.findPillarsWith(PermissionCode.FEEDBACK_READ);
    }

    /** 404 unless the caller may read this feedback. */
    void requireVisible(final Feedback feedback) {
        PillarScope scope = findReadScope();
        boolean visible = feedback.getPillarId() == null ? !scope.isEmpty() : scope.includes(feedback.getPillarId());
        if (!visible) throw new NotFoundException(UserMessages.NOT_FOUND);
    }

    /** 404 unless the caller may read it; 403 unless they may work it. */
    void requireToHandle(final Feedback feedback) {
        requireVisible(feedback);
        boolean allowed = feedback.getPillarId() == null
                ? permissionEvaluator.holdsAnywhere(PermissionCode.FEEDBACK_UPDATE)
                : permissionEvaluator.holds(PermissionCode.FEEDBACK_UPDATE, feedback.getPillarId());
        if (!allowed) throw new ForbiddenException(UserMessages.NO_PERMISSION);
    }

    /** Whether the caller may read a participant with these live enrolments: one of their pillars, or any pillar when there are none. */
    boolean canReadParticipant(final PillarScope participantScope, final List<ParticipantEnrolmentDto> enrolments) {
        if (participantScope.all()) return true;
        if (enrolments == null || enrolments.isEmpty()) return !participantScope.isEmpty();
        return enrolments.stream().anyMatch(enrolment -> participantScope.includes(enrolment.getPillarId()));
    }

    /** The pillars the caller reads participants in. */
    PillarScope findParticipantScope() {
        return permissionEvaluator.findPillarsWith(PermissionCode.PARTICIPANT_READ);
    }
}
