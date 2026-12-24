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
    /** Lifetime of one access token; also capped by its session's own refresh expiry. */
    private Duration accessTokenTtl = Duration.ofMinutes(30);
    /** Absolute lifetime of a session from first login; rotating its refresh token never extends it. */
    private Duration refreshTokenTtl = Duration.ofDays(7);
    /** How long a just-rotated token pair stays retrievable by its spent predecessor, so concurrent refreshes of the same token get the same result. */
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
}
