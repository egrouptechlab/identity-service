package com.egroup.creawmerl.platform.security;

import com.egroup.creawmerl.shared.exception.ServiceUnavailableException;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.shared.util.JsonUtils;
import com.egroup.creawmerl.shared.web.RequestLogContextFilter;
import com.egroup.creawmerl.shared.security.RequestAuthorityResolver;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.util.Optional;

/**
 * Authenticates a request from the opaque session token in the {@code Authorization: Bearer} header.
 * A valid token makes the session's user id the authenticated principal. Permissions are not carried
 * on the token; they come from the request authority resolver.
 *
 * <p>A missing, unknown or expired token leaves the request anonymous, so a protected route answers
 * 401 through the security entry point (SecurityConfig). Rejected tokens are security events: they
 * are logged, never written to {@code audit_logs}. If Redis itself is unreachable the request fails
 * with 503, built by GlobalExceptionHandler, rather than a misleading 401, which would sign the
 * user out.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HeaderAuthFilter extends OncePerRequestFilter {

    public static final String BEARER_PREFIX = "Bearer ";

    static final String UNAVAILABLE_MESSAGE = "The service is temporarily unavailable. Please try again.";

    private final RedisUtil redis;
    private final RequestAuthorityResolver authorityResolver;
    /** Spring MVC's resolver, so errors raised here get the same envelope as controller errors (GlobalExceptionHandler). */
    private final HandlerExceptionResolver handlerExceptionResolver;

    /** Looks the token up and, if it names a live session, authenticates the request; always continues the chain. */
    @Override
    protected void doFilterInternal(@NonNull final HttpServletRequest request, @NonNull final HttpServletResponse response, @NonNull final FilterChain filterChain) throws IOException, ServletException {

        String token = extractToken(request);

        if (token != null) {
            Optional<AccessSession> session;
            try {
                session = lookUp(token);
            } catch (DataAccessException e) {
                log.error("[AUTH][HeaderAuthFilter] session store unavailable: cause={}", e.getClass().getName());
                handlerExceptionResolver.resolveException(request, response, null, new ServiceUnavailableException(UNAVAILABLE_MESSAGE, e));
                return;
            }
            try {
                session.ifPresent(stored -> setSecurityContext(stored, request));
            } catch (DataAccessException e) {
                handlerExceptionResolver.resolveException(request, response, null, new ServiceUnavailableException(UNAVAILABLE_MESSAGE, e));
                return;
            }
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
     * Looks the token up in Redis by its hash; only hashes of tokens are stored. The raw token
     * is never logged, since it is the bearer credential itself. Empty when the token is unknown,
     * expired, unreadable or its session family has been revoked.
     */
    private Optional<AccessSession> lookUp(final String token) {
        String sessionJson = redis.get(RedisKeys.accessSession(Hashing.hashSha256(token)));

        if (sessionJson == null || sessionJson.isEmpty()) {
            log.info("[AUTH][HeaderAuthFilter] access token rejected: not found or expired");
            return Optional.empty();
        }

        Optional<AccessSession> session = JsonUtils.fromJson(sessionJson, AccessSession.class)
                .filter(stored -> stored.userId() != null && stored.familyId() != null);
        if (session.isEmpty()) {
            log.warn("[AUTH][HeaderAuthFilter] access token rejected: unreadable session");
            return session;
        }
        // A revoked family (logout, password reset, disabled user, refresh reuse) ends all its tokens.
        if (redis.get(RedisKeys.sessionFamily(session.get().familyId())) == null) {
            log.info("[AUTH][HeaderAuthFilter] access token rejected: session revoked");
            return Optional.empty();
        }
        return session;
    }

    /**
     * Sets the Spring Security context with the authenticated user's id and permission codes.
     */
    private void setSecurityContext(final AccessSession session, final HttpServletRequest request) {
        var authorities = authorityResolver.resolveAuthorityCodesForRequest(session.userId(), request).stream()
                .map(SimpleGrantedAuthority::new).toList();
        var authentication = new UsernamePasswordAuthenticationToken(session.userId(), null, authorities);
        authentication.setDetails(session);

        SecurityContextHolder.getContext().setAuthentication(authentication);
        MDC.put(RequestLogContextFilter.USER_ID, String.valueOf(session.userId()));
    }
}
