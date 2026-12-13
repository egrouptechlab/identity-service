package com.stride.identity.shared.web;

import com.stride.identity.shared.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import lombok.experimental.UtilityClass;

/** Builds success envelopes. Failures are built by {@link com.stride.identity.shared.exception.GlobalExceptionHandler}. */
@UtilityClass
public class ApiResponses {

    /** A 200 envelope carrying {@code data}, which may be {@code null}. */
    public static <T> ResponseEntity<ApiResponse<T>> ok(final T data) {
        return success(HttpStatus.OK, data);
    }

    /** A 201 envelope for a {@code POST} that created something. */
    public static <T> ResponseEntity<ApiResponse<T>> created(final T data) {
        return success(HttpStatus.CREATED, data);
    }

    private static <T> ResponseEntity<ApiResponse<T>> success(final HttpStatus status, final T data) {
        return ResponseEntity.status(status).body(ApiResponse.success(status, data));
    }
}
