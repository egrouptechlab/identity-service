package com.stride.identity.platform.security;

import com.stride.identity.platform.accesscontrol.Permissions;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.UnauthorizedException;
import com.stride.identity.shared.redis.RedisUtil;
import com.stride.identity.shared.util.UserMessages;
import com.stride.identity.shared.web.ApiExceptionWriter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Authentication and authorization: one stateless chain per route prefix ({@code /merchants/**},
 * {@code /identity/**}, {@code /users/**}, {@code /roles}, {@code /audit-logs/**}, {@code /actuator/**}),
 * each authenticating with {@link HeaderAuthFilter}. A new prefix needs its own chain, or its routes
 * reach the controller unauthenticated.
 *
 * <p>Fine-grained permission checks are {@code @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)}
 * on each controller method (the spec's Notes column names the code per route), not a centralised
 * route-to-permission map.</p>
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String ONBOARDING_ROUTES = "/merchants/**";
    private static final String IDENTITY_ROUTES = "/identity/**";
    private static final String USER_ROUTES = "/users/**";
    private static final String ROLE_ROUTES = "/roles";
    private static final String AUDIT_ROUTES = "/audit-logs/**";
    private static final String ACTUATOR_ROUTES = "/actuator/**";
    private static final String[] PUBLIC_ONBOARDING_ROUTES = {};
    private static final String[] PUBLIC_IDENTITY_ROUTES = {"/identity/auth/login", "/identity/auth/refresh",
            "/identity/auth/otp/verify", "/identity/auth/otp/resend",
            "/identity/auth/client-token",
            "/identity/customers/register", "/identity/customers/verify", "/identity/customers/resend-verification"};
    /** The Docker health check and the Prometheus scraper call these without a session. */
    private static final String[] PUBLIC_ACTUATOR_ROUTES = {"/actuator/health", "/actuator/health/liveness",
            "/actuator/health/readiness", "/actuator/info", "/actuator/prometheus"};

    /** Not a {@code @Component} itself — see its class javadoc for why this has to be a plain {@code @Bean}. */
    @Bean
    public HeaderAuthFilter headerAuthFilter(final RedisUtil redis, final RequestAuthorityResolver authorityResolver,
                                              final ObjectMapper objectMapper) {
        return new HeaderAuthFilter(redis, authorityResolver, objectMapper);
    }

    /** {@code /merchants/**}: every route needs a signed-in session; permissions are per route. */
    @Bean
    @Order(1)
    public SecurityFilterChain onboardingFilterChain(final HttpSecurity httpSecurity, final HeaderAuthFilter headerAuthFilter,
                                                     final ObjectMapper objectMapper) throws Exception {
        return buildChain(httpSecurity, ONBOARDING_ROUTES, PUBLIC_ONBOARDING_ROUTES, headerAuthFilter, objectMapper);
    }

    /**
     * {@code /identity/**}: login, refresh and client-token are public; logout,
     * change-password and validate need a session.
     */
    @Bean
    @Order(2)
    public SecurityFilterChain identityAuthFilterChain(final HttpSecurity httpSecurity, final HeaderAuthFilter headerAuthFilter,
                                                       final ObjectMapper objectMapper) throws Exception {
        return buildChain(httpSecurity, IDENTITY_ROUTES, PUBLIC_IDENTITY_ROUTES, headerAuthFilter, objectMapper);
    }

    /** {@code /users/**}: back-office user management; every route needs a session and {@code psp.staff.manage}. */
    @Bean
    @Order(3)
    public SecurityFilterChain userFilterChain(final HttpSecurity httpSecurity, final HeaderAuthFilter headerAuthFilter,
                                               final ObjectMapper objectMapper) throws Exception {
        return buildChain(httpSecurity, USER_ROUTES, new String[0], headerAuthFilter, objectMapper);
    }

    @Bean
    @Order(4)
    public SecurityFilterChain roleFilterChain(final HttpSecurity httpSecurity, final HeaderAuthFilter headerAuthFilter,
                                               final ObjectMapper objectMapper) throws Exception {
        return buildChain(httpSecurity, ROLE_ROUTES, new String[0], headerAuthFilter, objectMapper);
    }

    /** {@code /audit-logs/**}: the read-only audit log; every route needs a session and {@code psp.audit.view}. */
    @Bean
    @Order(5)
    public SecurityFilterChain auditFilterChain(final HttpSecurity httpSecurity, final HeaderAuthFilter headerAuthFilter,
                                                final ObjectMapper objectMapper) throws Exception {
        return buildChain(httpSecurity, AUDIT_ROUTES, new String[0], headerAuthFilter, objectMapper);
    }

    /**
     * {@code /actuator/**}: health, info and Prometheus are public for the health check and the
     * scraper; metrics and per-component health need a session.
     */
    @Bean
    @Order(6)
    public SecurityFilterChain actuatorFilterChain(final HttpSecurity httpSecurity, final HeaderAuthFilter headerAuthFilter,
                                                   final ObjectMapper objectMapper) throws Exception {
        return buildChain(httpSecurity, ACTUATOR_ROUTES, PUBLIC_ACTUATOR_ROUTES, headerAuthFilter, objectMapper);
    }

    /**
     * One stateless chain for {@code routes}. Not signed in -> 401 envelope; signed in without the
     * permission -> 403 envelope. Both are written directly: they happen in the filter chain,
     * before any controller, where {@code GlobalExceptionHandler} doesn't apply.
     */
    private static SecurityFilterChain buildChain(final HttpSecurity httpSecurity, final String routes, final String[] publicRoutes,
                                                  final HeaderAuthFilter headerAuthFilter, final ObjectMapper objectMapper) throws Exception {
        return httpSecurity
                .securityMatcher(routes)
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authz -> {
                    if (publicRoutes.length > 0) {
                        authz.requestMatchers(publicRoutes).permitAll();
                    }
                    authz.anyRequest().authenticated();
                })
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(handling -> handling
                        .accessDeniedHandler((request, response, e) -> ApiExceptionWriter.write(
                                response, objectMapper, new ForbiddenException(UserMessages.NO_PERMISSION)))
                        .authenticationEntryPoint((request, response, e) -> ApiExceptionWriter.write(
                                response, objectMapper, new UnauthorizedException(UserMessages.SESSION_ENDED))))
                .addFilterBefore(headerAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    /**
     * {@link HeaderAuthFilter} runs inside this chain only. As a filter bean, Spring Boot would
     * otherwise also register it as a plain servlet filter outside the chain, on every request.
     */
    @Bean
    public FilterRegistrationBean<HeaderAuthFilter> onboardingHeaderAuthFilterRegistration(final HeaderAuthFilter filter) {
        FilterRegistrationBean<HeaderAuthFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
