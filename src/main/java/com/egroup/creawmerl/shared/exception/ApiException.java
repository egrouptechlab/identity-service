package com.egroup.creawmerl.shared.exception;

import com.egroup.creawmerl.shared.dto.FieldErrorDto;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * Base for every error the API reports on purpose. It carries the HTTP status, the optional
 * contract {@code errorCode}, the field errors for a 422, and a {@code message} that is shown to
 * the user as-is, so it must never contain secrets, contact details or whether an account exists.
 *
 * <p>Throw one of the subclasses; {@code GlobalExceptionHandler} turns it into the envelope.</p>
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
