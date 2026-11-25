package com.egroup.creawmerl.platform.security.config;

import com.egroup.creawmerl.shared.exception.UnauthorizedException;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.platform.security.HeaderAuthFilter;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Authorization for every route, before MVC argument conversion and validation: the public and
 * session routes here, everything else through {@link RoutePermissionManager}.
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final HeaderAuthFilter headerAuthFilter;
    private final RoutePermissionManager routePermissionManager;

    /**
     * Every auth route except {@code /auth/me} and {@code /auth/logout} is public (portal contract,
     * Authentication). The actuator routes are served only on the unpublished management port
     * ({@code management.server.port}), so they are open to the scraper but not to the internet.
     */
    private static final String[] PUBLIC_MATCHERS = {
            "/auth/login",
            "/auth/otp/verify",
            "/auth/otp/resend",
            "/auth/refresh",
            "/auth/client-token",
            "/auth/password-reset/request",
            "/auth/password-reset/verify",
            "/auth/password-reset/confirm",
            "/actuator/health",
            "/actuator/health/liveness",
            "/actuator/health/readiness",
            "/actuator/info",
            "/actuator/prometheus",
            // Spring's error dispatch, for errors raised outside controllers.
            "/error"
    };

    @Bean
    public SecurityFilterChain filterChain(final HttpSecurity httpSecurity, final HandlerExceptionResolver handlerExceptionResolver) throws Exception {
        return httpSecurity
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authz -> authz
                        .requestMatchers(PUBLIC_MATCHERS).permitAll()
                        // Every signed-in client needs its own profile and the reference data.
                        .requestMatchers("/auth/me", "/auth/logout", "/references").authenticated()
                        .anyRequest().access(routePermissionManager))
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Not signed in → 401 envelope (never 403), built by GlobalExceptionHandler like any other error.
                .exceptionHandling(handling -> handling
                        .accessDeniedHandler((request, response, e) -> handlerExceptionResolver.resolveException(
                                request, response, null, new ForbiddenException(UserMessages.NO_PERMISSION)))
                        .authenticationEntryPoint((request, response, e) -> handlerExceptionResolver.resolveException(
                                request, response, null, new UnauthorizedException(UserMessages.SESSION_ENDED))))
                .addFilterBefore(headerAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    /**
     * {@link HeaderAuthFilter} runs inside the security chain only. As a filter bean, Spring Boot
     * would otherwise also register it as a plain servlet filter outside the chain.
     */
    @Bean
    public FilterRegistrationBean<HeaderAuthFilter> headerAuthFilterRegistration(final HeaderAuthFilter filter) {
        FilterRegistrationBean<HeaderAuthFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    /** Hashes passwords and one-time codes (salted, so never used to look an entry up; see {@code Hashing}). */
    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
