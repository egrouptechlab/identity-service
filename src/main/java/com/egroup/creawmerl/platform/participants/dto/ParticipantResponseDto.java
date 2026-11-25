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
 * A participant as the portal registry shows them. The phone and ID number are always masked. The
 * derived {@code pillarCodes} and {@code enrollmentCount} count only the pillars the caller may view.
 */
@Getter
@Builder
public class ParticipantResponseDto {

    private final Integer id;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final String status;
    private final String statusDescription;
    private final boolean deleted;
    private final String syncRef;
    private final String creawId;
    private final String firstName;
    private final String middleName;
    private final String lastName;
    private final String fullName;
    private final String maskedIdNumber;
    private final IdType idNumberType;
    private final LocalDate dateOfBirth;
    private final AgeBracket ageBracket;
    private final Gender gender;
    private final String maskedPhoneNumber;
    private final Integer wardId;
    private final String wardName;
    private final Integer countyId;
    private final String countyName;
    private final boolean personWithDisability;
    private final boolean refugee;
    private final boolean consentGiven;
    private final Instant consentCapturedAt;
    private final String remarks;
    private final Instant registeredAt;
    private final Integer registeredBy;
    private final List<String> pillarCodes;
    private final int enrollmentCount;
}
