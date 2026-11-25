package com.stride.onboarding.auth.dto;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

public final class ApiClientDtos {
    private ApiClientDtos() {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Create(@NotBlank @Size(max = 100) String name, @NotBlank String environment,
                         List<String> allowedIps, Integer accessTokenTtlSeconds,
                         @NotEmpty List<String> roles) {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Update(String name, List<String> allowedIps, Integer accessTokenTtlSeconds,
                         List<String> roles) {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Status(@NotBlank String action, String reason) {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    @Getter
    @Builder
    public static class Client {
        private final Long id;
        private final String name;
        private final String environment;
        private final String clientId;
        private final List<String> allowedIps;
        private final int accessTokenTtlSeconds;
        private final List<String> roles;
        private final String status;
        private final String statusDescription;
        private final Instant previousSecretExpiresAt;
        private final Instant lastUsedAt;
        private final Instant createdAt;
        private final Instant updatedAt;
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record RoleOption(String code, String name, String description) {}

    public record Listing(List<Client> items, List<RoleOption> roles) {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record SecretResult(Client client, String clientSecret) {}
}
