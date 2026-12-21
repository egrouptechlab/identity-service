package com.stride.identity.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** Request containing the verification code submitted for a customer email. */
@Value
@Builder
@Jacksonized
public class CustomerVerificationRequest {
    @NotBlank
    String token;

    @Override
    public String toString() { return "CustomerVerificationRequest[]"; }
}
