package com.stride.identity.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Validated credentials and display name used to create a pending customer account. */
public record CustomerRegistrationRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 160) String email,
        @NotBlank @Size(min = 12, max = 128) String password) {
    @Override public String toString() { return "CustomerRegistrationRequest[]"; }
}
