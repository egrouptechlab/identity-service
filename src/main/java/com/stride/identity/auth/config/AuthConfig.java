package com.stride.identity.auth.config;

import com.stride.identity.auth.dto.OtpVerifyRequest;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Central Authentication's password hashing (bcrypt for every password and client secret), and
 * the startup guard on {@code stride.auth.fixed-code}: a fixed sign-in code would make every
 * account's second factor public, so it is refused outside the {@code local} and {@code dev} profiles.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class AuthConfig {

    private final AuthProperties properties;
    private final Environment environment;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @PostConstruct
    void rejectFixedCodeOutsideLocalAndDev() {
        if (!properties.hasFixedCode()) {
            return;
        }
        if (!environment.matchesProfiles("local | dev")) {
            throw new IllegalStateException("stride.auth.fixed-code is only allowed in the local and dev profiles");
        }
        if (!properties.getFixedCode().matches(OtpVerifyRequest.CODE_PATTERN)) {
            throw new IllegalStateException("stride.auth.fixed-code must be 6 digits");
        }
        log.warn("[AUTH][Startup] a fixed one-time code is configured: every sign-in code is the same (local and dev only)");
    }
}
