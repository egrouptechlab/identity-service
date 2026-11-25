package com.stride.onboarding.shared.security;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.onboarding.shared.dto.AccessSession;
import com.stride.onboarding.shared.exception.ServiceUnavailableException;
import com.stride.onboarding.shared.redis.RedisKeys;
import com.stride.onboarding.shared.redis.RedisUtil;
import com.stride.onboarding.shared.util.Hashing;
import com.stride.onboarding.shared.util.UserMessages;
import com.stride.onboarding.shared.web.ApiExceptionWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates a request from the opaque session token in the {@code Authorization: Bearer}
 * header. A valid token makes the session's principal the authenticated one; authority codes are
 * not carried on the token, they come from {@link RequestAuthorityResolver}.
 *
 * <p>A missing, unknown or expired token leaves the request anonymous, so a protected route
 * answers 401 through {@code SecurityConfig}'s entry point. If Redis itself is unreachable the
 * request fails with 503 rather than a misleading 401, which would sign the caller out.</p>
 *
 * <p><b>Not a {@code @Component}.</b> {@code SecurityConfig} builds it with a plain {@code @Bean}
 * method instead: a bare {@code @Component} here is a component-scanned {@code Filter} bean, and
 * {@code @WebMvcTest} auto-registers every such bean into every slice regardless of {@code @Import}
 * — including MERL's own slice tests, which don't provide this filter's dependencies (Redis,
 * etc.) and would fail to build it. A {@code @Bean} method inside a plain, non-{@code Controller}/
 * {@code ControllerAdvice} {@code @Configuration} class isn't swept in that way.</p>
 */
@Slf4j
@RequiredArgsConstructor
public class HeaderAuthFilter extends OncePerRequestFilter {

    public static final String BEARER_PREFIX = "Bearer ";

    private final RedisUtil redis;
    private final RequestAuthorityResolver authorityResolver;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(@NonNull final HttpServletRequest request, @NonNull final HttpServletResponse response,
                                     @NonNull final FilterChain filterChain) throws IOException, ServletException {
        String token = extractToken(request);

        if (token != null) {
            Optional<AccessSession> session;
            try {
                session = lookUp(token);
            } catch (DataAccessException e) {
                log.error("[AUTH][HeaderAuthFilter] session store unavailable: cause={}", e.getClass().getName());
                // Written directly, not through HandlerExceptionResolver with a null handler: that
                // only reaches unscoped @ControllerAdvice beans, and MERL's unscoped advice would
                // answer with a generic 500 instead of this 503.
                ApiExceptionWriter.write(response, objectMapper, new ServiceUnavailableException(UserMessages.SERVICE_UNAVAILABLE, e));
                return;
            }
            session.ifPresent(stored -> setSecurityContext(stored, request));
        }

        filterChain.doFilter(request, response);
    }

    /** The token after {@code "Bearer "}, or {@code null} when the header is missing or malformed. */
    private String extractToken(final HttpServletRequest request) {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith(BEARER_PREFIX) && authHeader.length() > BEARER_PREFIX.length()) {
            return authHeader.substring(BEARER_PREFIX.length());
        }
        return null;
    }

    /**
     * Looks the token up in Redis by its hash; only hashes of tokens are stored, and the raw
     * token is never logged. Empty when the token is unknown, expired, unreadable, or its session
     * family has been revoked.
     */
    private Optional<AccessSession> lookUp(final String token) {
        String sessionJson = redis.get(RedisKeys.accessSession(Hashing.hashSha256(token)));
        if (sessionJson == null || sessionJson.isEmpty()) {
            log.info("[AUTH][HeaderAuthFilter] access token rejected: not found or expired");
            return Optional.empty();
        }

        AccessSession session = readSession(sessionJson);
        if (session == null) {
            log.warn("[AUTH][HeaderAuthFilter] access token rejected: unreadable session");
            return Optional.empty();
        }
        // Defense in depth: a differently-shaped session JSON (e.g. MERL's own, written to the
        // same `auth:access:` prefix) could otherwise parse as a valid-looking AccessSession with
        // principalType=null, principalId=0 and authenticate as X-User-Id: 0.
        if (session.principalType() == null || session.principalId() <= 0) {
            log.warn("[AUTH][HeaderAuthFilter] access token rejected: unreadable session");
            return Optional.empty();
        }
        // A revoked family (logout, a disabled account, token reuse) ends all its tokens.
        if (redis.get(RedisKeys.sessionFamily(session.familyId())) == null) {
            log.info("[AUTH][HeaderAuthFilter] access token rejected: session revoked");
            return Optional.empty();
        }
        return Optional.of(session);
    }

    private AccessSession readSession(final String sessionJson) {
        try {
            return objectMapper.readValue(sessionJson, AccessSession.class);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private void setSecurityContext(final AccessSession session, final HttpServletRequest request) {
        var authorities = authorityResolver.resolveAuthorityCodesForRequest(session, request).stream()
                .map(SimpleGrantedAuthority::new).toList();
        var authentication = new UsernamePasswordAuthenticationToken(session, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
