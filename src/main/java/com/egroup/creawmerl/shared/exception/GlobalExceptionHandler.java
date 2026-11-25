package com.egroup.creawmerl.shared.exception;

import com.egroup.creawmerl.shared.dto.FieldErrorDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.fasterxml.jackson.databind.introspect.BeanPropertyDefinition;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.event.Level;
import org.springframework.web.servlet.HandlerMapping;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

/**
 * Turns every exception that reaches a controller into the contract envelope, with the
 * contract's status codes: 401, 403, 404, 410, 422, 423 and 429 come from {@link ApiException}s
 * thrown on purpose; framework input errors become 422; anything unexpected becomes a 500 with
 * a generic message.
 *
 * <p><b>Logging.</b> Only {@link ApiException} messages are logged, because they are written to
 * be shown to users. Framework and driver messages can echo request data (a JSON value, a
 * duplicate email in a MySQL error), so for those only the exception class names are logged.
 * Every line names the method and route template, never the path. Levels:</p>
 * <ul>
 *     <li>{@code ERROR}: 5xx, a failure the caller can't fix.</li>
 *     <li>{@code WARN}: a refused action (403) outside sign-in, a lockout (423), a rate limit (429), a
 *     {@code clientId} replayed for a different record, and a duplicate key no service check caught
 *     (a race between two requests).</li>
 *     <li>{@code INFO}: everything else: 401 (a session ended), 404, 422, and the 403s of sign-in,
 *     which the contract uses for a wrong password or code.</li>
 * </ul>
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    /** MySQL's error number for a duplicate unique key. */
    private static final int MYSQL_DUPLICATE_KEY = 1062;

    /** Sign-in and password reset answer a wrong password or code with 403; that is a user error, not a refusal. */
    private static final String SIGN_IN_ROUTES = "/auth/";
    private static final String CLIENT_ID = "clientId";
    private static final String UNMATCHED = "unmatched";

    private final ObjectMapper objectMapper;

    /** Renders an intentional error with its own status, code and field errors; a 5xx also logs its cause. */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ResponseDto> handleApiException(final ApiException exception, final HttpServletRequest request) {
        HttpStatus status = exception.getStatus();
        String route = routeOf(request);
        if (status.is5xxServerError()) {
            log.error("[API][Error] status={}, errorCode={}, method={}, route={}, message={}, cause={}", status.value(), exception.getErrorCode(),
                    request.getMethod(), route, exception.getMessage(), describeWithoutMessages(exception.getCause()));
        } else {
            log.atLevel(levelFor(exception, route)).log("[API][Error] status={}, errorCode={}, method={}, route={}, message={}",
                    status.value(), exception.getErrorCode(), request.getMethod(), route, exception.getMessage());
        }

        ResponseEntity.BodyBuilder builder = ResponseEntity.status(status);
        if (exception instanceof RateLimitedException rateLimited && rateLimited.getRetryAfterSeconds() > 0) {
            builder.header(HttpHeaders.RETRY_AFTER, String.valueOf(rateLimited.getRetryAfterSeconds()));
        }
        return builder.body(ResponseDto.failure(status, exception.getErrorCode(), exception.getMessage(), exception.getErrors()));
    }

    /**
     * Unreadable bodies: malformed JSON, an unknown field (strict JSON), or a value of the wrong
     * type. Unknown and mistyped fields are named in {@code errors}.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ResponseDto> handleNotReadable(final HttpMessageNotReadableException exception, final HttpServletRequest request) {
        Throwable cause = exception.getCause();
        List<FieldErrorDto> errors = null;

        if (cause instanceof UnrecognizedPropertyException unknown) {
            errors = List.of(new FieldErrorDto(toFieldPath(unknown), FieldErrorDto.UNKNOWN_FIELD, "This field is not accepted."));
        } else if (cause instanceof InvalidFormatException invalid && invalid.getTargetType() != null && invalid.getTargetType().isEnum()
                && !invalid.getPath().isEmpty()) {
            errors = List.of(new FieldErrorDto(toFieldPath(invalid), FieldErrorDto.INVALID, listAllowedValues(invalid.getTargetType())));
        } else if (cause instanceof MismatchedInputException mismatched && !mismatched.getPath().isEmpty()) {
            errors = List.of(new FieldErrorDto(toFieldPath(mismatched), FieldErrorDto.INVALID, UserMessages.WRONG_TYPE_OR_FORMAT));
        }

        log.info("[API][Error] status=422, unreadable body: method={}, route={}, cause={}", request.getMethod(), routeOf(request), describeWithoutMessages(cause));
        String message = errors == null ? "The request body is not valid JSON." : UserMessages.INVALID_INPUT;
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.VALIDATION_FAILED, message, errors);
    }

    /** Bean-validation failures on a request body or {@code @ModelAttribute}, one field error each. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ResponseDto> handleMethodArgumentNotValid(final MethodArgumentNotValidException exception, final HttpServletRequest request) {
        List<FieldErrorDto> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldErrorDto(toClientFieldName(exception.getParameter(), error), toFieldCode(error), error.getDefaultMessage()))
                .toList();
        log.info("[API][Error] status=422, invalid fields: method={}, route={}, fields={}", request.getMethod(), routeOf(request), errors.stream().map(FieldErrorDto::field).toList());
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.VALIDATION_FAILED, UserMessages.INVALID_INPUT, errors);
    }

    /**
     * Validation failures on single parameters ({@code @RequestParam}, {@code @PathVariable}). When the method also
     * has such a constraint, Spring reports a {@code @Valid} body's failures here too, one field error each.
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ResponseDto> handleHandlerMethodValidation(final HandlerMethodValidationException exception, final HttpServletRequest request) {
        List<FieldErrorDto> errors = exception.getParameterValidationResults().stream()
                .flatMap(result -> result instanceof ParameterErrors bodyErrors
                        ? bodyErrors.getFieldErrors().stream()
                                .map(error -> new FieldErrorDto(toClientFieldName(result.getMethodParameter(), error), toFieldCode(error), error.getDefaultMessage()))
                        : result.getResolvableErrors().stream()
                                .map(error -> new FieldErrorDto(result.getMethodParameter().getParameterName(), FieldErrorDto.INVALID, error.getDefaultMessage())))
                .toList();
        log.info("[API][Error] status=422, invalid parameters: method={}, route={}, parameters={}", request.getMethod(), routeOf(request), errors.stream().map(FieldErrorDto::field).toList());
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.VALIDATION_FAILED, UserMessages.INVALID_INPUT, errors);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ResponseDto> handleMissingParameter(final MissingServletRequestParameterException exception) {
        var errors = List.of(new FieldErrorDto(exception.getParameterName(), FieldErrorDto.REQUIRED, "This value is required."));
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.VALIDATION_FAILED, UserMessages.INVALID_INPUT, errors);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ResponseDto> handleTypeMismatch(final MethodArgumentTypeMismatchException exception) {
        var errors = List.of(new FieldErrorDto(exception.getName(), FieldErrorDto.INVALID, UserMessages.WRONG_TYPE_OR_FORMAT));
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.VALIDATION_FAILED, UserMessages.INVALID_INPUT, errors);
    }

    /** The contract has no 405: an unsupported method on a known route is a malformed request (422). */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ResponseDto> handleMethodNotSupported(final HttpRequestMethodNotSupportedException exception) {
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.VALIDATION_FAILED, "This method is not supported on this route.", null);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ResponseDto> handleMediaTypeNotSupported(final HttpMediaTypeNotSupportedException exception) {
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.VALIDATION_FAILED, "The request body must be JSON.", null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ResponseDto> handleNoResource(final NoResourceFoundException exception) {
        return respond(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, UserMessages.NOT_FOUND, null);
    }

    /**
     * A unique-key clash that a service did not catch first becomes the contract's 422
     * {@code DUPLICATE}. Any other integrity failure is a bug and is reported as a 500.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ResponseDto> handleDataIntegrityViolation(final DataIntegrityViolationException exception, final HttpServletRequest request) {
        if (exception.getMostSpecificCause() instanceof SQLException sql && sql.getErrorCode() == MYSQL_DUPLICATE_KEY) {
            log.warn("[API][Error] status=422, duplicate key no service check caught, likely two requests at once: method={}, route={}",
                    request.getMethod(), routeOf(request));
            return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.DUPLICATE, "A record with these values already exists.", null);
        }
        return handleUnexpected(exception, request);
    }

    /** The catch-all: a generic 500, with only exception class names logged. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ResponseDto> handleUnexpected(final Exception exception, final HttpServletRequest request) {
        log.error("[API][Error] status=500, unexpected exception: method={}, route={}, cause={}",
                request.getMethod(), routeOf(request), describeWithoutMessages(exception));
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR, UserMessages.SOMETHING_WENT_WRONG, null);
    }

    /** The level an {@link ApiException} below 500 is logged at (class comment). */
    static Level levelFor(final ApiException exception, final String route) {
        HttpStatus status = exception.getStatus();
        if (status == HttpStatus.LOCKED || status == HttpStatus.TOO_MANY_REQUESTS) return Level.WARN;
        if (status == HttpStatus.FORBIDDEN) return route.startsWith(SIGN_IN_ROUTES) ? Level.INFO : Level.WARN;
        if (isReplayOfAnotherRecord(exception)) return Level.WARN;
        return Level.INFO;
    }

    /** A {@code clientId} the app already used for a different record: a device bug or a forged request. */
    private static boolean isReplayOfAnotherRecord(final ApiException exception) {
        return exception.getErrorCode() == ErrorCode.DUPLICATE && exception.getErrors() != null
                && exception.getErrors().stream().anyMatch(error -> CLIENT_ID.equals(error.field()));
    }

    /** The matched route template ({@code /referrals/{referralId}}), or {@code unmatched} before routing. */
    private static String routeOf(final HttpServletRequest request) {
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        return pattern == null ? UNMATCHED : pattern.toString();
    }

    private ResponseEntity<ResponseDto> respond(final HttpStatus status, final ErrorCode errorCode, final String message, final List<FieldErrorDto> errors) {
        return ResponseEntity.status(status).body(ResponseDto.failure(status, errorCode, message, errors));
    }

    /** "Use ACTIVE or INACTIVE.": the enum's values as the client sends them. */
    private String listAllowedValues(final Class<?> enumType) {
        List<String> values = Arrays.stream(enumType.getEnumConstants()).map(value -> objectMapper.convertValue(value, String.class)).toList();
        String allowed = values.size() == 1 ? values.getFirst()
                : String.join(", ", values.subList(0, values.size() - 1)) + " or " + values.getLast();
        return "Use " + allowed + ".";
    }

    /** {@code members[2].name}-style path of the field a Jackson error points at. */
    private static String toFieldPath(final JsonMappingException exception) {
        StringBuilder path = new StringBuilder();
        for (JsonMappingException.Reference ref : exception.getPath()) {
            if (ref.getFieldName() != null) {
                if (!path.isEmpty()) path.append('.');
                path.append(ref.getFieldName());
            } else if (ref.getIndex() >= 0) {
                path.append('[').append(ref.getIndex()).append(']');
            }
        }
        return path.toString();
    }

    /**
     * The name the client sent for {@code error}'s field. For a request body that is the JSON
     * property ({@code first_name}, {@code is_deleted}), not the Java one ({@code firstName},
     * {@code deleted}); query parameters keep their Java names.
     */
    private String toClientFieldName(final org.springframework.core.MethodParameter parameter, final FieldError error) {
        if (!parameter.hasParameterAnnotation(RequestBody.class)) {
            return error.getField();
        }
        JavaType bodyType = objectMapper.constructType(parameter.getGenericParameterType());
        return objectMapper.getDeserializationConfig().introspect(bodyType).findProperties().stream()
                .filter(property -> property.getInternalName().equals(error.getField()))
                .map(BeanPropertyDefinition::getName)
                .findFirst()
                .orElse(error.getField());
    }

    /** Maps a bean-validation constraint to the contract's field code. */
    private static String toFieldCode(final FieldError error) {
        String constraint = error.getCode();
        if (constraint == null) return FieldErrorDto.INVALID;
        return switch (constraint) {
            case "NotNull", "NotBlank", "NotEmpty" -> FieldErrorDto.REQUIRED;
            case "Size", "Length" -> FieldErrorDto.TOO_LONG;
            default -> FieldErrorDto.INVALID;
        };
    }

    /**
     * Exception class chain and the throwing frame, without any messages, so request data in a
     * framework or driver message never reaches the logs.
     */
    static String describeWithoutMessages(final Throwable throwable) {
        if (throwable == null) return "none";
        StringBuilder out = new StringBuilder();
        Throwable current = throwable;
        int depth = 0;
        while (current != null && depth++ < 6) {
            if (!out.isEmpty()) out.append(" <- ");
            out.append(current.getClass().getName());
            StackTraceElement[] frames = current.getStackTrace();
            if (frames.length > 0) out.append(" at ").append(frames[0]);
            current = current.getCause() == current ? null : current.getCause();
        }
        return out.toString();
    }
}
