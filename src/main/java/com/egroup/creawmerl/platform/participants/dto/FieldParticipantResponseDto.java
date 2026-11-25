package com.egroup.creawmerl.platform.participants.dto;

import com.egroup.creawmerl.platform.participants.model.AgeBracket;
import com.egroup.creawmerl.platform.participants.model.Gender;
import com.egroup.creawmerl.platform.participants.model.IdType;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * A participant as the field app reads them (mobile contract, Participants). The phone and ID number are
 * always masked. {@code enrolments} holds only the pillars the caller may view.
 */
@Getter
@Builder
public class FieldParticipantResponseDto {

    private final Integer id;
    private final String creawId;
    private final String clientId;
    private final String firstName;
    private final String middleName;
    private final String lastName;
    private final Gender gender;
    private final AgeBracket ageBracket;
    private final LocalDate dateOfBirth;
    private final IdType idType;
    private final String maskedIdNumber;
    private final String maskedPhone;
    private final Integer wardId;
    private final boolean disability;
    private final boolean refugee;
    private final Instant registeredAt;
    private final Instant lastActivityAt;
    private final List<ParticipantEnrolmentDto> enrolments;
}
