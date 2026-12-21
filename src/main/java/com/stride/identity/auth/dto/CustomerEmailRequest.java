package com.stride.identity.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** Email address submitted to request another verification message; the endpoint does not reveal account existence. */
@Value
@Builder
@Jacksonized
public class CustomerEmailRequest {
    @NotBlank
    @Email
    @Size(max = 160)
    String email;
}
