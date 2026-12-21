package com.stride.identity.auth.dto;

import com.stride.identity.auth.model.PasswordPolicy;
import com.stride.identity.platform.person.Gender;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /identity/customers/register}: who the customer is, how to reach them, and the
 * password for their pending account. {@code countryCode} is the country that issued the ID.
 */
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
    @NotBlank
    @Pattern(regexp = "[1-9][0-9]{7,14}", message = "Use digits with the country code, e.g. 254712345678.")
    String phoneNumber;
    @NotNull
    Gender gender;
    @NotBlank
    @Pattern(regexp = "[A-Z]{2}")
    String countryCode;
    @NotBlank
    @Size(max = 30)
    String idType;
    @NotBlank
    @Size(max = 30)
    String idNumber;
    @NotBlank
    @Size(min = PasswordPolicy.MIN_LENGTH, max = PasswordPolicy.MAX_LENGTH)
    String password;

    @Override
    public String toString() { return "CustomerRegistrationRequest[]"; }
}
