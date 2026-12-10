package com.stride.identity.shared.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.stride.identity.shared.dto.ApiResponse;
import com.stride.identity.shared.exception.ErrorCode;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.GlobalExceptionHandler;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contract tests for the shared envelope and errors: the envelope shape, the status/errorCode
 * mapping and strict JSON. Security is covered elsewhere, so the slice disables the filter chain.
 */
@WebMvcTest(controllers = SharedWebTest.ProbeController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, SharedWebTest.ProbeController.class})
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("Shared web: envelope, errors and strict JSON")
class SharedWebTest {

    /**
     * A minimal application for this slice, so {@code @WebMvcTest} doesn't pick up the real
     * application class and its full configuration.
     */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class TestApplication {
    }

    private static final String SECRET = "s3cret-Value-9";

    @Autowired
    private MockMvc mvc;

    private ResultActions postJson(final String path, final String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Nested
    @DisplayName("envelope")
    class Envelope {

        @Test
        @DisplayName("a success carries resultCode, success, message and data, with no errorCode or errors")
        void successEnvelope() throws Exception {
            postJson("/probe/echo", "{\"name\":\"Ann\",\"count\":2}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.resultCode").value(200))
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.message").value("OK"))
                    .andExpect(jsonPath("$.data.name").value("Ann"))
                    .andExpect(jsonPath("$", not(hasKey("errorCode"))))
                    .andExpect(jsonPath("$", not(hasKey("errors"))));
        }

        @Test
        @DisplayName("data is written as null rather than left out")
        void nullDataIsPresent() throws Exception {
            mvc.perform(get("/probe/empty"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasKey("data")))
                    .andExpect(jsonPath("$.data").doesNotExist());
        }

        @Test
        @DisplayName("timestamps are ISO-8601 UTC with Z")
        void isoTimestamps() throws Exception {
            mvc.perform(get("/probe/time"))
                    .andExpect(jsonPath("$.data.at").value("2026-10-25T08:30:00Z"));
        }
    }

    @Nested
    @DisplayName("status mapping")
    class StatusMapping {

        @Test
        @DisplayName("403 FORBIDDEN for a missing permission")
        void forbidden() throws Exception {
            expectError("forbidden", 403, ErrorCode.FORBIDDEN);
        }

        @Test
        @DisplayName("403 KYB_MAKER_CHECKER when the maker also tries to approve")
        void makerChecker() throws Exception {
            expectError("maker-checker", 403, ErrorCode.KYB_MAKER_CHECKER);
        }

        @Test
        @DisplayName("403 FORBIDDEN when Spring Security itself refuses the call")
        void accessDenied() throws Exception {
            expectError("access-denied", 403, ErrorCode.FORBIDDEN);
        }

        @Test
        @DisplayName("404 has no errorCode")
        void notFound() throws Exception {
            expectError("not-found", 404, null);
        }

        @Test
        @DisplayName("422 VALIDATION for a business-rule failure thrown directly")
        void validation() throws Exception {
            expectError("validation", 422, ErrorCode.VALIDATION);
        }

        @Test
        @DisplayName("422 DUPLICATE for a unique value already in use")
        void duplicate() throws Exception {
            expectError("duplicate", 422, ErrorCode.DUPLICATE);
        }

        @Test
        @DisplayName("409 for a concurrent update, with a retryable message")
        void concurrentUpdate() throws Exception {
            expectError("concurrent-update", 409, null)
                    .andExpect(jsonPath("$.message").value("This record changed. Reload it and try again."));
        }

        @Test
        @DisplayName("422 for a feature-specific business code from the spec's table")
        void featureCode() throws Exception {
            expectError("kyb-blocked", 422, ErrorCode.KYB_BLOCKED);
        }

        @Test
        @DisplayName("an unexpected exception is a generic 500 whose message never reaches the body or the logs")
        void unexpected(final CapturedOutput output) throws Exception {
            expectError("unexpected", 500, null);
            assertThat(output.getAll()).doesNotContain(SECRET).contains("IllegalStateException");
        }

        @Test
        @DisplayName("a route that doesn't exist is a 404 envelope with no errorCode")
        void unknownRoute() throws Exception {
            mvc.perform(get("/probe/nothing-here"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.resultCode").value(404))
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$", not(hasKey("errorCode"))));
        }

        @Test
        @DisplayName("a method the route doesn't support is a 405 envelope, not a 500")
        void unsupportedMethod() throws Exception {
            mvc.perform(post("/probe/empty"))
                    .andExpect(status().isMethodNotAllowed())
                    .andExpect(jsonPath("$.success").value(false));
        }

        private ResultActions expectError(final String kind, final int status, final ErrorCode errorCode) throws Exception {
            ResultActions result = mvc.perform(get("/probe/throw/" + kind))
                    .andExpect(status().is(status))
                    .andExpect(jsonPath("$.resultCode").value(status))
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.message").isNotEmpty())
                    .andExpect(jsonPath("$", hasKey("data")))
                    .andExpect(jsonPath("$.data").doesNotExist());
            if (errorCode == null) {
                result.andExpect(jsonPath("$", not(hasKey("errorCode"))));
            } else {
                result.andExpect(jsonPath("$.errorCode").value(errorCode.name()));
            }
            return result;
        }
    }

    @Nested
    @DisplayName("strict JSON")
    class StrictJson {

        @Test
        @DisplayName("an unknown body field → 422 UNKNOWN_FIELD naming the field")
        void unknownField() throws Exception {
            postJson("/probe/echo", "{\"name\":\"Ann\",\"password_hash\":\"x\"}")
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errorCode").value("UNKNOWN_FIELD"))
                    .andExpect(jsonPath("$.errors[0].field").value("password_hash"))
                    .andExpect(jsonPath("$.errors[0].code").value("UNKNOWN_FIELD"));
        }

        @Test
        @DisplayName("a string where an integer is expected → 422, no coercion")
        void noStringToInteger() throws Exception {
            postJson("/probe/echo", "{\"name\":\"Ann\",\"count\":\"2\"}")
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errors[0].field").value("count"))
                    .andExpect(jsonPath("$.errors[0].code").value("INVALID"));
        }

        @Test
        @DisplayName("malformed JSON → 422, and the body never reaches the logs")
        void malformed(final CapturedOutput output) throws Exception {
            postJson("/probe/echo", "{\"name\":\"" + SECRET + "\",")
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errorCode").value("VALIDATION"));
            assertThat(output.getAll()).doesNotContain(SECRET);
        }

        @Test
        @DisplayName("bean validation failures → 422 with REQUIRED and TOO_LONG field codes")
        void beanValidation() throws Exception {
            postJson("/probe/echo", "{\"name\":\"\"}")
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errors[?(@.field == 'name')].code").value(hasItem("REQUIRED")));
            postJson("/probe/echo", "{\"name\":\"far too long\"}")
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errors[0].code").value("TOO_LONG"));
        }

        @Test
        @DisplayName("a body field is named as the client sent it: snake_case and @JsonProperty names, not Java names")
        void clientFieldNames() throws Exception {
            postJson("/probe/snake", "{\"first_name\":\"far too long\"}")
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errors[?(@.field == 'first_name')].code").value(hasItem("TOO_LONG")))
                    .andExpect(jsonPath("$.errors[?(@.field == 'is_deleted')].code").value(hasItem("REQUIRED")))
                    .andExpect(jsonPath("$.errors[?(@.field == 'firstName' || @.field == 'deleted')]").isEmpty());
        }

        @Test
        @DisplayName("a required query parameter missing → 422 REQUIRED naming the parameter")
        void missingParameter() throws Exception {
            mvc.perform(get("/probe/search"))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errors[0].field").value("term"))
                    .andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        }
    }

    /** Endpoints that exist only to exercise the plumbing. */
    @RestController
    static class ProbeController {

        record EchoBody(@NotBlank(message = "Name is required.") @Size(max = 5, message = "Name is too long.") String name,
                        Integer count, Boolean flag) {
        }

        @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
        record SnakeBody(@Size(max = 5, message = "Too long.") String firstName,
                         @NotNull(message = "Required.") @JsonProperty("is_deleted") Boolean deleted) {
        }

        @PostMapping("/probe/snake")
        ResponseEntity<ApiResponse<SnakeBody>> snake(@Valid @RequestBody final SnakeBody body) {
            return ApiResponses.ok(body);
        }

        @PostMapping("/probe/echo")
        ResponseEntity<ApiResponse<EchoBody>> echo(@Valid @RequestBody final EchoBody body) {
            return ApiResponses.ok(body);
        }

        @GetMapping("/probe/empty")
        ResponseEntity<ApiResponse<Object>> empty() {
            return ApiResponses.ok(null);
        }

        @GetMapping("/probe/time")
        ResponseEntity<ApiResponse<Map<String, Instant>>> time() {
            return ApiResponses.ok(Map.of("at", Instant.parse("2026-10-25T08:30:00Z")));
        }

        @GetMapping("/probe/search")
        ResponseEntity<ApiResponse<Object>> search(@RequestParam final String term) {
            return ApiResponses.ok(Map.of("term", term));
        }

        @GetMapping("/probe/throw/{kind}")
        ResponseEntity<ApiResponse<Object>> fail(@PathVariable final String kind) {
            throw switch (kind) {
                case "forbidden" -> new ForbiddenException("You do not have permission to do this.");
                case "maker-checker" -> ForbiddenException.makerChecker("You captured this merchant; another checker must approve it.");
                case "access-denied" -> new AccessDeniedException("denied");
                case "not-found" -> new NotFoundException("Not found.");
                case "validation" -> ValidationException.field("name", "Required.");
                case "duplicate" -> ValidationException.duplicate("registration_number", "A record with these values already exists.");
                case "concurrent-update" -> new ObjectOptimisticLockingFailureException("Organisation", 1L);
                case "kyb-blocked" -> new ValidationException(com.stride.identity.shared.exception.ErrorCode.KYB_BLOCKED,
                        "KYB is blocked.", List.of());
                default -> new IllegalStateException("leaked detail " + SECRET);
            };
        }
    }
}
