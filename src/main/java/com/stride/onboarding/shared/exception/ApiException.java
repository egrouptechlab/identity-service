package com.stride.onboarding.shared.exception;

import com.stride.onboarding.shared.dto.FieldErrorDto;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * Base for every error the API reports on purpose. Carries the HTTP status, the optional
 * contract {@code errorCode}, and the field errors for a 422. {@code message} is shown to the
 * user as-is, so it must never contain secrets, contact details or other internal detail.
 *
 * <p>Throw one of the subclasses; {@link GlobalExceptionHandler} turns it into the envelope.</p>
 */
@Getter
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final ErrorCode errorCode;
    private final List<FieldErrorDto> errors;

    protected ApiException(final HttpStatus status, final ErrorCode errorCode, final String message, final List<FieldErrorDto> errors) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
        this.errors = errors == null || errors.isEmpty() ? null : List.copyOf(errors);
    }
}
