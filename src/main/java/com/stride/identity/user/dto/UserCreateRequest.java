package com.stride.identity.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** Body of {@code POST /users}: a new back-office user, who is emailed a temporary password. */
@Value
@Builder
@Jacksonized
public class UserCreateRequest {
    @NotBlank
    @Size(max = 80)
    String firstName;
    @Size(max = 80)
    String middleName;
    @NotBlank
    @Size(max = 80)
    String lastName;
    @NotBlank
    @Pattern(regexp = "[a-z0-9][a-z0-9._-]{2,59}")
    String username;
    @NotBlank
    @Email
    @Size(max = 254)
    String email;
    @NotBlank
    @Pattern(regexp = "[1-9][0-9]{7,14}", message = "Use digits with the country code, e.g. 254712345678.")
    String phoneNumber;
}
