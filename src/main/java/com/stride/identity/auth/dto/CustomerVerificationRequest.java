package com.stride.identity.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** Request containing the verification code submitted for a customer email. */
public record CustomerVerificationRequest(@NotBlank String token) {
    @Override public String toString() { return "CustomerVerificationRequest[]"; }
}
