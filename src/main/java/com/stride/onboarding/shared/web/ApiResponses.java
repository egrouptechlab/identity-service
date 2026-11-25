package com.stride.onboarding.shared.web;

import com.stride.onboarding.shared.dto.ApiResponse;
import lombok.experimental.UtilityClass;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Builds success envelopes. Failures are built by {@link com.stride.onboarding.shared.exception.GlobalExceptionHandler}. */
@UtilityClass
public class ApiResponses {

    /** A 200 envelope carrying {@code data}, which may be {@code null}. */
    public <T> ResponseEntity<ApiResponse<T>> ok(final T data) {
        return success(HttpStatus.OK, data);
    }

    /** A 201 envelope for a {@code POST} that created something. */
    public <T> ResponseEntity<ApiResponse<T>> created(final T data) {
        return success(HttpStatus.CREATED, data);
    }

    private <T> ResponseEntity<ApiResponse<T>> success(final HttpStatus status, final T data) {
        return ResponseEntity.status(status).body(ApiResponse.success(status, data));
    }
}
