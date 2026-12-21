package com.stride.identity.auth.dto;

import com.stride.identity.auth.model.PasswordPolicy;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Validated credentials and display name used to create a pending customer account. */
@Value
@Builder
@Jacksonized
public class CustomerRegistrationRequest {
    @NotBlank
    @Size(max = 100)
    String firstName;
    @NotBlank
    @Size(max = 100)
    String lastName;
    @NotBlank
    @Email
    @Size(max = 160)
    String email;
    //TODO: we need fields for phoneNumber, gender
    @NotBlank
    @Size(min = PasswordPolicy.MIN_LENGTH, max = PasswordPolicy.MAX_LENGTH)
    String password;

    @Override
    public String toString() { return "CustomerRegistrationRequest[]"; }
}
