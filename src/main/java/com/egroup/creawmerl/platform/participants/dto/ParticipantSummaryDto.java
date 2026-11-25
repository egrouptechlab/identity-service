package com.egroup.creawmerl.platform.participants.dto;

import com.egroup.creawmerl.platform.participants.model.AgeBracket;
import com.egroup.creawmerl.platform.participants.model.Gender;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * The few fields field search and duplicate checks return (mobile contract, Participants). It carries no
 * pillar, stage or enrolment, so a search never reveals which programmes a person is in.
 */
@Getter
@Builder
public class ParticipantSummaryDto {

    private final Integer id;
    private final String creawId;
    private final String clientId;
    private final String firstName;
    private final String middleName;
    private final String lastName;
    private final Gender gender;
    private final AgeBracket ageBracket;
    private final Integer wardId;
    private final Instant registeredAt;
    private final Instant lastActivityAt;
}
