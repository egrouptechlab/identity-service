package com.egroup.creawmerl.platform.participants.dto;

import com.egroup.creawmerl.platform.participants.model.AgeBracket;
import com.egroup.creawmerl.platform.participants.model.Gender;
import com.egroup.creawmerl.platform.participants.model.IdType;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.LocalDate;

/**
 * A correction to a participant ({@code PATCH /participants/:id}): a field left out is unchanged, and an
 * empty string clears an optional one. The names can't be blanked. The identity fields
 * ({@link #hasIdentityChange()}) still undergoes the stricter identity-field validation.
 */
@Getter
@Builder
@Jacksonized
public class UpdateParticipantDto {

    @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = UserMessages.REQUIRED)
    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String firstName;

    @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = UserMessages.REQUIRED)
    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String lastName;

    @Pattern(regexp = ValidationPatterns.CONTACT_PHONE_OR_EMPTY, message = UserMessages.CONTACT_PHONE_FORMAT)
    private final String phoneNumber;

    private final String remarks;

    private final Boolean consentGiven;

    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String middleName;

    @Size(max = 40, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String idNumber;

    private final IdType idNumberType;

    @Past(message = UserMessages.BIRTH_DATE_IN_PAST)
    private final LocalDate dateOfBirth;

    private final AgeBracket ageBracket;

    private final Gender gender;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer wardId;

    private final Boolean personWithDisability;

    private final Boolean refugee;

    /** Whether the change touches identity fields that require stricter domain validation. */
    public boolean hasIdentityChange() {
        return middleName != null || idNumber != null || idNumberType != null || dateOfBirth != null || ageBracket != null
                || gender != null || wardId != null || personWithDisability != null || refugee != null;
    }
}
