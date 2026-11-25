package com.stride.onboarding.shared.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.stride.onboarding.shared.exception.ErrorCode;
import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * The response envelope every route returns: {@code { resultCode, success, message, data }},
 * plus {@code errorCode} and {@code errors} on failures only.
 *
 * <p>{@code data} is always written, as {@code null} on errors and on successes with no payload.
 * {@code message} is shown to the user, so it must never contain secrets or internal detail.</p>
 */
public record ApiResponse<T>(
        int resultCode,
        boolean success,
        String message,
        T data,
        @JsonInclude(JsonInclude.Include.NON_NULL) ErrorCode errorCode,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<FieldErrorDto> errors) {

    public static <T> ApiResponse<T> success(final HttpStatus status, final T data) {
        return new ApiResponse<>(status.value(), true, "OK", data, null, null);
    }

    /** A failure envelope; {@code errors} is set for a 422 field problem only. */
    public static <T> ApiResponse<T> failure(final HttpStatus status, final ErrorCode errorCode, final String message,
                                              final List<FieldErrorDto> errors) {
        return new ApiResponse<>(status.value(), false, message, null, errorCode, errors);
    }
}
