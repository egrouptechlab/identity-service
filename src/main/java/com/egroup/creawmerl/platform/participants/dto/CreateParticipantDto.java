package com.egroup.creawmerl.platform.participants.dto;

import com.egroup.creawmerl.platform.participants.model.AgeBracket;
import com.egroup.creawmerl.platform.participants.model.Gender;
import com.egroup.creawmerl.platform.participants.model.IdType;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.LocalDate;

/**
 * A participant registered on the portal ({@code POST /participants}). Flags left out are {@code false}.
 * With {@code enrolInPillarId} the participant is also enrolled in that pillar.
 */
@Getter
@Builder
@Jacksonized
public class CreateParticipantDto {

    @NotBlank(message = UserMessages.REQUIRED)
    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String firstName;

    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String middleName;

    @NotBlank(message = UserMessages.REQUIRED)
    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String lastName;

    @Size(max = 40, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String idNumber;

    private final IdType idNumberType;

    @Pattern(regexp = ValidationPatterns.CONTACT_PHONE, message = UserMessages.CONTACT_PHONE_FORMAT)
    private final String phoneNumber;

    @Past(message = UserMessages.BIRTH_DATE_IN_PAST)
    private final LocalDate dateOfBirth;

    private final AgeBracket ageBracket;

    private final Gender gender;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer wardId;

    private final Boolean consentGiven;

    private final String remarks;

    private final Boolean personWithDisability;

    private final Boolean refugee;

    /** Enrols the new participant in this active pillar in the same transaction. */
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer enrolInPillarId;
}
