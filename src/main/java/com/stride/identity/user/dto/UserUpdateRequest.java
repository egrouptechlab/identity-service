package com.stride.identity.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** Body of {@code PATCH /users/{id}}: profile fields to change ({@code null} leaves one unchanged) and the {@code updatedAt} the caller loaded. */
@Value
@Builder
@Jacksonized
public class UserUpdateRequest {
    @Size(max = 80)
    String firstName;
    @Size(max = 80)
    String middleName;
    @Size(max = 80)
    String lastName;
    @Email
    @Size(max = 254)
    String email;
    @Pattern(regexp = "[1-9][0-9]{7,14}", message = "Use digits with the country code, e.g. 254712345678.")
    String phoneNumber;
    @NotNull
    Instant updatedAt;
}
