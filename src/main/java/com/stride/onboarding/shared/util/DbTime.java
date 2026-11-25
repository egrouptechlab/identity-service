package com.stride.onboarding.shared.util;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** identity.sql uses DATETIME without fractional seconds; expose the value it can persist. */
public final class DbTime {
    private DbTime() {}
    public static Instant now(Clock clock) {
        return clock.instant().truncatedTo(ChronoUnit.SECONDS);
    }
}
