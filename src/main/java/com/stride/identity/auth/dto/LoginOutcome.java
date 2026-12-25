package com.stride.identity.auth.dto;

/** The result of {@code POST /identity/auth/login}: a {@link LoginChallengeResponse}. */
public sealed interface LoginOutcome permits TokenPairResponse, LoginChallengeResponse {}
