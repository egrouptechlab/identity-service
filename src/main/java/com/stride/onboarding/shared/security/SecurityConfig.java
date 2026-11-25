package com.stride.onboarding.shared.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.onboarding.shared.exception.ForbiddenException;
import com.stride.onboarding.shared.exception.UnauthorizedException;
import com.stride.onboarding.shared.redis.RedisUtil;
import com.stride.onboarding.shared.util.UserMessages;
import com.stride.onboarding.shared.web.ApiExceptionWriter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Authentication and authorization for onboarding routes only. Scoped with
 * {@code securityMatcher("/merchants/**")} and ordered ahead of everything else, so MERL's own
 * {@code SecurityConfig} (no {@code @Order}, so it defaults to {@code Ordered.LOWEST_PRECEDENCE}
 * and is evaluated last) keeps protecting every route it already does — this chain only ever
 * claims paths MERL's never will. No need to touch MERL's file at all.
 *
 * <p>Fine-grained permission checks are {@code @PreAuthorize(Permissions.CAN_EDIT_MERCHANT)}
 * on each controller method (the spec's Notes column names the code per route), not a centralised
 * route-to-permission map.</p>
 *
 * <p>Named explicitly: {@code com.egroup.creawmerl} has its own {@code SecurityConfig}, scanned
 * into the same application context until foundation part 8 removes it.</p>
 */
@Configuration
@Component("onboardingSecurityConfig")
@EnableMethodSecurity
public class SecurityConfig {

    private static final String ONBOARDING_ROUTES = "/merchants/**";
    private static final String IDENTITY_ROUTES = "/identity/**";
    private static final String[] PUBLIC_ONBOARDING_ROUTES = {};
    private static final String[] PUBLIC_IDENTITY_ROUTES = {"/identity/auth/login", "/identity/auth/refresh"};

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
     * {@code /identity/**}: login and refresh are public (there is no session yet); logout,
     * change-password and validate need a session.
     */
    @Bean
    @Order(2)
    public SecurityFilterChain identityAuthFilterChain(final HttpSecurity httpSecurity, final HeaderAuthFilter headerAuthFilter,
                                                       final ObjectMapper objectMapper) throws Exception {
        return buildChain(httpSecurity, IDENTITY_ROUTES, PUBLIC_IDENTITY_ROUTES, headerAuthFilter, objectMapper);
    }

    /**
     * One stateless chain for {@code routes}. Not signed in -> 401 envelope; signed in without the
     * permission -> 403 envelope. Both are written directly rather than through Spring's exception
     * resolver, because only unscoped {@code @ControllerAdvice} beans are consulted at this point.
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
