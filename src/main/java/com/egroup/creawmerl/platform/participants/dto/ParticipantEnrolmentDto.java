package com.egroup.creawmerl.platform.participants.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * One live enrolment of a participant, as {@code enrolment} reports it through {@code ParticipantEnrolments}.
 * {@code lastActivityAt} feeds the participant's own {@code lastActivityAt} and isn't sent on its own.
 */
@Getter
@Builder
public class ParticipantEnrolmentDto {

    private final Integer id;
    private final Integer pillarId;
    private final String status;
    private final String stageCode;
    private final Instant enrolledAt;

    @JsonIgnore
    private final Instant lastActivityAt;
}
