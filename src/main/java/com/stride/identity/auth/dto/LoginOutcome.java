package com.stride.identity.auth.dto;

/**
 * The result of {@code POST /identity/auth/login}: a {@link TokenPairResponse} session, or a
 * {@link LoginChallengeResponse} when a back-office account must still enter its sign-in code.
 */
public sealed interface LoginOutcome permits TokenPairResponse, LoginChallengeResponse {
}
