package com.egroup.creawmerl.platform.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Auth tunables ({@code merl.auth.*}, listed in application.yml). The defaults are Task 01's rules.
 *
 * @param accessTokenTtl     access token lifetime (30 min)
 * @param refreshTokenTtl    refresh lifetime from the original sign-in; rotation never extends it (7 days)
 * @param rotationGrace      how long an old refresh token returns the same successor pair (10 s)
 * @param challengeTtl       sign-in code lifetime; a resend restarts it (10 min)
 * @param maxWrongCodes      wrong sign-in codes that end a challenge (5)
 * @param resendCooldown     minimum time between resends of one challenge (30 s)
 * @param maxResends         resends allowed per challenge (5)
 * @param lockoutThreshold   failed passwords that lock sign-in (5)
 * @param lockoutDuration    how long sign-in stays locked (15 min)
 * @param resetCodeTtl       reset and invitation code lifetime (30 min)
 * @param resetMaxAttempts   wrong reset codes that invalidate it (5)
 * @param resetRequestCooldown minimum time between reset requests for one email (60 s)
 * @param maxResetRequests   reset requests allowed for one email per {@code resetRequestWindow} (5)
 * @param resetRequestWindow the window {@code maxResetRequests} counts in (1 h)
 * @param fixedCode          a code issued instead of random ones, so sign-in and reset can be
 *                           tested without a message provider; {@code local} and {@code dev} only (unset)
 * @param clientTokenMaxPerMinute {@code /auth/client-token} calls allowed per client key per minute, then 429;
 *                           there is no lockout (10)
 */
@ConfigurationProperties("merl.auth")
public record AuthProperties(
        @DefaultValue("30m") Duration accessTokenTtl,
        @DefaultValue("7d") Duration refreshTokenTtl,
        @DefaultValue("10s") Duration rotationGrace,
        @DefaultValue("10m") Duration challengeTtl,
        @DefaultValue("5") int maxWrongCodes,
        @DefaultValue("30s") Duration resendCooldown,
        @DefaultValue("5") int maxResends,
        @DefaultValue("5") int lockoutThreshold,
        @DefaultValue("15m") Duration lockoutDuration,
        @DefaultValue("30m") Duration resetCodeTtl,
        @DefaultValue("5") int resetMaxAttempts,
        @DefaultValue("60s") Duration resetRequestCooldown,
        @DefaultValue("5") int maxResetRequests,
        @DefaultValue("1h") Duration resetRequestWindow,
        String fixedCode,
        @DefaultValue("10") int clientTokenMaxPerMinute) {
}
