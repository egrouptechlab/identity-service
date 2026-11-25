package com.stride.identity.merchant.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/** {@code POST /merchants/{id}/users}: invites a person as a user of the merchant. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record MerchantUserCreateRequest(@NotBlank String firstName, String middleName, @NotBlank String lastName,
                                        @NotBlank @Email String email, String phoneNumber, String jobTitle,
                                        @NotEmpty List<String> roles) {
}
