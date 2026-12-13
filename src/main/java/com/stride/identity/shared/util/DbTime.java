package com.stride.identity.shared.util;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.experimental.UtilityClass;

/** identity.sql uses DATETIME without fractional seconds; expose the value it can persist. */
@UtilityClass
public class DbTime {
    public static Instant now(Clock clock) {
        return clock.instant().truncatedTo(ChronoUnit.SECONDS);
    }
}
