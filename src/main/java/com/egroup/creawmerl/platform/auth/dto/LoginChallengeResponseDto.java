package com.egroup.creawmerl.platform.auth.dto;

/** The challenge a correct password opens ({@code POST /auth/login}): its id and where the code went, masked. */
public record LoginChallengeResponseDto(String challengeId, String maskedPhone, String maskedEmail) {
}
