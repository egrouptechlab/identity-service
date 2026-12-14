package com.stride.identity.auth.config;

import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Token lifetimes and sign-in lockout settings under {@code stride.auth}. */
@Configuration
@Getter
@Setter
@ConfigurationProperties(prefix = "stride.auth")
public class AuthProperties {
    private Duration accessTokenTtl = Duration.ofMinutes(30);
    private Duration refreshTokenTtl = Duration.ofDays(7);
    private Duration rotationGrace = Duration.ofSeconds(10);
    /** Only machine clients for this deployment's environment may exchange credentials. */
    private String clientEnvironment = "LIVE";
    private int lockoutThreshold = 5;
    private Duration lockoutDuration = Duration.ofMinutes(15);
    /** How long a sign-in code works. */
    private Duration challengeTtl = Duration.ofMinutes(10);
    /** Wrong codes allowed before the challenge is closed. */
    private int maxWrongCodes = 5;
    private Duration resendCooldown = Duration.ofSeconds(30);
    private int maxResends = 5;
    /**
     * A 6-digit code that replaces the random ones, so sign-in can be tested before the message
     * provider is live. Startup fails when it is set outside the {@code local} and {@code dev} profiles.
     */
    private String fixedCode;

    public boolean hasFixedCode() {
        return fixedCode != null && !fixedCode.isBlank();
    }
}
