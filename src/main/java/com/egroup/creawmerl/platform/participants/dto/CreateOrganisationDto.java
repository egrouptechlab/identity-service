package com.egroup.creawmerl.platform.participants.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

/** An organisation registered on the portal ({@code POST /organisations}); its WROs enrolment is a second call. */
@Getter
@Builder
@Jacksonized
public class CreateOrganisationDto {

    @NotBlank(message = UserMessages.REQUIRED)
    @Size(max = 200, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String name;

    @NotBlank(message = UserMessages.REQUIRED)
    @Size(max = 30, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    @Pattern(regexp = ValidationPatterns.UPPER_SNAKE_CODE, message = UserMessages.UPPER_SNAKE_CASE_FORMAT)
    private final String legalForm;

    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String registrationNumber;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer wardId;

    @Size(max = 255, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String address;

    @PositiveOrZero(message = UserMessages.WRONG_TYPE_OR_FORMAT)
    private final Integer boardSize;

    @PositiveOrZero(message = UserMessages.WRONG_TYPE_OR_FORMAT)
    private final Integer boardWomenCount;

    @PositiveOrZero(message = UserMessages.WRONG_TYPE_OR_FORMAT)
    private final Integer boardYouthCount;

    private final Boolean hasBankAccount;

    private final String financialMgmtNotes;
}
