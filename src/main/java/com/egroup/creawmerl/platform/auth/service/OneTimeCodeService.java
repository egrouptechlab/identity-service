package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.platform.auth.config.AuthProperties;
import lombok.extern.slf4j.Slf4j;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Generates 6-digit sign-in and reset codes and stores them as BCrypt hashes, like passwords. Each
 * hash is kept under its own challenge or email key, so a code only works where it was issued.
 *
 * <p>On a developer machine and the development server {@code merl.auth.fixed-code} replaces the
 * random codes, so sign-in and reset can be tested before a message provider exists. In production
 * it would let anyone reset any account, so startup fails if it is set outside the {@code local}
 * and {@code dev} profiles.</p>
 */
@Slf4j
@Component
public class OneTimeCodeService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final PasswordEncoder passwordEncoder;
    private final String fixedCode;

    public OneTimeCodeService(final PasswordEncoder passwordEncoder, final AuthProperties properties, final Environment environment) {
        if (properties.fixedCode() != null && !environment.matchesProfiles("local | dev")) {
            throw new IllegalStateException("merl.auth.fixed-code is only allowed in the local and dev profiles");
        }
        if (properties.fixedCode() != null && !properties.fixedCode().matches(ValidationPatterns.SIX_DIGIT_CODE)) {
            throw new IllegalStateException("merl.auth.fixed-code must be 6 digits, like every code the API accepts");
        }
        this.passwordEncoder = passwordEncoder;
        this.fixedCode = properties.fixedCode();
        if (fixedCode != null) {
            log.warn("[AUTH][Startup] a fixed one-time code is configured: every code sent is the same (local and dev only)");
        }
    }

    /** A uniformly random code, zero-padded to 6 digits; the fixed code when one is configured. */
    public String generateCode() {
        return fixedCode != null ? fixedCode : "%06d".formatted(RANDOM.nextInt(1_000_000));
    }

    /** The BCrypt hash to store for {@code code}; never store the code itself. */
    public String encode(final String code) {
        return passwordEncoder.encode(code);
    }

    /** Whether {@code code} is the one {@code storedHash} was made from; {@code false} if either is null. */
    public boolean matches(final String code, final String storedHash) {
        return code != null && storedHash != null && passwordEncoder.matches(code, storedHash);
    }
}
