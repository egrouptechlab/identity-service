package com.egroup.creawmerl.shared.dto;

import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;
import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * The response envelope every HTTP channel uses: {@code { resultCode, success, message, data }},
 * plus {@code errorCode} and {@code errors} on failures only.
 *
 * <ul>
 *     <li>{@code data} is always written, as {@code null} on errors and on successes with no
 *     payload (e.g. {@code /auth/otp/resend}).</li>
 *     <li>{@code message} is shown to the user, so it must be safe to display.</li>
 * </ul>
 */
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class ResponseDto {

    private final int resultCode;

    private final boolean success;

    private final String message;

    private final Object data;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final ErrorCode errorCode;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final List<FieldErrorDto> errors;

    /** A success envelope: {@code message} is {@code "OK"}, {@code data} may be {@code null}. */
    public static ResponseDto success(final HttpStatus status, final Object data) {
        return ResponseDto.builder()
                .resultCode(status.value())
                .success(true)
                .message("OK")
                .data(data)
                .build();
    }

    /** A failure envelope: {@code data} is {@code null}; {@code errors} is set for a 422 only. */
    public static ResponseDto failure(final HttpStatus status, final ErrorCode errorCode, final String message,
                                      final List<FieldErrorDto> errors) {
        return ResponseDto.builder()
                .resultCode(status.value())
                .success(false)
                .message(message)
                .errorCode(errorCode)
                .errors(errors)
                .build();
    }
}
