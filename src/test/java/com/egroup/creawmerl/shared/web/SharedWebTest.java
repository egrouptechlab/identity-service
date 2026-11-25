package com.egroup.creawmerl.shared.web;

import com.egroup.creawmerl.shared.config.LoggingConfig;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.platform.security.config.SecurityConfig;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.GlobalExceptionHandler;
import com.egroup.creawmerl.shared.exception.GoneException;
import com.egroup.creawmerl.shared.exception.LockedException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.RateLimitedException;
import com.egroup.creawmerl.shared.exception.ServiceUnavailableException;
import com.egroup.creawmerl.shared.exception.UnauthorizedException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.platform.security.HeaderAuthFilter;
import com.egroup.creawmerl.platform.security.config.RoutePermissionManager;
import com.egroup.creawmerl.shared.security.PillarIdResolver;
import com.egroup.creawmerl.shared.security.RequestAuthorityResolver;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.shared.util.UserMessages;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.validation.Valid;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contract tests for the shared HTTP plumbing (Phase 0 "Envelope and errors" and "Request
 * handling"): the envelope, the status-code mapping, strict JSON and 401-not-403 for missing
 * sessions. The real filters, security config,
 * Jackson config and exception handler run; Redis is mocked.
 */
@WebMvcTest(controllers = SharedWebTest.ProbeController.class, properties = "spring.cloud.config.enabled=false")
@Import({LoggingConfig.class, SecurityConfig.class, RoutePermissionManager.class, HeaderAuthFilter.class, GlobalExceptionHandler.class,
        SharedWebTest.ProbeController.class, SharedWebTest.Metrics.class})
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("Platform web: envelope, errors and request handling")
class SharedWebTest {

    private static final String TOKEN = "valid-test-token";
    private static final String SECRET = "s3cret-Value-9";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RedisUtil redisUtil;
    @MockitoBean
    private RequestAuthorityResolver authorityResolver;
    @MockitoBean
    private PillarIdResolver pillarIdResolver;

    @BeforeEach
    void signedInSession() {
        // @MockitoBean is not reset between tests in @Nested classes, so start each test clean.
        reset(redisUtil);
        reset(authorityResolver);
        when(redisUtil.get(RedisKeys.accessSession(Hashing.hashSha256(TOKEN)))).thenReturn("{\"userId\":7,\"familyId\":\"f1\"}");
        when(redisUtil.get(RedisKeys.sessionFamily("f1"))).thenReturn("{\"userId\":7}");
        when(authorityResolver.resolveAuthorityCodesForRequest(eq(7), any())).thenReturn(Arrays.stream(PermissionCode.values()).map(Enum::name).toList());
    }

    private ResultActions perform(final org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN));
    }

    private ResultActions postJson(final String path, final String body) throws Exception {
        return perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Nested
    @DisplayName("envelope")
    class Envelope {

        @Test
        @DisplayName("a success carries resultCode, success, message and data, with no errorCode or errors")
        void successEnvelope() throws Exception {
            postJson("/reports/probe/echo", "{\"name\":\"Ann\",\"count\":2}")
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
            perform(get("/reports/probe/empty"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasKey("data")))
                    .andExpect(jsonPath("$.data").doesNotExist());
        }

        @Test
        @DisplayName("timestamps are ISO-8601 UTC with Z")
        void isoTimestamps() throws Exception {
            perform(get("/reports/probe/time"))
                    .andExpect(jsonPath("$.data.at").value("2026-10-25T08:30:00Z"));
        }
    }

    @Nested
    @DisplayName("actuator access")
    class ActuatorAccess {

        // The slice has no actuator, so a route the security chain lets through ends in a 404, not a 401.
        @Test
        @DisplayName("the health probes need no token")
        void healthProbesArePublic() throws Exception {
            mvc.perform(get("/actuator/health/liveness")).andExpect(status().isNotFound());
            mvc.perform(get("/actuator/health/readiness")).andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("a single health component stays closed, so its name isn't exposed")
        void healthComponentsAreClosed() throws Exception {
            mvc.perform(get("/actuator/health/db")).andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("status mapping")
    class StatusMapping {

        @Test
        @DisplayName("401 has no errorCode and data null")
        void unauthorized() throws Exception {
            expectError("unauthorized", 401, null);
        }

        @Test
        @DisplayName("403 → FORBIDDEN")
        void forbidden() throws Exception {
            expectError("forbidden", 403, ErrorCode.FORBIDDEN);
        }

        @Test
        @DisplayName("404 → NOT_FOUND")
        void notFound() throws Exception {
            expectError("not-found", 404, ErrorCode.NOT_FOUND);
        }

        @Test
        @DisplayName("410 for an expired challenge")
        void gone() throws Exception {
            expectError("gone", 410, null);
        }

        @Test
        @DisplayName("422 keeps a specific contract errorCode")
        void businessRule() throws Exception {
            expectError("weak-password", 422, ErrorCode.PASSWORD_TOO_WEAK);
        }

        @Test
        @DisplayName("423 for a locked account")
        void locked() throws Exception {
            expectError("locked", 423, null);
        }

        @Test
        @DisplayName("429 → RATE_LIMITED with Retry-After")
        void rateLimited() throws Exception {
            expectError("rate-limited", 429, ErrorCode.RATE_LIMITED)
                    .andExpect(header().string(HttpHeaders.RETRY_AFTER, "60"));
        }

        @Test
        @DisplayName("503 → INTERNAL_ERROR when a dependency fails, never a fake success")
        void unavailable() throws Exception {
            expectError("unavailable", 503, ErrorCode.INTERNAL_ERROR);
        }

        @Test
        @DisplayName("an unexpected exception is a generic 500 whose message never reaches the body or the logs")
        void unexpected(final CapturedOutput output) throws Exception {
            expectError("unexpected", 500, ErrorCode.INTERNAL_ERROR)
                    .andExpect(jsonPath("$.message").value(UserMessages.SOMETHING_WENT_WRONG));
            assertThat(output.getAll()).doesNotContain(SECRET).contains("IllegalStateException");
        }

        @Test
        @DisplayName("an unknown route is refused before MVC: a 403 envelope, which says nothing about which routes exist")
        void unknownRoute() throws Exception {
            perform(get("/no/such/route"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.resultCode").value(403))
                    .andExpect(jsonPath("$.data").doesNotExist());
        }

        @Test
        @DisplayName("an unsupported method is a 422, as the contract has no 405")
        void unsupportedMethod() throws Exception {
            perform(delete("/reports/probe/empty"))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
        }

        private ResultActions expectError(final String kind, final int status, final ErrorCode errorCode) throws Exception {
            ResultActions result = perform(get("/reports/probe/throw/" + kind))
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
        @DisplayName("an unknown body field → 422 naming the field")
        void unknownField() throws Exception {
            postJson("/reports/probe/echo", "{\"name\":\"Ann\",\"password_hash\":\"x\"}")
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.errors[0].field").value("password_hash"))
                    .andExpect(jsonPath("$.errors[0].code").value("UNKNOWN_FIELD"));
        }

        @Test
        @DisplayName("a string where an integer is expected → 422, no coercion")
        void noStringToInteger() throws Exception {
            postJson("/reports/probe/echo", "{\"name\":\"Ann\",\"count\":\"2\"}")
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errors[0].field").value("count"))
                    .andExpect(jsonPath("$.errors[0].code").value("INVALID"));
        }

        @Test
        @DisplayName("a string where a boolean is expected → 422, no coercion")
        void noStringToBoolean() throws Exception {
            postJson("/reports/probe/echo", "{\"name\":\"Ann\",\"flag\":\"true\"}")
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errors[0].field").value("flag"));
        }

        @Test
        @DisplayName("malformed JSON → 422, and the body never reaches the logs")
        void malformed(final CapturedOutput output) throws Exception {
            postJson("/reports/probe/echo", "{\"name\":\"" + SECRET + "\",")
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
            assertThat(output.getAll()).doesNotContain(SECRET);
        }

        @Test
        @DisplayName("bean validation failures → 422 with REQUIRED and TOO_LONG field codes")
        void beanValidation() throws Exception {
            postJson("/reports/probe/echo", "{\"name\":\"\"}")
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errors[?(@.field == 'name')].code").value(org.hamcrest.Matchers.hasItem("REQUIRED")));
            postJson("/reports/probe/echo", "{\"name\":\"far too long\"}")
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errors[0].code").value("TOO_LONG"));
        }

        @Test
        @DisplayName("a body field is named as the client sent it: snake_case and @JsonProperty names, not Java names")
        void clientFieldNames() throws Exception {
            postJson("/reports/probe/snake", "{\"first_name\":\"far too long\"}")
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errors[?(@.field == 'first_name')].code").value(org.hamcrest.Matchers.hasItem("TOO_LONG")))
                    .andExpect(jsonPath("$.errors[?(@.field == 'is_deleted')].code").value(org.hamcrest.Matchers.hasItem("REQUIRED")))
                    .andExpect(jsonPath("$.errors[?(@.field == 'firstName' || @.field == 'deleted')]").isEmpty());
        }
    }

    @Nested
    @DisplayName("authentication")
    class Authentication {

        @Test
        @DisplayName("no token → 401 envelope, never 403")
        void missingToken() throws Exception {
            mvc.perform(get("/reports/probe/empty"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.resultCode").value(401))
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.data").doesNotExist());
        }

        @Nested
        @DisplayName("route permissions")
        class RoutePermissions {

            @Test
            @DisplayName("the route's module and the method's action: GET and HEAD read, POST writes, PUT and PATCH update, DELETE deletes")
            void mapsRouteAndMethodToModuleCodes() throws Exception {
                when(authorityResolver.resolveAuthorityCodesForRequest(eq(7), any())).thenReturn(List.of("REPORT_READ"));
                perform(get("/reports/probe/empty")).andExpect(status().isOk());
                perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head("/reports/probe/empty")).andExpect(status().isOk());
                postJson("/reports/probe/echo", "{\"name\":\"Ann\"}").andExpect(status().isForbidden());

                when(authorityResolver.resolveAuthorityCodesForRequest(eq(7), any())).thenReturn(List.of("REPORT_WRITE"));
                postJson("/reports/probe/echo", "{\"name\":\"Ann\"}").andExpect(status().isOk());

                when(authorityResolver.resolveAuthorityCodesForRequest(eq(7), any())).thenReturn(List.of("REPORT_UPDATE"));
                perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/reports/probe/item")).andExpect(status().isOk());
                perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/reports/probe/item")).andExpect(status().isOk());
                perform(delete("/reports/probe/item")).andExpect(status().isForbidden());

                when(authorityResolver.resolveAuthorityCodesForRequest(eq(7), any())).thenReturn(List.of("REPORT_DELETE"));
                perform(delete("/reports/probe/item")).andExpect(status().isOk());
            }

            @Test
            @DisplayName("another module's code doesn't open a route, and a route in no module is refused to everyone")
            void otherModulesAndUnmappedRoutes() throws Exception {
                when(authorityResolver.resolveAuthorityCodesForRequest(eq(7), any())).thenReturn(List.of("RECORD_READ", "RECORD_WRITE", "AUDIT_READ"));
                perform(get("/reports/probe/empty")).andExpect(status().isForbidden());

                when(authorityResolver.resolveAuthorityCodesForRequest(eq(7), any())).thenReturn(Arrays.stream(PermissionCode.values()).map(Enum::name).toList());
                perform(get("/probe/unmapped")).andExpect(status().isForbidden());
                mvc.perform(get("/probe/unmapped")).andExpect(status().isUnauthorized());
            }
        }

        @Test
        @DisplayName("an unknown or expired token → 401, and the token is never logged")
        void unknownToken(final CapturedOutput output) throws Exception {
            mvc.perform(get("/reports/probe/empty").header(HttpHeaders.AUTHORIZATION, "Bearer " + SECRET))
                    .andExpect(status().isUnauthorized());
            assertThat(output.getAll()).doesNotContain(SECRET);
        }

        @Test
        @DisplayName("an unreachable session store → 503, not a 401 that would sign the user out")
        void redisDown() throws Exception {
            when(redisUtil.get(anyString())).thenThrow(new RedisConnectionFailureException("down"));
            perform(get("/reports/probe/empty"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.errorCode").value("INTERNAL_ERROR"));
        }

        @Test
        @DisplayName("a revoked session family → 401, even with an unexpired access token")
        void revokedFamily() throws Exception {
            when(redisUtil.get(RedisKeys.sessionFamily("f1"))).thenReturn(null);
            perform(get("/reports/probe/empty")).andExpect(status().isUnauthorized());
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

        @PostMapping("/reports/probe/snake")
        ResponseEntity<ResponseDto> snake(@Valid @RequestBody final SnakeBody body) {
            return ResponseUtils.ok(body);
        }

        @PostMapping("/reports/probe/echo")
        ResponseEntity<ResponseDto> echo(@Valid @RequestBody final EchoBody body) {
            return ResponseUtils.ok(body);
        }

        @PutMapping("/reports/probe/item")
        ResponseEntity<ResponseDto> update() {
            return ResponseUtils.ok(null);
        }

        @PatchMapping("/reports/probe/item")
        ResponseEntity<ResponseDto> patch() {
            return ResponseUtils.ok(null);
        }

        @DeleteMapping("/reports/probe/item")
        ResponseEntity<ResponseDto> delete() {
            return ResponseUtils.ok(null);
        }

        @GetMapping("/reports/probe/empty")
        ResponseEntity<ResponseDto> empty() {
            return ResponseUtils.ok(null);
        }

        @GetMapping("/reports/probe/time")
        ResponseEntity<ResponseDto> time() {
            return ResponseUtils.ok(Map.of("at", Instant.parse("2026-10-25T08:30:00Z")));
        }

        @GetMapping("/reports/probe/throw/{kind}")
        ResponseEntity<ResponseDto> fail(@PathVariable final String kind) {
            throw switch (kind) {
                case "unauthorized" -> new UnauthorizedException("Please sign in again.");
                case "forbidden" -> new ForbiddenException("You do not have permission to do this.");
                case "not-found" -> new NotFoundException("Not found.");
                case "gone" -> new GoneException("This code has expired. Sign in again.");
                case "weak-password" -> new ValidationException(ErrorCode.PASSWORD_TOO_WEAK, "Choose a stronger password.", List.of());
                case "locked" -> new LockedException("Account locked. Try again in 15 minutes or reset your password.");
                case "rate-limited" -> new RateLimitedException("Too many attempts. Please wait.", 60);
                case "unavailable" -> new ServiceUnavailableException("We could not send your code. Please try again.", new RuntimeException(SECRET));
                default -> new IllegalStateException("leaked detail " + SECRET);
            };
        }
    }

    @TestConfiguration
    static class Metrics {
        @Bean
        MeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }
    }
}
