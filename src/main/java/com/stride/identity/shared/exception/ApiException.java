package com.stride.identity.shared.exception;

import com.stride.identity.shared.dto.FieldErrorDto;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Base for every error the API reports on purpose. Carries the HTTP status, the optional
 * contract {@code errorCode}, the field errors for a 422, and optional {@code data} returned in
 * the envelope (for example the existing record's id on a duplicate). {@code message} is shown to the
 * user as-is, so it must never contain secrets, contact details or other internal detail.
 *
 * <p>Throw one of the subclasses; {@link GlobalExceptionHandler} turns it into the envelope.</p>
 */
@Getter
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final ErrorCode errorCode;
    private final List<FieldErrorDto> errors;
    private final transient Object data;

    protected ApiException(final HttpStatus status, final ErrorCode errorCode, final String message, final List<FieldErrorDto> errors) {
        this(status, errorCode, message, errors, null);
    }

    /** @param data returned in the envelope's {@code data}; must be safe to show the caller */
    protected ApiException(final HttpStatus status, final ErrorCode errorCode, final String message, final List<FieldErrorDto> errors,
                           final Object data) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
        this.errors = errors == null || errors.isEmpty() ? null : List.copyOf(errors);
        this.data = data;
    }

    /** How long the caller should wait before trying again, sent as {@code Retry-After}; empty by default. */
    public Optional<Duration> getRetryAfter() {
        return Optional.empty();
    }
}
