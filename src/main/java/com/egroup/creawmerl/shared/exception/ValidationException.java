package com.egroup.creawmerl.shared.exception;

import com.egroup.creawmerl.shared.dto.FieldErrorDto;
import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * 422: malformed input, an unknown field or query key, a duplicate unique key, or a broken
 * business rule. Defaults to {@link ErrorCode#VALIDATION_FAILED}; pass a more specific code
 * (e.g. {@code DUPLICATE}, {@code PASSWORD_TOO_WEAK}) when the contract names one.
 */
public class ValidationException extends ApiException {

    public ValidationException(final String message, final List<FieldErrorDto> errors) {
        this(ErrorCode.VALIDATION_FAILED, message, errors);
    }

    public ValidationException(final ErrorCode errorCode, final String message, final List<FieldErrorDto> errors) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, errorCode, message, errors);
    }

    /** A 422 for one invalid field; {@code message} is used for both the envelope and the field. */
    public static ValidationException field(final String field, final String message) {
        return new ValidationException(message, List.of(new FieldErrorDto(field, FieldErrorDto.INVALID, message)));
    }

    /** A 422 {@code DUPLICATE} for a unique value already in use. */
    public static ValidationException duplicate(final String field, final String message) {
        return new ValidationException(ErrorCode.DUPLICATE, message, List.of(new FieldErrorDto(field, FieldErrorDto.DUPLICATE, message)));
    }
}
