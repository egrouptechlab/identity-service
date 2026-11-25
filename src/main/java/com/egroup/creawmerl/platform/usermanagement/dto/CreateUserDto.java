package com.egroup.creawmerl.platform.usermanagement.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;
import lombok.extern.jackson.Jacksonized;

/** POST {@code /admin/users} body. No password: the user sets one with the invitation code. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Builder
@Data
@Jacksonized
public class CreateUserDto {

    @NotBlank(message = "First name is required.")
    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String firstName;

    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String middleName;

    @NotBlank(message = "Last name is required.")
    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String lastName;

    @NotBlank(message = "Username is required.")
    @Pattern(regexp = ValidationPatterns.USERNAME, message = UserMessages.USERNAME_FORMAT)
    private String username;

    @Size(max = 12, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    @Pattern(regexp = ValidationPatterns.PHONE, message = UserMessages.PHONE_FORMAT)
    private String phoneNumber;

    @Size(max = 160, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    @Email(message = UserMessages.ENTER_VALID_EMAIL)
    private String email;
}
