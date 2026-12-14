package com.stride.identity.auth.dto;

import lombok.Builder;
import lombok.Value;

/** Response to a back-office account's correct password: the challenge to verify and where its code went, masked. */
@Value
@Builder
public class LoginChallengeResponse implements LoginOutcome {
    String challengeId;
    String maskedPhone;
    String maskedEmail;
}
