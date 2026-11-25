package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.platform.people.model.PersonKind;
import lombok.Builder;
import lombok.Getter;

import java.util.Map;

import static com.egroup.creawmerl.shared.util.MapUtils.getOrNull;

/** The names a page of VAWG records shows, looked up once: survivors by enrolment, staff and partner professionals. */
@Getter
@Builder
public class RecordNamesDto {

    /** The participant of each enrolment, by enrolment id. */
    private final Map<Integer, Integer> participantIds;
    private final Map<Integer, String> participantNames;
    private final Map<Integer, String> userNames;
    private final Map<Integer, String> professionalNames;

    /** The participant of the enrolment. */
    public Integer participantOf(final Integer enrollmentId) {
        return getOrNull(participantIds, enrollmentId);
    }

    /** The name of the participant of the enrolment. */
    public String participantNameOf(final Integer enrollmentId) {
        return getOrNull(participantNames, participantOf(enrollmentId));
    }

    /** The name of the person a record names: the staff member, else the professional, else the name typed in the app. */
    public String personName(final Integer userId, final Integer professionalId, final String typedName) {
        if (userId != null) return getOrNull(userNames, userId);
        if (professionalId != null) return getOrNull(professionalNames, professionalId);
        return typedName;
    }

    /** Whether the person is staff or a partner professional; {@code null} for a typed name or nobody. */
    public static PersonKind personKind(final Integer userId, final Integer professionalId) {
        if (userId != null) return PersonKind.STAFF;
        return professionalId != null ? PersonKind.PROFESSIONAL : null;
    }
}
