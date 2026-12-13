package com.stride.identity.merchant.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** {@code POST /merchants/{id}/users}: adds a person as a user of the merchant. */
public record MerchantUserCreateRequest(@NotBlank @Size(max = 80) String firstName, @Size(max = 80) String middleName,
                                        @NotBlank @Size(max = 80) String lastName,
                                        @NotBlank @Email @Size(max = 254) String email, String phoneNumber,
                                        @Size(max = 80) String jobTitle,
                                        @NotEmpty List<String> roles) {
}
