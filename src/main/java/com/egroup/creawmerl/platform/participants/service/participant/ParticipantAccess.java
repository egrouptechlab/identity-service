package com.egroup.creawmerl.platform.participants.service.participant;

import com.egroup.creawmerl.platform.participants.dto.ParticipantEnrolmentDto;
import com.egroup.creawmerl.platform.participants.service.ParticipantEnrolments;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * Who may see or change a participant. A participant belongs to the pillars they are enrolled in: a
 * caller sees them with {@code PARTICIPANT_READ} for one of those pillars, and anyone with
 * {@code PARTICIPANT_READ} sees a participant who isn't enrolled yet. Outside that, the participant
 * doesn't exist for the caller (404), so a VAWG survivor stays invisible to someone without VAWG access.
 */
@Component
@RequiredArgsConstructor
class ParticipantAccess {

    private final PermissionEvaluator permissionEvaluator;
    private final ParticipantEnrolments enrolments;

    /** The pillars the caller may view participants in. */
    PillarScope findViewScope() {
        return permissionEvaluator.findPillarsWith(PermissionCode.PARTICIPANT_READ);
    }

    /** Ids the caller's lists must leave out: participants enrolled only in pillars outside {@code scope}. */
    Set<Integer> findHiddenIds(final PillarScope scope) {
        return scope.all() ? Set.of() : enrolments.findParticipantsEnrolledOnlyOutside(scope.pillarIds());
    }

    /** The participant's live enrolments. */
    List<ParticipantEnrolmentDto> findLiveEnrolments(final int participantId) {
        return enrolments.findLiveEnrolments(List.of(participantId)).getOrDefault(participantId, List.of());
    }

    /** 404 unless the caller may view a participant with these live enrolments. */
    void requireVisible(final List<ParticipantEnrolmentDto> liveEnrolments) {
        if (!isWithin(findViewScope(), liveEnrolments)) {
            throw new NotFoundException(UserMessages.NOT_FOUND);
        }
    }

    /** {@code PARTICIPANT_UPDATE} for one of the participant's pillars (any, before they are enrolled); 404 when they can't even be seen. */
    void requireEditable(final List<ParticipantEnrolmentDto> liveEnrolments) {
        requireVisible(liveEnrolments);
        if (!isWithin(permissionEvaluator.findPillarsWith(PermissionCode.PARTICIPANT_UPDATE), liveEnrolments)) {
            throw new ForbiddenException(UserMessages.NO_PERMISSION);
        }
    }

    /** 403 unless the caller may enrol participants in the pillar a request body names. */
    void requireToEnrol(final int pillarId) {
        if (!permissionEvaluator.holds(PermissionCode.PARTICIPANT_WRITE, pillarId)) {
            throw new ForbiddenException(UserMessages.NO_PERMISSION);
        }
    }

    /** Whether {@code scope} covers a participant: they aren't enrolled yet, or one of their pillars is in it. */
    static boolean isWithin(final PillarScope scope, final List<ParticipantEnrolmentDto> liveEnrolments) {
        return !scope.isEmpty() && (liveEnrolments.isEmpty()
                || liveEnrolments.stream().anyMatch(enrolment -> scope.includes(enrolment.getPillarId())));
    }

    /** The enrolments in pillars {@code scope} covers. */
    static List<ParticipantEnrolmentDto> visibleEnrolments(final PillarScope scope, final List<ParticipantEnrolmentDto> liveEnrolments) {
        return liveEnrolments.stream().filter(enrolment -> scope.includes(enrolment.getPillarId())).toList();
    }
}
