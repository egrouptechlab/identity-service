package com.egroup.creawmerl.platform.participants.dto;

import com.egroup.creawmerl.platform.documents.dto.FieldDocumentRequestDto;
import com.egroup.creawmerl.platform.participants.model.AgeBracket;
import com.egroup.creawmerl.platform.participants.model.Gender;
import com.egroup.creawmerl.platform.participants.model.IdType;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * A participant registered from the field app ({@code POST /field/participants}, mobile contract,
 * Participants). {@code clientId} makes a replayed request return the first registration. The documents'
 * files are already uploaded by the app; each entry carries its URL.
 */
@Getter
@Builder
@Jacksonized
public class RegisterParticipantDto {

    @NotNull(message = UserMessages.REQUIRED)
    private final UUID clientId;

    @NotBlank(message = UserMessages.REQUIRED)
    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String firstName;

    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String middleName;

    @NotBlank(message = UserMessages.REQUIRED)
    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String lastName;

    private final Gender gender;

    @Past(message = UserMessages.BIRTH_DATE_IN_PAST)
    private final LocalDate dateOfBirth;

    @NotNull(message = UserMessages.REQUIRED)
    private final AgeBracket ageBracket;

    @NotNull(message = UserMessages.REQUIRED)
    private final IdType idType;

    @Size(max = 40, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private final String idNumber;

    @Pattern(regexp = ValidationPatterns.CONTACT_PHONE, message = UserMessages.CONTACT_PHONE_FORMAT)
    private final String phone;

    @NotNull(message = UserMessages.REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer wardId;

    private final Boolean disability;

    private final Boolean refugee;

    private final String remarks;

    @NotNull(message = UserMessages.REQUIRED)
    @Valid
    private final ConsentDto consent;

    private final List<@Valid FieldDocumentRequestDto> documents;

    @NotNull(message = UserMessages.REQUIRED)
    private final Instant registeredAt;
}
