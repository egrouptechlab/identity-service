package com.stride.onboarding.auth.dto;
import jakarta.validation.constraints.*;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.Instant;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

public final class MerchantUserDtos {
    private MerchantUserDtos() {}
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Create(@NotBlank String firstName, String middleName, @NotBlank String lastName,
                         @NotBlank @Email String email, String phoneNumber, String jobTitle,
                         @NotEmpty List<String> roles) {}
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Update(List<String> roles, String jobTitle) {}
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Status(@NotBlank String action, String reason) {}
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    @Getter
    @Builder
    public static class Item {
        private final Long id;
        private final Long userAccountId;
        private final Long personId;
        private final String firstName;
        private final String middleName;
        private final String lastName;
        private final String email;
        private final String phoneNumber;
        private final String jobTitle;
        private final String status;
        private final String statusDescription;
        private final String accountStatus;
        private final boolean locked;
        private final boolean passwordChangeRequired;
        private final boolean owner;
        private final List<String> roles;
        private final Instant createdAt;
        private final Instant updatedAt;
    }
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record RoleOption(String code, String name, String description) {}
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record ListResponse(List<Item> items, List<RoleOption> roles) {}
}
