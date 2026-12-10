package com.stride.identity.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record CustomerVerificationRequest(@NotBlank String token) {
    @Override public String toString() { return "CustomerVerificationRequest[]"; }
}
