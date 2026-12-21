package com.stride.identity.shared.exception;

import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.dto.FieldErrorDto;
import com.stride.identity.shared.util.UserMessages;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.fasterxml.jackson.databind.introspect.BeanPropertyDefinition;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import java.util.Arrays;
import java.util.List;

/**
 * Turns every exception that reaches a controller into the contract envelope ({@code
 * references/api-conventions.md}'s status/{@code errorCode} table): {@link ApiException}s thrown
 * on purpose carry their own status and code; framework input errors become 422; anything
 * unexpected becomes a 500 with a generic message, logged with full detail server-side only.
 *
 * <p>Only {@link ApiException} messages are logged at INFO/WARN, because they are written to be
 * shown to users. Framework and driver messages can echo request data, so for those only the
 * exception class name is logged, never the message.</p>
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private static final String UNMATCHED = "unmatched";

    private final ObjectMapper objectMapper;

    /** Renders an intentional error with its own status and code; a 5xx also logs at ERROR. */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiResponse<Object>> handleApiException(ApiException exception, HttpServletRequest request) {
        HttpStatus status = exception.getStatus();
        if (status.is5xxServerError()) {
            log.error("[API][Error] status={}, errorCode={}, method={}, route={}, message={}",
                    status.value(), exception.getErrorCode(), request.getMethod(), routeOf(request), exception.getMessage());
        } else {
            log.info("[API][Error] status={}, errorCode={}, method={}, route={}, message={}",
                    status.value(), exception.getErrorCode(), request.getMethod(), routeOf(request), exception.getMessage());
        }
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(status);
        exception.getRetryAfter().ifPresent(wait -> builder.header(HttpHeaders.RETRY_AFTER, String.valueOf(wait.toSeconds())));
        return builder.body(new ApiResponse<>(status.value(), false, exception.getMessage(), exception.getData(), exception.getErrorCode(), exception.getErrors()));
    }

    /**
     * Unreadable bodies: malformed JSON, an unknown field (strict JSON), or a value of the wrong
     * type. An unknown field is named with the contract's dedicated {@code UNKNOWN_FIELD} code.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Object>> handleNotReadable(HttpMessageNotReadableException exception, HttpServletRequest request) {
        Throwable cause = exception.getCause();

        if (cause instanceof UnrecognizedPropertyException unknown) {
            String field = toFieldPath(unknown);
            log.info("[API][Error] status=422, unknown field: method={}, route={}, field={}", request.getMethod(), routeOf(request), field);
            return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.UNKNOWN_FIELD, "This field is not accepted.",
                    List.of(new FieldErrorDto(field, FieldErrorDto.UNKNOWN_FIELD, "This field is not accepted.")));
        }

        List<FieldErrorDto> errors = null;
        if (cause instanceof InvalidFormatException invalid && invalid.getTargetType() != null && invalid.getTargetType().isEnum() && !invalid.getPath().isEmpty()) {
            errors = List.of(new FieldErrorDto(toFieldPath(invalid), FieldErrorDto.INVALID, listAllowedValues(invalid.getTargetType())));
        } else if (cause instanceof MismatchedInputException mismatched && !mismatched.getPath().isEmpty()) {
            errors = List.of(new FieldErrorDto(toFieldPath(mismatched), FieldErrorDto.INVALID, UserMessages.WRONG_TYPE_OR_FORMAT));
        }

        log.info("[API][Error] status=422, unreadable body: method={}, route={}, cause={}", request.getMethod(), routeOf(request),
                cause == null ? "none" : cause.getClass().getName());
        String message = errors == null ? "The request body is not valid JSON." : UserMessages.INVALID_INPUT;
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.VALIDATION, message, errors);
    }

    /** Bean-validation failures on a request body or {@code @ModelAttribute}, one field error each. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Object>> handleMethodArgumentNotValid(MethodArgumentNotValidException exception, HttpServletRequest request) {
        List<FieldErrorDto> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldErrorDto(toClientFieldName(exception.getParameter(), error), toFieldCode(error), error.getDefaultMessage()))
                .toList();
        log.info("[API][Error] status=422, invalid fields: method={}, route={}, fields={}", request.getMethod(), routeOf(request),
                errors.stream().map(FieldErrorDto::field).toList());
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.VALIDATION, UserMessages.INVALID_INPUT, errors);
    }

    /**
     * Validation failures on single parameters ({@code @RequestParam}, {@code @PathVariable}).
     * When the method also validates a body, Spring reports its failures here too.
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiResponse<Object>> handleHandlerMethodValidation(HandlerMethodValidationException exception, HttpServletRequest request) {
        List<FieldErrorDto> errors = exception.getParameterValidationResults().stream()
                .flatMap(result -> result instanceof ParameterErrors bodyErrors
                        ? bodyErrors.getFieldErrors().stream()
                                .map(error -> new FieldErrorDto(toClientFieldName(result.getMethodParameter(), error), toFieldCode(error), error.getDefaultMessage()))
                        : result.getResolvableErrors().stream()
                                .map(error -> new FieldErrorDto(result.getMethodParameter().getParameterName(), FieldErrorDto.INVALID, error.getDefaultMessage())))
                .toList();
        log.info("[API][Error] status=422, invalid parameters: method={}, route={}, parameters={}", request.getMethod(), routeOf(request),
                errors.stream().map(FieldErrorDto::field).toList());
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.VALIDATION, UserMessages.INVALID_INPUT, errors);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Object>> handleMissingParameter(MissingServletRequestParameterException exception) {
        var errors = List.of(new FieldErrorDto(exception.getParameterName(), FieldErrorDto.REQUIRED, UserMessages.VALUE_REQUIRED));
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.VALIDATION, UserMessages.INVALID_INPUT, errors);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Object>> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        var errors = List.of(new FieldErrorDto(exception.getName(), FieldErrorDto.INVALID, UserMessages.WRONG_TYPE_OR_FORMAT));
        return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.VALIDATION, UserMessages.INVALID_INPUT, errors);
    }

    /** No route matches the path: the contract's 404 envelope, with no errorCode. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Object>> handleNoRoute() {
        return respond(HttpStatus.NOT_FOUND, null, UserMessages.NOT_FOUND, null);
    }

    /** The route exists, but not for this HTTP method. */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Object>> handleMethodNotSupported() {
        return respond(HttpStatus.METHOD_NOT_ALLOWED, null, "This method is not supported for this route.", null);
    }

    /** The body isn't sent as {@code application/json}. */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Object>> handleMediaTypeNotSupported() {
        return respond(HttpStatus.UNSUPPORTED_MEDIA_TYPE, null, "Send the body as application/json.", null);
    }

    /** The route can't answer in a type the {@code Accept} header allows. Sent as JSON whatever that header says. */
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<ApiResponse<Object>> handleMediaTypeNotAcceptable() {
        return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE).contentType(MediaType.APPLICATION_JSON)
                .body(ApiResponse.failure(HttpStatus.NOT_ACCEPTABLE, null, "This route can't return the requested content type.", null));
    }

    /** Spring Security's own refusal (e.g. {@code @PreAuthorize}), mapped to the contract's 403. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Object>> handleAccessDenied(HttpServletRequest request) {
        log.warn("[API][Error] status=403, access denied: method={}, route={}", request.getMethod(), routeOf(request));
        return respond(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, UserMessages.NO_PERMISSION, null);
    }

    /**
     * A unique-key clash that a service did not catch first becomes the contract's 422
     * {@code DUPLICATE}. Any other constraint failure is a bug and is reported as a 500.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Object>> handleDataIntegrityViolation(DataIntegrityViolationException exception, HttpServletRequest request) {
        if (exception.getCause() instanceof ConstraintViolationException constraint && constraint.getKind() == ConstraintViolationException.ConstraintKind.UNIQUE) {
            log.warn("[API][Error] status=422, duplicate key no service check caught, likely two requests at once: method={}, route={}", request.getMethod(), routeOf(request));
            return respond(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.DUPLICATE, "A record with these values already exists.", null);
        }
        return handleUnexpected(exception, request);
    }

    /** A concurrent write changed the row after this request loaded it. */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Object>> handleConcurrentUpdate(HttpServletRequest request) {
        log.info("[API][Error] status=409, concurrent update: method={}, route={}", request.getMethod(), routeOf(request));
        return respond(HttpStatus.CONFLICT, null, "This record changed. Reload it and try again.", null);
    }

    /** The catch-all: a generic 500, with only the exception class name logged, never its message. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Object>> handleUnexpected(Exception exception, HttpServletRequest request) {
        log.error("[API][Error] status=500, unexpected exception: method={}, route={}, exception={}", request.getMethod(), routeOf(request), exception.getClass().getName());
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, null, UserMessages.SOMETHING_WENT_WRONG, null);
    }

    /** The matched route template ({@code /merchants/{merchantId}}), or {@code unmatched} before routing. */
    private static String routeOf(HttpServletRequest request) {
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        return pattern == null ? UNMATCHED : pattern.toString();
    }

    private static ResponseEntity<ApiResponse<Object>> respond(HttpStatus status, ErrorCode errorCode, String message, List<FieldErrorDto> errors) {
        return ResponseEntity.status(status).body(ApiResponse.failure(status, errorCode, message, errors));
    }

    /** "Use ACTIVE or INACTIVE.": the enum's values as the client sends them. */
    private String listAllowedValues(Class<?> enumType) {
        List<String> values = Arrays.stream(enumType.getEnumConstants()).map(value -> objectMapper.convertValue(value, String.class)).toList();
        String allowed = values.size() == 1 ? values.getFirst() : String.join(", ", values.subList(0, values.size() - 1)) + " or " + values.getLast();
        return "Use " + allowed + ".";
    }

    /** {@code people.0.email}-style dotted path of the field a Jackson error points at. */
    private static String toFieldPath(JsonMappingException exception) {
        StringBuilder path = new StringBuilder();
        for (JsonMappingException.Reference ref : exception.getPath()) {
            if (ref.getFieldName() != null) {
                if (!path.isEmpty()) path.append('.');
                path.append(ref.getFieldName());
            } else if (ref.getIndex() >= 0) {
                if (!path.isEmpty()) path.append('.');
                path.append(ref.getIndex());
            }
        }
        return path.toString();
    }

    /**
     * The dotted path, {@code people.0.email}, as the client sent it: Spring's own
     * {@code people[0].email} converted to dots, with the top-level segment's JSON name
     * (normally camelCase, or an {@code @JsonProperty} override) substituted for its Java name.
     */
    private String toClientFieldName(MethodParameter parameter, FieldError error) {
        String field = error.getField().replaceAll("\\[(\\d+)\\]", ".$1");
        if (!parameter.hasParameterAnnotation(RequestBody.class)) {
            return field;
        }
        int firstDot = field.indexOf('.');
        String topLevel = firstDot < 0 ? field : field.substring(0, firstDot);
        String remainder = firstDot < 0 ? "" : field.substring(firstDot);

        JavaType bodyType = objectMapper.constructType(parameter.getGenericParameterType());
        String clientName = objectMapper.getDeserializationConfig().introspect(bodyType).findProperties().stream()
                .filter(property -> property.getInternalName().equals(topLevel))
                .map(BeanPropertyDefinition::getName)
                .findFirst()
                .orElse(topLevel);
        return clientName + remainder;
    }

    /** Maps a bean-validation constraint to the contract's field code. */
    private static String toFieldCode(FieldError error) {
        String constraint = error.getCode();
        if (constraint == null) return FieldErrorDto.INVALID;
        return switch (constraint) {
            case "NotNull", "NotBlank", "NotEmpty" -> FieldErrorDto.REQUIRED;
            case "Size", "Length" -> FieldErrorDto.TOO_LONG;
            default -> FieldErrorDto.INVALID;
        };
    }
}
