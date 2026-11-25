package com.stride.onboarding.shared.exception;

import com.stride.onboarding.shared.dto.FieldErrorDto;
import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * 422: malformed input, a broken business rule, or a duplicate unique key. Defaults to
 * {@link ErrorCode#VALIDATION}; pass a more specific code (e.g. {@code DUPLICATE}, a feature
 * code such as {@code KYB_BLOCKED}) when the spec names one for the rule being enforced.
 */
public class ValidationException extends ApiException {

    public ValidationException(final String message, final List<FieldErrorDto> errors) {
        this(ErrorCode.VALIDATION, message, errors);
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
