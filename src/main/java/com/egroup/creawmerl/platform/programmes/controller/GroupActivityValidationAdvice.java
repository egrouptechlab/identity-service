package com.egroup.creawmerl.platform.programmes.controller;

import com.egroup.creawmerl.shared.dto.FieldErrorDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.GlobalExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

@RestControllerAdvice(assignableTypes = GroupActivityFieldController.class)
@Order(-1)
@RequiredArgsConstructor
public class GroupActivityValidationAdvice {
    private final GlobalExceptionHandler errors;

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ResponseDto> invalidBody(final MethodArgumentNotValidException exception, final HttpServletRequest request) {
        return withSessionCode(errors.handleMethodArgumentNotValid(exception, request));
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ResponseDto> invalidParameters(final HandlerMethodValidationException exception, final HttpServletRequest request) {
        return withSessionCode(errors.handleHandlerMethodValidation(exception, request));
    }

    private ResponseEntity<ResponseDto> withSessionCode(final ResponseEntity<ResponseDto> response) {
        var body = java.util.Objects.requireNonNull(response.getBody());
        if (body.getErrors() != null && body.getErrors().stream()
                .anyMatch(x -> "sessionId".equals(x.field()) && FieldErrorDto.REQUIRED.equals(x.code()))) {
            return ResponseEntity.unprocessableEntity().body(ResponseDto.failure(HttpStatus.UNPROCESSABLE_ENTITY,
                    ErrorCode.SESSION_REQUIRED, "Choose the session for this attendance sheet.", body.getErrors()));
        }
        return response;
    }
}
