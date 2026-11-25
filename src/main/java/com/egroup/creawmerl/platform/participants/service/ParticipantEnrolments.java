package com.egroup.creawmerl.platform.participants.service;

import com.egroup.creawmerl.platform.participants.dto.ParticipantEnrolmentDto;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What {@code participants} needs to know about enrolments, which {@code enrolment} owns and implements:
 * a participant's pillars decide who may see them. "Live" means an enrolment that isn't deleted. This module
 * can't call {@code enrolment} directly, because {@code enrolment} depends on it.
 */
public interface ParticipantEnrolments {

    /** The live enrolments of these participants, by participant id; a participant with none is absent. */
    Map<Integer, List<ParticipantEnrolmentDto>> findLiveEnrolments(Collection<Integer> participantIds);

    /** Ids of participants with a live enrolment in some pillar, but none in {@code pillarIds}. */
    Set<Integer> findParticipantsEnrolledOnlyOutside(Collection<Integer> pillarIds);

    /** Ids of participants with a live enrolment in the pillar. */
    Set<Integer> findParticipantsEnrolledIn(int pillarId);
}
