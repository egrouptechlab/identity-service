package com.egroup.creawmerl.shared.web;

import com.egroup.creawmerl.shared.dto.ResponseDto;
import lombok.experimental.UtilityClass;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Builds success envelopes. Failures are built by {@link GlobalExceptionHandler}. */
@UtilityClass
public class ResponseUtils {

    /** A 200 envelope carrying {@code payload}, which may be {@code null}. */
    public ResponseEntity<ResponseDto> ok(final Object payload) {
        return success(HttpStatus.OK, payload);
    }

    /** A 201 envelope for a {@code POST} that inserted a row. */
    public ResponseEntity<ResponseDto> created(final Object payload) {
        return success(HttpStatus.CREATED, payload);
    }

    private ResponseEntity<ResponseDto> success(final HttpStatus status, final Object payload) {
        return ResponseEntity.status(status).body(ResponseDto.success(status, payload));
    }
}
