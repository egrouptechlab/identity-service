package com.stride.identity.shared.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.exception.ApiException;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import lombok.experimental.UtilityClass;

/**
 * Writes the {@link ApiResponse} failure envelope straight to the servlet response, for the few
 * places that refuse a request in the filter chain, before any controller runs: Spring Security's
 * entry point and access-denied handlers, and {@code HeaderAuthFilter}.
 * {@link com.stride.identity.shared.exception.GlobalExceptionHandler} only applies once a
 * controller is being called, so these write the envelope themselves.
 */
@UtilityClass
public class ApiExceptionWriter {

    /** Writes {@code exception}'s status and {@link ApiResponse} envelope directly to {@code response}. */
    public static void write(final HttpServletResponse response, final ObjectMapper objectMapper, final ApiException exception) throws IOException {
        response.setStatus(exception.getStatus().value());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(
                ApiResponse.failure(exception.getStatus(), exception.getErrorCode(), exception.getMessage(), exception.getErrors())));
    }
}
