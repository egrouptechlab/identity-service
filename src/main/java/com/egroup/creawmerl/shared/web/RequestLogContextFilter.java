package com.egroup.creawmerl.shared.web;

import com.egroup.creawmerl.shared.config.LoggingConfig;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Gives every log line of a request the same {@code requestId}, so one flow can be followed through the
 * logs. The id is the caller's {@code X-Request-Id} when it is a safe token, otherwise a new one, and is
 * echoed in the response so a client can quote it. {@code HeaderAuthFilter} adds {@code userId} once the
 * caller is known.
 *
 * <p>Requests are not logged one by one; only those slower than {@code merl.logging.slow-request-ms} are,
 * by route template and status, never by path or query, which can carry ids and search text.</p>
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLogContextFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String REQUEST_ID = "requestId";
    public static final String USER_ID = "userId";

    private static final Pattern SAFE_REQUEST_ID = Pattern.compile("[A-Za-z0-9-]{8,64}");

    private final long slowRequestMs;

    public RequestLogContextFilter(final LoggingConfig config) {
        this.slowRequestMs = config.getSlowRequestMs();
    }

    @Override
    protected void doFilterInternal(@NonNull final HttpServletRequest request, @NonNull final HttpServletResponse response,
                                    @NonNull final FilterChain filterChain) throws ServletException, IOException {
        String requestId = resolveRequestId(request.getHeader(REQUEST_ID_HEADER));
        MDC.put(REQUEST_ID, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);
        long startedAt = System.nanoTime();
        try {
            filterChain.doFilter(request, response);
        } finally {
            logIfSlow(request, response, (System.nanoTime() - startedAt) / 1_000_000);
            MDC.clear();
        }
    }

    private void logIfSlow(final HttpServletRequest request, final HttpServletResponse response, final long durationMs) {
        if (durationMs < slowRequestMs) return;
        Object route = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        log.warn("[API][Slow] request took longer than expected: method={}, route={}, status={}, durationMs={}",
                request.getMethod(), route, response.getStatus(), durationMs);
    }

    private static String resolveRequestId(final String sent) {
        return sent != null && SAFE_REQUEST_ID.matcher(sent).matches() ? sent : UUID.randomUUID().toString();
    }
}
