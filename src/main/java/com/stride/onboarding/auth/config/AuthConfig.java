package com.stride.onboarding.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Central Authentication's password hashing.
 *
 * <p>The legacy runtime also registers a BCrypt encoder. This one is primary so both runtimes
 * can resolve an unqualified {@link PasswordEncoder} without changing their hashing algorithm.</p>
 */
@Configuration
public class AuthConfig {

    @Bean
    @Primary
    public PasswordEncoder onboardingPasswordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
