package com.egroup.creawmerl.platform.auth.dto;

import java.time.Instant;

/** What a reset request returns ({@code POST /auth/password-reset/request}): the same for every email, so it never reveals whether an account exists. */
public record PasswordResetResponseDto(String maskedPhone, Instant expiresAt) {
}
