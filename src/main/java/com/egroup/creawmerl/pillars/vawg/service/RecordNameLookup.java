package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.people.service.professional.PartnerProfessionalQueryService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.pillars.vawg.dto.RecordNamesDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Looks up the names VAWG records show: the survivor of each enrolment, and the staff and professionals they name. */
@Component
@RequiredArgsConstructor
public class RecordNameLookup {

    private final LiveEnrollmentService liveEnrollments;
    private final ParticipantDirectoryService participantDirectory;
    private final UserDirectoryService userDirectoryService;
    private final PartnerProfessionalQueryService professionalQueryService;

    /** The names of these enrolments' survivors and of these users and professionals; {@code null} ids are skipped. */
    public RecordNamesDto findNames(final Collection<Integer> enrollmentIds, final Collection<Integer> userIds, final Collection<Integer> professionalIds) {
        Map<Integer, Integer> participantIds = liveEnrollments.findParticipantIds(distinct(enrollmentIds));
        return RecordNamesDto.builder()
                .participantIds(participantIds)
                .participantNames(participantDirectory.findParticipantNames(participantIds.values().stream().distinct().toList()))
                .userNames(userDirectoryService.findFullNames(distinct(userIds)))
                .professionalNames(professionalQueryService.findNames(distinct(professionalIds)))
                .build();
    }

    private static List<Integer> distinct(final Collection<Integer> ids) {
        return ids.stream().filter(Objects::nonNull).distinct().toList();
    }
}
