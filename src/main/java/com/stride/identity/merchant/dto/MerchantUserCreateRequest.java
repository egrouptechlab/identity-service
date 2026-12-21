package com.stride.identity.merchant.dto;

import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** {@code POST /merchants/{id}/users}: adds a person as a user of the merchant. */
@Value
@Builder
@Jacksonized
public class MerchantUserCreateRequest {
    @NotBlank
    @Size(max = 80)
    String firstName;
    @Size(max = 80)
    String middleName;
    @NotBlank
    @Size(max = 80)
    String lastName;
    @NotBlank
    @Email
    @Size(max = 254)
    String email;
    @Pattern(regexp = "[1-9][0-9]{7,14}", message = "Use digits with the country code, e.g. 254712345678.")
    String phoneNumber;
    @Size(max = 80)
    String jobTitle;
    @NotEmpty
    List<String> roles;
}
