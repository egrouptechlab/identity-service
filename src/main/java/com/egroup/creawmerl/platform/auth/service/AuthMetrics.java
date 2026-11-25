package com.egroup.creawmerl.platform.auth.service;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Counts the security events Task 01 asks operations to monitor (failed sign-ins, lockouts, code
 * failures and rate limits, resets, refresh reuse, disabled accounts) in the {@code merl.auth.events}
 * metric, tagged {@code event=<lower-case name>}, for example {@code event=login_lockout}.
 */
@Component
@RequiredArgsConstructor
public class AuthMetrics {

    /** The events counted; each becomes the {@code event} tag value. */
    public enum AuthEvent {
        LOGIN_FAILED, LOGIN_LOCKED, LOGIN_LOCKOUT,
        OTP_WRONG, OTP_EXHAUSTED, OTP_RESEND_LIMITED,
        REFRESH_REUSE,
        RESET_COMPLETED, RESET_EXHAUSTED, RESET_REQUEST_LIMITED,
        INVITATION_SKIPPED,
        ACCOUNT_DISABLED
    }

    private final MeterRegistry meterRegistry;

    /** Adds one to the counter for {@code event}. */
    public void count(final AuthEvent event) {
        meterRegistry.counter("merl.auth.events", "event", event.name().toLowerCase(Locale.ROOT)).increment();
    }
}
