package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.platform.auth.config.AuthProperties;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.platform.usermanagement.dto.UserAccount;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

/** Shared values for the auth service tests: Task 01's tunables, a fixed clock and accounts. */
final class AuthTestData {

    static final Instant NOW = Instant.parse("2026-10-25T08:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    static final AuthProperties PROPERTIES = new AuthProperties(Duration.ofMinutes(30), Duration.ofDays(7), Duration.ofSeconds(10),
            Duration.ofMinutes(10), 5, Duration.ofSeconds(30), 5, 5, Duration.ofMinutes(15), Duration.ofMinutes(30), 5,
            Duration.ofSeconds(60), 5, Duration.ofHours(1), null, 10);
    static final String CODE = "123456";
    static final String CODE_HASH = "encoded-code";
    static final String PASSWORD = "Str0ng#Passw0rd";

    private AuthTestData() {
    }

    static UserAccount account(final int id, final String status) {
        return new UserAccount(id, "user" + id, "user" + id + "@creaw.org", "0711203344", "password-hash", status, false);
    }

    static UserAccount activeAccount(final int id) {
        return account(id, RecordStatus.ACTIVE.name());
    }
}
