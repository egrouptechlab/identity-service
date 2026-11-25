package com.stride.onboarding.shared.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.onboarding.shared.dto.ApiResponse;
import com.stride.onboarding.shared.exception.ApiException;
import jakarta.servlet.http.HttpServletResponse;
import lombok.experimental.UtilityClass;

import java.io.IOException;

/**
 * Writes the onboarding {@link ApiResponse} failure envelope straight to the servlet response,
 * for the few call sites that raise an {@link ApiException} outside a controller method -- Spring
 * Security's entry point/access-denied handlers and {@code HeaderAuthFilter} -- and so can't go
 * through {@link com.stride.onboarding.shared.exception.GlobalExceptionHandler}.
 *
 * <p>Those call sites used to hand the exception to the framework's {@code
 * HandlerExceptionResolver} with a {@code null} handler. With no handler, Spring Security only
 * consults {@code @ControllerAdvice} beans that have no package scope; the onboarding handler is
 * scoped to {@code basePackages = "com.stride.onboarding"}, so it was skipped and MERL's unscoped
 * advice answered instead -- with a generic 500, since it doesn't know this module's exceptions.
 * Writing the envelope directly here has no dependency on any {@code @ControllerAdvice}
 * resolution at all.</p>
 */
@UtilityClass
public class ApiExceptionWriter {

    /** Writes {@code exception}'s status and {@link ApiResponse} envelope directly to {@code response}. */
    public void write(final HttpServletResponse response, final ObjectMapper objectMapper, final ApiException exception) throws IOException {
        response.setStatus(exception.getStatus().value());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(
                ApiResponse.failure(exception.getStatus(), exception.getErrorCode(), exception.getMessage(), exception.getErrors())));
    }
}
