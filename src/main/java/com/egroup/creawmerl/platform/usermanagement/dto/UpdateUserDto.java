package com.egroup.creawmerl.platform.usermanagement.dto;

import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;
import lombok.extern.jackson.Jacksonized;

/**
 * PATCH {@code /admin/users/:id}: a field left out (or {@code null}) is unchanged; an empty string
 * clears an optional text field.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Builder
@Data
@Jacksonized
public class UpdateUserDto {

    @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = "First name can't be empty.")
    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String firstName;

    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String middleName;

    @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = "Last name can't be empty.")
    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String lastName;

    @Pattern(regexp = ValidationPatterns.USERNAME, message = UserMessages.USERNAME_FORMAT)
    private String username;

    @Pattern(regexp = ValidationPatterns.PHONE_OR_EMPTY, message = UserMessages.PHONE_FORMAT)
    private String phoneNumber;

    @Size(max = 160, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    @Email(message = UserMessages.ENTER_VALID_EMAIL)
    private String email;

    private RecordStatus status;

    @Size(max = 255, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String statusDescription;
}
